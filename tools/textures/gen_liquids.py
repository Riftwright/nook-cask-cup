"""The add-on's liquids, drawn as Nookworks draws its own: still and flowing (vanilla's layout, 32 frames, seamless in
space and time), each bucket's fill over vanilla's bucket and each drink's bottle fill under vanilla's glass bottle.

Nookworks' own kit draws the coffee, the bottles' fills and the buckets' (its tools/textures: gen_liquids.liquid, gen_oil.bottle_fill, texkit; the bucket's
fill is drawn here, below the bucket's rim),
read from the Nookworks checkout beside this one; nothing is written there. What tells one liquid from another is the
colour and how the surface moves (SWELLS: what is seen through it, how many flecks come and go on it):

- Red wine: deep garnet, little seen through, slow ripples; white wine a pale straw, clear, quicker.
- Beer: amber gold, clear, with pale specks of rising bubbles; the wort before it a cloudier brown, the hopped wort gold.
- Whisky: clear amber; vodka and the new make spirit near colourless, thin, many short ripples (as methanol).
- Black tea a clear red-brown; coffee near black, opaque; hot cocoa a milky brown, thick and slow.
- Red must: crushed grapes in their juice, a purple murk, thick; grape juice a cloudy pale green-gold; wash a pale
  cloudy beige.

The alpha of every pixel is what makes the game draw a liquid translucent; dark ones sit higher (a block of coffee is
looked through barely at all), pale ones low (vodka at methanol's ~110, or it reads as frosted glass).
Original work, deterministic. Run from the mod root:  python tools/textures/gen_liquids.py
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
NW_TOOLS = next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"
sys.path.insert(0, str(NW_TOOLS))

import gen_liquids as nw  # noqa: E402  Nookworks' liquid drawing
import gen_oil  # noqa: E402  its bucket and bottle fills

ASSETS = MOD / "src/main/resources/assets/nookcask"
BLOCK = ASSETS / "textures/block"
ITEM = ASSETS / "textures/item"
BANDS = nw.BANDS


def rgba(rgb, a):
    return tuple(rgb) + (a,)


def shades(base, alpha, spread=0.12, warm=0):
    """Four close shades round base, deepest first, each a step lighter (and warmer by warm per step)."""
    out = []
    for i in range(4):
        t = (i - 1.5) * spread
        c = [max(0, min(255, round(v * (1 + t)))) for v in base]
        c[0] = max(0, min(255, c[0] + warm * i))
        out.append(rgba(c, alpha - i * 2))
    return out


def light(base, k, alpha):
    return rgba([min(255, round(v + (255 - v) * k)) for v in base], alpha)


# name: (surface base colour, alpha, surface kind, bottle colours (lit top, body, depth) or None, bucket colours)
LIQUIDS = {
    "red_wine": ((129, 36, 61), 214, "slow", ((168, 46, 70), (112, 18, 40), (64, 8, 22))),
    "white_wine": ((231, 204, 123), 138, "quick", ((246, 236, 168), (226, 208, 118), (186, 162, 70))),
    "beer": ((221, 139, 36), 170, "bubbly", ((250, 236, 200), (220, 150, 46), (160, 92, 20))),
    "whisky": ((185, 90, 24), 168, "quick", ((232, 164, 82), (184, 104, 30), (118, 58, 14))),
    "vodka": ((199, 224, 238), 108, "thin", ((242, 248, 252), (218, 228, 236), (188, 202, 214))),
    "black_tea": ((159, 61, 29), 184, "quick", ((206, 116, 56), (146, 62, 20), (92, 34, 10))),
    "coffee": ((58, 34, 22), 236, "slow", ((150, 104, 70), (60, 36, 22), (32, 18, 12))),
    "hot_cocoa": ((134, 80, 58), 240, "thick", ((182, 132, 98), (122, 74, 46), (78, 44, 26))),
    "red_must": ((143, 41, 69), 232, "thick", None),
    "grape_juice": ((199, 172, 89), 176, "slow", None),
    "wort": ((188, 117, 53), 200, "slow", None),
    "hopped_wort": ((157, 120, 46), 190, "slow", None),
    "wash": ((178, 140, 96), 206, "bubbly", None),
    "low_wines": ((209, 207, 176), 150, "thin", None),
    "new_make": ((225, 225, 215), 112, "thin", None),
}

# how each kind of surface moves (Nookworks' liquid(): swells, ripples, how long they last)
KINDS = {
    "slow": dict(steps=5, big=(2, 3), fine=(3, 5), contrast=0.8, strokes=1, stroke_len=(5, 8), life=(14, 22)),
    "quick": dict(steps=5, big=(2, 4), fine=(4, 6), contrast=0.85, strokes=2, stroke_len=(3, 5), life=(10, 16)),
    "thin": dict(steps=5, big=(2, 4), fine=(4, 6), contrast=0.9, strokes=3, stroke_len=(3, 5), life=(10, 16)),
    "thick": dict(steps=5, big=(2, 3), fine=(3, 4), contrast=0.7, strokes=1, stroke_len=(6, 9), life=(18, 26)),
    "bubbly": dict(steps=5, big=(2, 4), fine=(4, 6), contrast=0.85, strokes=2, stroke_len=(2, 4), life=(10, 16)),
}


# The liquid in vanilla's bucket's mouth, as (row, first column, shades: 0 deep, 1 mid, 2 light, 3 highlight): rows 3
# to 5 within the side rims, as vanilla's water and milk buckets fill it, so the back rim (row 2) and the sides stay the
# bucket's (the CLI team's review, V13, 2026-12-08: Nookworks' mouth, rows 2 to 5, covered the back rim and read as a
# bucket filled over its brim). A gleam at the left, the far side in shadow.
BUCKET_MOUTH = ((3, 4, "01231110"), (4, 4, "12211110"), (5, 5, "011100"))


def bucket_fill(ramp):
    """A bucket's fill in {@code ramp} (deep, mid, light, highlight), laid over minecraft:item/bucket by its item model."""
    from PIL import Image
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, x0, row in BUCKET_MOUTH:
        for i, shade in enumerate(row):
            img.putpixel((x0 + i, y), tuple(round(v) for v in ramp[int(shade)][:3]) + (255,))
    return img


def save(img, path, frametime=None, blend=False):
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    if frametime:
        path.with_suffix(".png.mcmeta").write_bytes((json.dumps({"animation": {"frametime": frametime, **({"interpolate": True} if blend else {})}}) + "\n").encode())


# The surfaces since 2026-12-21, for all but the coffee (the user picked them block by block from a second set): broad
# swells in close steps of one colour, run round sixteen frames, a few bubbles or flecks coming and going on them.
# name: (colour, alpha, how many flecks to a tile)
SWELLS = {
    "red_wine": ("81243d", 219, 4), "white_wine": ("e7cc7b", 179, 3), "beer": ("dd8b24", 218, 14), "whisky": ("b95a18", 206, 3),
    "vodka": ("c7e0ee", 109, 2), "black_tea": ("9f3d1d", 198, 3), "hot_cocoa": ("86503a", 255, 9), "red_must": ("8f2945", 255, 18),
    "grape_juice": ("c7ac59", 222, 4), "wort": ("bc7535", 237, 8), "hopped_wort": ("9d782e", 240, 12), "wash": ("b28c60", 253, 22),
    "low_wines": ("d1cfb0", 168, 6), "new_make": ("e1e1d7", 125, 2),
}
FRAMES = 16


def swell(name, size):
    """The liquid's strip of frames: still at 16 pixels, flowing (its swells running down it) at 32."""
    colour, alpha, flecks = SWELLS[name]
    base = tuple(int(colour[i:i + 2], 16) for i in (0, 2, 4))
    rng = random.Random(f"{name}_{size}")
    spots = [(rng.randrange(size), rng.randrange(size), rng.uniform(0, math.tau)) for _ in range(flecks * (size // 16) ** 2)]
    strip = Image.new("RGBA", (size, size * FRAMES))
    for f in range(FRAMES):
        phase = math.tau * f / FRAMES
        for y in range(size):
            v = y * math.tau / size - (phase if size == 32 else 0)
            for x in range(size):
                u = x * math.tau / 16
                wave = math.sin(2 * u + v + math.sin(3 * v + phase)) + math.cos(4 * v + math.cos(u + phase)) + math.sin(3 * u - 2 * v - phase)
                step = round(wave * 1.15) * 5
                strip.putpixel((x, size * f + y), tuple(max(0, min(255, b + step)) for b in base) + (min(255, alpha + max(step, 0)),))
        for x, y, start in spots:
            shown = math.sin(start + phase)
            if shown > 0:
                y = (y + (2 * f if size == 32 else 0)) % size
                strip.putpixel((x, size * f + y), tuple(max(0, min(255, b + round(shown * 5) * 10)) for b in base) + (min(255, alpha + 24),))
    return strip


def main():
    for i, (name, (base, alpha, kind, bottle)) in enumerate(LIQUIDS.items()):
        k = KINDS[kind]
        stops = shades(base, alpha)
        # a dark liquid takes no glints: a bright speck on it reads as a fleck of something floating
        dark = sum(base) < 330
        for flow, size, suffix in ((False, 16, "still"), (True, 32, "flow")):
            if name in SWELLS:
                save(swell(name, size), BLOCK / f"{name}_{suffix}.png", 2 if flow else 3, blend=True)
                continue
            extra = {}
            if kind == "bubbly":  # bubbles rising: pale single sparks
                extra = dict(sparks=2, spark_colour=light(base, 0.75, min(255, alpha + 40)))
            img = nw.liquid(size, flow, 101 + i * 7, stops, steps=k["steps"], big=k["big"], fine=k["fine"],
                            contrast=k["contrast"], strokes=k["strokes"], stroke_len=k["stroke_len"],
                            stroke_colour=light(base, 0.3 if dark else 0.45, min(255, alpha + 24)), glints=0 if dark else 1,
                            glint_colour=light(base, 0.7, min(255, alpha + 44)), bands=BANDS, soft=True,
                            slant=not flow and kind in ("slow", "thick"), life=k["life"], **extra)
            save(img, BLOCK / f"{name}_{suffix}.png", 3 if kind in ("slow", "thick") else 2)
        # the bucket's fill, a little brighter in the open bucket than through glass; a dark liquid lifted further, or at a
        # slot's size red wine was all but black (V13)
        if dark:
            ramp = [rgba([round(v * 0.8) for v in base], 255), light(base, 0.15, 255), light(base, 0.4, 255), light(base, 0.65, 255)]
        else:
            ramp = [rgba([round(v * 0.62) for v in base], 255), rgba(base, 255), light(base, 0.3, 255), light(base, 0.6, 255)]
        save(bucket_fill(ramp), ITEM / f"{name}_bucket_fill.png")
        if bottle:
            save(gen_oil.bottle_fill(*bottle, seed=40 + i, grain=0), ITEM / f"{name}_bottle_fill.png")
    # NeoForge's milk has its own textures; only our bottle of it is drawn
    save(gen_oil.bottle_fill((255, 255, 252), (243, 239, 228), (214, 206, 192), seed=60, grain=0), ITEM / "milk_bottle_fill.png")
    print(f"wrote {len(LIQUIDS)} liquids, still and flowing, their bucket fills and the drinks' bottle fills")


if __name__ == "__main__":
    main()
