"""Whether a pipe set against any side of any machine meets it cleanly (ports.py). For each side: the pipe's mouth is
filled by the neck or by a body flush with the block's face, the neck runs into the body with no gap behind it, slimmer
than the pipe behind its ring, and none of its faces fights one of the body's. Needs no game. Run from the mod root: python tools/models/check_ports.py
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import check_faces  # noqa: E402
import zrender  # noqa: E402

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/nookcask"
AXIS = {"north": (2, 0), "south": (2, 1), "west": (0, 0), "east": (0, 1), "down": (1, 0), "up": (1, 1)}
# machines a pipe joins, and the sides of their halves that never see one (a tall one's own other half)
MACHINES = {"crusher_destemmer": (), "basket_press": (), "fermentation_tank_lower": ("up",), "fermentation_tank_upper": ("down",),
            "oak_cask": (), "malt_kiln": (), "brew_kettle": (), "pot_still_lower": ("up",), "pot_still_upper": ("down",),
            "charcoal_filter": (), "coffee_machine": (), "samovar": (), "cocoa_pot": (), "bottler": (), "keg": ()}

TURNING = {"basket_press": ("basket_press_crank",)}  # what a neck may stand against besides the block's own model


def solids(name):
    return [(e["from"], e["to"]) for e in json.loads((ASSETS / f"models/block/{name}.json").read_text("utf-8"))["elements"]]


def deep(boxes, side, u, v):
    """How far in from the block's face the first solid stands behind the point u, v across it."""
    axis, far = AXIS[side]
    across = [i for i in range(3) if i != axis]
    return min((16 - b[axis] if far else a[axis] for a, b in boxes if all(a[i] <= p <= b[i] for i, p in zip(across, (u, v)))), default=99)


def area(s, axis):
    w = [b - a for i, (a, b) in enumerate(zip(*s)) if i != axis]
    return w[0] * w[1]


def touch(n, s, axis):
    """How much of the solids n and s lies against or in one another, seen along the axis."""
    both = [min(q, d) - max(p, c) for p, q, c, d in zip(*n, *s)]
    if both[axis] < -0.05:
        return 0
    w = [max(0, v) for i, v in enumerate(both) if i != axis]
    return w[0] * w[1]


def look(name, side):
    body, port = solids(name), ASSETS / f"models/block/{name}_port_{side}.json"
    grid = [(u + 0.5, v + 0.5) for u in range(4, 12) for v in range(4, 12)]
    if not port.is_file():
        flush = sum(deep(body, side, *p) <= 0.05 for p in grid)
        return [] if flush >= 16 else [f"no neck, and only {flush} of 64 pixels flush with the face"]
    neck, axis, far, bad = solids(f"{name}_port_{side}"), *AXIS[side], []
    mouth = sum(area(s, axis) for s in neck if (16 - s[1][axis] if far else s[0][axis]) <= 0.05)
    if mouth < 6:
        bad.append(f"the neck fills {mouth:g} square pixels of the mouth")
    # it stands in the body or against it: what of the body touches it, seen along each axis, but not where the pipe is
    body += [s for part in TURNING.get(name, ()) for s in solids(part)]
    held = sum(max(touch(n, s, i) for i in range(3)) for n in neck for s in body)
    if held < 5:
        bad.append(f"the body holds it by {held:g} square pixels only")
    # deeper than the ring it is slimmer than the pipe, or the machine and its pipes run together into one long box
    for a, b in neck:
        w = sorted(q - p for i, (p, q) in enumerate(zip(a, b)) if i != axis)
        if w[0] > 6.1 and (16 - a[axis] if far else b[axis]) > 1.2:
            bad.append(f"behind its ring it is {w[0]:g} by {w[1]:g} pixels broad")
    whole = zrender.load_model(f"nookcask:block/{name}")
    more = zrender.load_model(f"nookcask:block/{name}_port_{side}")
    load = zrender.load_model
    try:
        both = ({**whole[0], **{k + "'": v for k, v in more[0].items()}}, list(whole[1]) + [
            {**e, "faces": {f: {**s, "texture": s["texture"] + "'"} for f, s in e["faces"].items()}} for e in more[1]])
        zrender.load_model = lambda ref: both
        bad += [f"fights: {f}" for f in check_faces.fights("both")]
    finally:
        zrender.load_model = load
    return bad


def main():
    wrong = 0
    for name, never in MACHINES.items():
        for side in AXIS:
            if side in never:
                continue
            for w in look(name, side):
                wrong += 1
                print(f"{name} {side}: {w}")
    print(f"{wrong} joints to mend" if wrong else f"ok: a pipe meets every side of {len(MACHINES)} machines and halves")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
