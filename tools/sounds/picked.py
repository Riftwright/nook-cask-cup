"""The sounds the user picked by ear on 2026-12-26: made with an AI sound model from a written list, one
prompt a take, in three rounds, and heard one by one on a page beside what played there until then (DECISIONS.md, "Every
sound heard and picked"). As Nookworks' tools/sounds/picked.py puts its own in, with the same kit - keep the two alike.

From mod/ (numpy, scipy, and ffmpeg on the PATH):
    python tools/sounds/picked.py RECORDINGS [name-part ...]
RECORDINGS is the folder the takes were delivered into (out/, out2/, out3/ - a round each - with NCC/<name>_<take>.wav in
it); it is not in the repo. For every sound below (or only those whose event name holds one of the name parts) it writes
assets/nookcask/sounds/<file>_<n>.ogg, takes away the files the event played before, and sets the event's entry in
sounds.json. gen_cafe_data.py, which writes the few that are still Nookworks' recordings, leaves these events alone.

What was heard is kept as it was heard: a take is only turned up or down (its highest peaks held by the kit's soft knee,
4 dB of them at most) and cut where nothing is left to hear, a drone recorded to go round and played now and then is faded
in and out, and each is set, by the volume in sounds.json, to be heard as loud as the sound it took the place of (measured
by sfx.loudness as the game played it) - except where that one was next to nothing (the Malt Kiln's fire, the Crusher-
Destemmer beside the other cranks) or far louder than the rest (a wire tied: vanilla's tripwire). What was silent until now
is set among its neighbours, and a machine heard now and then under what a hand does: a cellar of them must stay a cellar.
"""
import json
import sys
from collections import namedtuple
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sfx  # noqa: E402

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/nookcask"
MODID = "nookcask"

# round: the folder the takes lie in; takes: their numbers there; heard: how loud it is heard where the code plays it, in dB
# (sfx.loudness); code: the volume the code plays it at there, where that is not 1; how: "once"; "phrase", recorded to go
# round but played now and then; "piece", one of a row that runs on, each laid over the end of the last; made: the name it was
# recorded under, where that is not the event's
Pick = namedtuple("Pick", "round takes heard code how made", defaults=(1.0, "once", None))

PICKED = {
    # a turn of a handle
    "block.basket_press.turn": Pick("out", (1, 2, 3, 4), -32.5, code=0.35),
    "block.bottler.turn": Pick("out", (1, 2, 3, 4), -32.5, code=0.35),
    "block.crusher_destemmer.turn": Pick("out", (1, 2, 3), -36, code=0.35),  # was -42.3
    "block.coffee_roaster.turn": Pick("out2", (1, 2, 3, 4), -37),
    "block.tea_roller.turn": Pick("out", (1, 2, 3, 4), -34),
    # what a hand does, and a machine at its bidding
    "block.bottler.cork": Pick("out", (1,), -31),
    "block.bottler.cap": Pick("out2", (1, 2, 3), -32),
    "block.wine_rack.slide": Pick("out2", (1, 2), -33.5),
    "block.cafe.pour": Pick("out", (1, 2, 3), -34, code=0.8),
    "block.beer_tap.pour": Pick("out3", (1,), -33, code=0.8),
    "item.bottle.pour": Pick("out2", (1, 2, 3), -36, made="x.pour.glass"),
    "block.coffee_machine.button": Pick("out", (1, 2), -32.5, code=0.7),
    "block.coffee_machine.brew": Pick("out2", (1, 2, 3), -35, code=0.5, how="piece"),
    "block.crop.pick": Pick("out", (1, 2, 3), -32, made="x.crop.pick"),
    "block.trellis_wire.tie": Pick("out", (1, 2), -27, made="x.trellis_wire.tie"),  # was -20.2
    "block.cheese_wheel.cut": Pick("out", (1, 2), -34, made="x.cheese.cut"),
    # a machine at its work, now and then
    "block.samovar.boil": Pick("out2", (1, 2, 3), -39.5, how="phrase"),
    "block.cocoa_pot.bubble": Pick("out3", (2,), -41),
    "block.malt_kiln.burn": Pick("out", (1, 2, 3), -41, how="phrase", made="x.malt_kiln.burn"),  # was -50.7
    "block.pot_still.run": Pick("out2", (1, 2, 3), -43, how="phrase", made="x.pot_still.run"),
    "block.fermentation_tank.bubble": Pick("out2", (1, 2, 3), -40, made="x.fermenter.bubble"),
    "block.charcoal_filter.drip": Pick("out2", (1, 2, 3), -41),
}

# what the user wanted no sound for (2026-12-26): the tea in a teapot come to its strength. Its event is gone.
# what the user kept as it was: the Beer Tap's lever, Nookworks' kitchen tap (gen_cafe_data.py).

LEVEL = -23.0  # dB, as Nookworks' files
PEAK = -1.5
KNEE = 4.0  # dB of a take's highest peaks the soft knee may take
FADES = {"once": {}, "phrase": dict(fin=0.15, fout=0.5), "piece": dict(fin=0.06, fout=0.12)}


def file_of(event):
    kind, thing, what = event.split(".")
    return f"{kind}/{thing}_{what}"


def ready(x, how):
    """A take made ready: its level as near LEVEL as its peaks let it, nothing else changed but its ends."""
    x = np.asarray(x, dtype=float)
    level = min(LEVEL, sfx.loudness(x) + PEAK - 20 * np.log10(np.max(np.abs(x))) + KNEE)
    return sfx.finish(x, level=level, peak=PEAK, lowcut=20.0, highcut=20000.0, **FADES[how])


def goes_round(x):
    """Whether a take was recorded to go round: over a second long, and still going at its last moment."""
    heard = lambda s: np.sqrt(np.mean(np.square(s)))  # noqa: E731
    return len(x) > sfx.n_of(1.0) and heard(x[-sfx.n_of(0.06):]) > 0.5 * heard(x)


def main(args):
    if not args:
        sys.exit(__doc__)
    recordings, parts = Path(args[0]), args[1:]
    table = json.loads((ASSETS / "sounds.json").read_bytes())
    for event, pick in PICKED.items():
        if parts and not any(p in event for p in parts):
            continue
        for stale in (ASSETS / "sounds").glob(f"{file_of(event)}_*.ogg"):
            if stale.stem[len(Path(file_of(event)).name) + 1:].isdigit():
                stale.unlink()
        entry = []
        for n, take in enumerate(pick.takes, 1):
            x = sfx.read_audio(recordings / pick.round / "NCC" / f"{pick.made or event}_{take}.wav")
            if pick.how == "once" and goes_round(x):  # it would start and stop like a switch
                sys.exit(f"{event}, take {take}: recorded to go round; it is a \"phrase\" or a \"piece\", not \"once\"")
            x = ready(x, pick.how)
            level = sfx.loudness(x)
            want = 10 ** ((pick.heard - level) / 20)  # the two volumes together
            volume = float(f"{min(want, 1) / pick.code:.2g}")
            name = f"{file_of(event)}_{n}"
            sfx.write_ogg(ASSETS / "sounds" / f"{name}.ogg", x)
            entry.append({"name": f"{MODID}:{name}", "volume": volume})
            short = f"  - {20 * np.log10(want):.1f} dB under what was asked" if want > 1.01 else ""
            print(f"{name}.ogg  {len(x) / sfx.SR:.2f} s  {level:6.1f} dB  rms {10 * np.log10(np.mean(np.square(x))):6.1f}  volume {volume:g}{short}")
        table[event] = {"sounds": entry, "subtitle": f"subtitles.{MODID}.{event}"}
    (ASSETS / "sounds.json").write_bytes((json.dumps(dict(sorted(table.items())), indent=2, ensure_ascii=False) + "\n").encode("utf-8"))


if __name__ == "__main__":
    main(sys.argv[1:])
