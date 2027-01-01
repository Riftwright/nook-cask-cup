"""What the machines, cups and bottles take beside their painted pictures (tools/models/paint.py): the material their bits are of when
they break, small pictures set on them (kit.DECALS: the fire, embers, the bottles' labels, a crown cap's top, the teapot's rosebud) and
clear glass, pale-edged; and a drink's surface in a cup. All in textures/block/kit. Original work, deterministic.
Run from the mod root:  python tools/textures/gen_kit_textures.py [--sheet OUT.png]
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
KIT = MOD / "src/main/resources/assets/nookcask/textures/block/kit"
BOTTLE_LIQUID = (next(p for p in MOD.parents if (p / "mine_mod").is_dir())
                 / "mine_mod/src/main/resources/assets/nookworks/textures/block/bottle_liquid.png")


def hexed(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def lit(c, v):
    return tuple(max(0, min(255, round(i + v))) for i in c) + (255,)


def new(colour=(0, 0, 0, 0)):
    return Image.new("RGBA", (16, 16), colour)


# ---- plain surfaces ----

def plain(base, seed, soft=4):
    """Enamel, china, a painted face: nearly one tone, in soft patches three pixels by two."""
    rng, c, img = random.Random(seed), hexed(base), new()
    patch = {(x, y): rng.choice((-soft, 0, 0, soft)) for x in range(6) for y in range(8)}
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), lit(c, patch[x // 3, y // 2] + rng.choice((-2, 0, 0, 2))))
    return img


def runs(base, seed, tones, weights, along="x", length=(3, 8)):
    """Long strokes one way, each a tone off the base: a sheet of iron, a plank's grain."""
    rng, c, img = random.Random(seed), hexed(base), new()
    for line in range(16):
        at = 0
        while at < 16:
            run, v = rng.randint(*length), rng.choices(tones, weights)[0]
            for k in range(at, min(16, at + run)):
                img.putpixel((k, line) if along == "x" else (line, k), lit(c, v))
            at += run
    return img


def sheen(base, seed, strength=1.0):
    """Metal seen as round: a quiet light running up it left of the middle, darker to either edge, in broken strokes."""
    profile = (-18, -10, -4, 3, 12, 18, 9, 4, 2, 0, 1, 0, -4, -8, -14, -18)
    rng, c, img = random.Random(seed), hexed(base), new()
    for x in range(16):
        y = 0
        while y < 16:
            run, off = rng.randint(3, 7), rng.choice((-5, 0, 0, 0, 5))
            for k in range(y, min(16, y + run)):
                img.putpixel((x, k), lit(c, profile[x] * strength + off))
            y += run
    return img


# ---- wood ----

def staves(base, seed, across=False):
    """Boards four pixels wide, run together: a thin dark joint, a worn light edge beside it, long grain in the rest."""
    rng, c, img = random.Random(seed), hexed(base), new()
    board = [rng.choice((-5, 0, 0, 4)) for _ in range(4)]
    for line in range(16):
        edge, at = (-30, 9, 0, -4)[line % 4], 0
        while at < 16:
            run = rng.randint(4, 9)
            v = edge + board[line // 4] + (0 if line % 4 == 0 else rng.choice((-7, 0, 0, 0, 5)))
            for k in range(at, min(16, at + run)):
                img.putpixel((k, line) if across else (line, k), lit(c, v))
            at += run
    return img


# ---- ironwork ----

def lined(img, dark, light, start, end, step, across=True):
    """Slots across a sheet: a dark one and the lit lip under it."""
    for a in range(start, end, step):
        for b in range(1, 15):
            for off, c in ((0, dark), (1, light)):
                if a + off < 16:
                    img.putpixel((b, a + off) if across else (a + off, b), hexed(c) + (255,))
    return img


# ---- small pictures ----

def art(rows, palette, size=16):
    img = Image.new("RGBA", (size, size))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), hexed(palette[ch]) + (255,))
    return img


def fire(frames=8):
    """The fire behind the kiln's and the urns' doors, six by four, a strip of frames: tongues rising and falling."""
    strip = Image.new("RGBA", (16, 16 * frames))
    heights = ((2, 3, 4, 3, 2, 1), (1, 3, 3, 4, 3, 2), (2, 2, 4, 4, 2, 2), (3, 2, 3, 4, 3, 1), (2, 4, 3, 2, 3, 2), (1, 3, 4, 3, 2, 3), (2, 3, 3, 2, 4, 2), (3, 4, 2, 3, 3, 1))
    for f in range(frames):
        for x, tall in enumerate(heights[f % 8]):
            for y in range(4):
                up = 3 - y
                c = "2a2024" if up >= tall else "ffd766" if up == 0 and tall > 2 else "f59a35" if up <= tall - 3 or up == 0 else "e0602a" if up < tall - 1 else "a83a24"
                strip.putpixel((x, y + 16 * f), hexed(c) + (255,))
    return strip


INK = dict(p="efe4c8", t="b88f4a", l="6f9a3c", a="8c3a62", A="5c2140", b="d8c24e", B="a8902e", r="a02a34", y="e2bd52", h="6f9a3c", H="4c7328",
           k="241f24", g="c9a24a", w="e9eef0", u="2f4f8c", i="8fb8de", o="caa347", O="8f6d28", c="f0dba6")
LABELS = {  # as on their icons (gen_item_icons.py): grapes, a hop, gold lettering, an ice crystal
    "red_wine": ["ttttttt", "ppplppp", "ppaAapp", "pppaApp", "pppAppp", "ppppppp", "ttttttt"],
    "white_wine": ["ttttttt", "ppplppp", "ppbBbpp", "pppbBpp", "pppBppp", "ppppppp", "ttttttt"],
    "beer": ["rrrrrrr", "yyyhyyy", "yyhHhyy", "yyhhHyy", "yyyHyyy", "yyyyyyy", "rrrrrrr"],
    "whisky": ["ggggggggg", "kkkkkkkkk", "kkgggggkk", "kkkkkkkkk", "kkkgggkkk", "kkkkkkkkk", "ggggggggg"],
    "vodka": ["uuuuuuuuu", "wwwwwwwww", "wwwiuiwww", "wwwuiuwww", "wwwiuiwww", "wwwwwwwww", "uuuuuuuuu"],
}
CAP = ["OoooO", "occco", "ochco", "occcO", "OoOOO"]  # a crown cap from above, as its icon: the hop on cream


def bottle_glass(base, seed):
    """Bottle glass: its own colour, one soft light up the left of each side."""
    rng, c, img = random.Random(seed), hexed(base), new()
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), lit(c, (-8, -2, 0, -4)[x % 4] + (16 if x == 6 and y % 8 != 5 else 0) + rng.choice((-2, 0, 0, 2))))
    return img


def thinned(img, alpha):
    img.putalpha(alpha)
    return img


def clear(edge=False):
    """Clear glass: all but nothing, a breath of white; its edges a little more of the same."""
    img = new()
    for y in range(16):
        for x in range(16):
            if edge:
                img.putpixel((x, y), (226, 238, 241, 132 if (x + y) % 5 else 150))
            else:
                img.putpixel((x, y), (222, 236, 240, 74 if (x - y) % 16 in (5, 6) else 46))
    return img


def textures():
    return {
        # what a painted machine's bits are when it breaks, and the small parts that are not painted
        "oak": runs("b68a51", 101, (-14, -5, 0, 8), (1, 3, 5, 2), "x", (4, 10)),
        "beam": runs("895832", 102, (-12, -4, 0, 7), (1, 3, 5, 2), "y", (4, 10)),
        "dark": runs("5a3a28", 104, (-8, 0, 6), (2, 5, 2), "x", (3, 8)),
        "staves": staves("8a673a", 106), "keg_staves": staves("6f4f33", 107),
        "iron": runs("45444e", 120, (-7, 0, 6), (2, 6, 2)), "steel": runs("6d7882", 121, (-7, 0, 6), (2, 6, 2)), "silver": sheen("aab3b8", 122, 0.8),
        "brass": sheen("c99a4c", 124, 0.9), "gold": plain("e6b85c", 125, 6), "bronze": runs("98603a", 126, (-8, 0, 7), (2, 6, 2)),
        "roller": lined(runs("7c868d", 129, (-5, 0, 5), (1, 4, 1)), "4c565f", "98a1a7", 0, 16, 3, False),
        "casing": runs("272a31", 201, (-5, 0, 5), (2, 6, 2)), "cream": plain("f1e6cd", 142, 3), "wax": plain("a8343a", 145),
        "glass_green": plain("336840", 160, 3), "glass_pale": plain("6d8836", 161, 3), "glass_brown": plain("653414", 162, 3),
        "glass_whisky": plain("a04c12", 163, 3), "glass_vodka": plain("b3c7d0", 164, 3),
        # small pictures
        "fire": fire(), "embers": art(["kkkkkk", "kkkkkk", "kdkkdk", "ddkddd"], dict(k="2a2226", d="4a3a36")),
        "rosebud": art(["...r..", ".rrpr.", "..rr..", ".gsg..", "..s..."], dict(r="b8394e", p="e07164", g="657745", s="567143")),
        **{f"label_{name}": art(rows, INK) for name, rows in LABELS.items()}, "cap_top": art(CAP, INK),
        # clear glass
        "clear": clear(), "glass_edge": clear(True), "glass_spirits": thinned(bottle_glass("cbd9e0", 164), 118),
        "drink_top": drink_top(), "drink": drink(),
    }


def drink_top():
    """A drink seen from above in a glass or a cup, tinted: its middle light, darker towards the rim, so that it looks round."""
    img = new((238, 238, 238, 255))
    for x in range(3):
        for y in range(3):
            v = (255, 238, 222)[(x != 1) + (y != 1)]
            img.putpixel((x, y), (v, v, v, 255))
    return img


def drink():
    """A drink seen through its glass, tinted: Nookworks' liquid in a bottle, but not itself see-through. The game draws what is by the
    middles of its faces, and a drink's front whose middle was nearer the eye than its glass's was not drawn (tools/check_seethrough.py)."""
    img = Image.open(BOTTLE_LIQUID).convert("RGBA")
    img.putalpha(255)
    return img


def main():
    KIT.mkdir(parents=True, exist_ok=True)
    made = textures()
    for name, img in made.items():
        img.save(KIT / f"{name}.png")
    (KIT / "fire.png.mcmeta").write_bytes((json.dumps({"animation": {"frametime": 4}}) + "\n").encode())
    if "--sheet" in sys.argv:
        s = Image.new("RGBA", (12 * 74, math.ceil(len(made) / 12) * 74), (139, 139, 139, 255))
        for i, img in enumerate(made.values()):
            big = img.crop((0, 0, 16, 16)).resize((70, 70), Image.NEAREST)
            s.alpha_composite(big, (i % 12 * 74 + 2, i // 12 * 74 + 2))
        s.save(sys.argv[sys.argv.index("--sheet") + 1])
    print(f"wrote {len(made)} materials")


if __name__ == "__main__":
    main()
