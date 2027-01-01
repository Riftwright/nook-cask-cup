"""Textures of the add-on's own for the winery's and brewery's machines (tools/models/gen_machines.py uses them beside
vanilla's bricks, oak and iron, referenced by name). Drawn flat - a few colours, clear shapes - then shaded by
Nookworks' texkit as its own are (shade, by material). The icons of what the machines leave are gen_item_icons.py's.
Original work, deterministic. Run from the mod root:  python tools/textures/gen_machine_textures.py [--sheet OUT.png]

- window_glass: a sight glass's pane;
- grapes_red, grapes_white, barley_grain, malt_grain, roaster_beans (green), roasted_beans, tea_withered, tea_leaves_1 to 5 (rolled, turning from
  green to done): what is in a machine, heaped; press_cake: the pomace, packed in the basket; charcoal_bed: the filter's;
"""
import random
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))

import texkit  # noqa: E402

BLOCK = MOD / "src/main/resources/assets/nookcask/textures/block"


def canvas():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 255))


def window_glass():
    """A sight glass's pane: clear, with one short glint slanting over every few pixels of it."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            k = (x + y) % 8
            if k in (2, 3) and (x // 2 + y // 4) % 2 == 0:
                img.putpixel((x, y), (214, 236, 240, 110))
    return img


def in_rows(rng, rows, across):
    """Places in rows pushed out of line: where round things that fill the ground lie."""
    out = []
    for i, y in enumerate(rows):
        start = rng.randrange(across)
        for x in range(0, 16, across):
            out.append(((x + start + rng.choice((0, 0, 1))) % 16, y))
    return out


def scattered(shapes, ramps, ground, seed, apart, share=None, rows=None):
    """
    Things lying thick on each other, tile to tile: each of {@code shapes} (rows of digits, steps on a ramp, dark to light; a dot is
    clear) laid at places no nearer each other than {@code apart}, on till none finds one, each in one of {@code ramps} ({@code share}: how
    often each), those further down the picture over the ones above them. {@code ground}: what is seen between; {@code rows}: laid in rows instead
    (their heights), {@code apart} the way from one to the next.
    """
    rng = random.Random(seed)
    img = canvas()
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), ground + (255,))
    places = in_rows(rng, rows, apart) if rows else []
    for _ in range(0 if rows else 4000):
        x, y = rng.randrange(16), rng.randrange(16)
        if all(min(abs(x - i), 16 - abs(x - i)) ** 2 + (1.15 * min(abs(y - j), 16 - abs(y - j))) ** 2 >= apart ** 2 for i, j in places):
            places.append((x, y))
    last = None
    for x, y in sorted(places, key=lambda p: (p[1], p[0])):
        shape = rng.choice([s for s in shapes if s is not last] or shapes)  # no two of a kind running
        last = shape
        ramp = rng.choices(ramps, share)[0]
        for r, row in enumerate(shape):
            for c, ch in enumerate(row):
                if ch != ".":
                    img.putpixel(((x + c) % 16, (y + r) % 16), ramp[int(ch)] + (255,))
    return img


def tones(colours):
    return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) for c in colours.split()]  # noqa: E203


BERRIES = [(".33.", "3432", "3221", ".11."), (".32.", "3431", "3221", ".11.")]


def grapes(ramps, stalk, seed):
    """Grapes tipped in a heap: round berries four pixels across, lit on their upper left, some riper than others, a bit of
    stalk here and there."""
    img = scattered(BERRIES, ramps, ramps[0][0], seed, 4, (5, 3, 2), rows=(0, 3, 6, 9, 13))
    rng = random.Random(seed)
    for _ in range(3):
        x, y = rng.randrange(16), rng.randrange(16)
        for dx, dy in ((0, 0), (1, 0), (1, 1)):
            img.putpixel(((x + dx) % 16, (y + dy) % 16), stalk + (255,))
    return img


def kernels(ramps, seed):
    """Grain spread thick: small kernels lying every way, each with its lit back and its shadow under it."""
    shapes = [("32", "21"), ("332", "011"), (".3", "32", "10"), ("3.", "23", "01"), ("3", "2", "0"), (".33", "210"), ("33.", "012")]
    return scattered(shapes, ramps, ramps[0][1], seed, 2.25)


def beans(ramps, seed):
    """Coffee beans: ovals with the cleft down their flat side, some lying on it and showing their backs."""
    shapes = [(".33.", "3113", ".22."), (".3.", "312", "312", ".2."), (".33", "312", "22."), ("33.", "213", ".22"), (".33.", "3332", ".21.")]
    return scattered(shapes, ramps, ramps[0][0], seed, 4, rows=(0, 3, 6, 10, 13))


def leaves(ramps, seed):
    """Tea on its way: leaves rolled into twists, three to five pixels long and a little bent, lying across each other."""
    shapes = [("33..", "1233", "..11"), ("..33", "3321", "11.."), ("333.", ".112"), (".332", "31.."), ("3.", "32", "13", ".1"), (".3", "32", "31", "1."),
              ("3323", "1.11")]
    return scattered(shapes, ramps, ramps[0][0], seed, 2.15)


def cake():
    """What is left of pressed grapes: skins flattened on each other, a pip or a bit of stalk among them."""
    ramps = [tones("2c0f1f 4a1a33 662745 83395c"), tones("260c1a 3e152b 55203a 70304e"), tones("4d3a20 6d5430 8c6f42 a98a58")]
    shapes = [("333", "221", "11."), (".33", "322", "211"), ("3322", "2111"), ("32", "21")]
    return scattered(shapes, ramps, (30, 11, 21), 33, 2.3, (6, 4, 1))


CHARCOAL = [  # lumps two and three pixels across, 0 the black between them; 1 to 3 one lump's tones, a to c another's
    "3320cb20",
    "32103321",
    "21102211",
    "00c3010c",
    "3cb20a0b",
    "2ba103cb",
    "1a003221",
    "0cb32110",
]


def charcoal_bed():
    """Charcoal in lumps, each with a broken edge that catches the light, small enough for its window's five pixels to show some."""
    tone = dict(zip("0123", tones("0f0e11 29272c 423f47 6d6a74"))) | dict(zip("abc", tones("222025 38353c 57545e")))
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), tone[CHARCOAL[y % 8][x % 8]] + (255,))
    return img


def all_textures():
    return {
        ("block", "press_cake"): cake(),
        ("block", "window_glass"): window_glass(),
        ("block", "grapes_red"): grapes([tones("230c20 411833 65294f 8c4470 bd7fa5"), tones("1e0a1e 38142f 572346 7a3a64 a76d95"),
                                         tones("2c0d1c 511a2e 7a2c45 a24a63 cc8596")], (92, 98, 48), 41),
        ("block", "grapes_white"): grapes([tones("3f4a16 6b7a2a 98a645 bcc56a dfe2a0"), tones("3a4413 5f6e25 879639 aab65c cdd38c"),
                                           tones("4a4a17 7d762b ab9f47 cdc06c e8dd9f")], (112, 92, 52), 42),
        ("block", "barley_grain"): kernels([tones("8a6630 ae8743 cda65c e4c47e"), tones("83602c a27c3c c09a52 d8b670")], 43),
        ("block", "malt_grain"): kernels([tones("5f3d1c 80562a a3743c bf9153"), tones("573719 744c24 946835 af824a")], 44),
        ("block", "tea_withered"): leaves([tones("333a20 4c5630 6a7440 8c9458"), tones("2f361e 465030 616b3b 818a52")], 46),
        ("block", "tea_leaves_1"): leaves([tones("22381c 355428 4e7436 719448"), tones("1f331a 304d25 476a32 678842")], 47),
        ("block", "tea_leaves_2"): leaves([tones("36381c 535528 737236 95914a"), tones("323319 4c4e25 6a6932 888644")], 47),
        ("block", "tea_leaves_3"): leaves([tones("402c18 624324 855d32 a87c46"), tones("3a2816 5a3d21 7a552e 9b7140")], 47),
        ("block", "tea_leaves_4"): leaves([tones("3f2015 63351f 88492a ab6a3f"), tones("391d13 5a301c 7c4226 9e6039")], 47),
        ("block", "tea_leaves_5"): leaves([tones("2b1510 45231a 623426 855038"), tones("261310 3d1f18 572e22 774632")], 47),
        ("block", "roaster_beans"): beans([tones("4c5530 74804a 9ba66a c2c993"), tones("465029 697542 8e9960 b3bb84")], 45),
        ("block", "roasted_beans"): beans([tones("1c0f0a 341d13 523121 7a5038"), tones("180d09 2c1810 462a1c 6a4430")], 45),
        ("block", "charcoal_bed"): charcoal_bed(),
    }


def sheet(textures, out):
    """Every texture at 8x, and at 1-3x on a slot's grey, for looking at."""
    items = list(textures.items())
    w = 16 * 8 + 8
    img = Image.new("RGBA", (w * len(items), 16 * 8 + 16 * 3 + 24), (139, 139, 139, 255))
    for i, ((_, name), tex) in enumerate(items):
        big = tex.resize((128, 128), Image.NEAREST)
        img.paste(big, (i * w, 0), big)
        x = i * w
        for s in (1, 2, 3):
            small = tex.resize((16 * s, 16 * s), Image.NEAREST)
            img.paste(small, (x, 136), small)
            x += 16 * s + 4
    img.save(out)


def main():
    BLOCK.mkdir(parents=True, exist_ok=True)
    textures = all_textures()
    for (_, name), tex in textures.items():
        tex.save(BLOCK / f"{name}.png")
    if "--sheet" in sys.argv:
        sheet(textures, sys.argv[sys.argv.index("--sheet") + 1])
    print(f"wrote {len(textures)} machine textures")


if __name__ == "__main__":
    main()
