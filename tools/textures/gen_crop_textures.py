"""The plants' textures (dev.nookcask.registry.DrinkCrops): every stage of each crop (the cork oak's are gen_wood_textures.py's).
All original pixel art, drawn flat here with a handful of colours to a shape, then finished with Nookworks' texkit (read
from the checkout beside this one): `shade` with PLANT for the plants, ROUGH for bark, SMOOTH for freshly stripped wood
(texkit's notes: `shade` replaced `finish` in every Nookworks generator). Deterministic. The item icons:
gen_item_icons.py.

How each texture sits on its model (tools/models/gen_crop_models.py) decides where it is drawn:

- barley_stage0..7: vanilla's crop model (four planes), rooted at the bottom edge, as wheat's.
- hop_bine_lower_0..5, hop_bine_upper_2..5: four planes round the pole, 3 px from it, each the whole block wide - the
  bines wind up the middle columns (6-10, round the pole at 7-9), leaves and side arms reach out to the edges.
- grapevine_cutting, grapevine_young, grapevine_trunk: crossed planes whose centre the model puts beside the stake, the
  stem drawn on the texture's centre line (columns 7-8) so it stands on the planes' axis. The canopy is a box,
  grapevine_leaves on every face (its uv taken from where the face is, so a row of vines is one hedge), grapevine_tips
  the shoots standing out of its top (rows 0-3); grapevine_bark the cordon along the fruiting wire. The bunches hang on
  planes just outside the canopy's sides, rows 6-14 (the planes run from 2 to 10 px up): grapevine_bunches_green, then
  each variety's own.
- coffee_shrub_*: ages 0 and 1 on four planes through the middle, the stem in column 8. The grown shrub (2-5) in three
  parts: coffee_shrub_trunk, a box of bark; coffee_shrub_* the branches and the leaves in the shade on two crossed planes
  through the middle; coffee_leaves_* the leaves outside them on four planes round the trunk, a sheet two blocks tall.
- tea_bush: tea_seedling and tea_young on crossed planes; the grown bush a box 13 px high (its sides use rows 3-15:
  leaves down to row 12, the stems under them), tea_bush_top on its top; the flush, pale shoots on planes over the top
  (rows 0-4), and the top's own flushing face.

Run from the mod root:  python tools/textures/gen_crop_textures.py
"""
import math
import random
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))

import texkit  # noqa: E402

BLOCK = MOD / "src/main/resources/assets/nookcask/textures/block"
CLEAR = (0, 0, 0, 0)
VARIETIES = ("cabernet_sauvignon", "merlot", "chardonnay")


# ---- drawing ----

def new():
    return Image.new("RGBA", (16, 16), CLEAR)


def px(img, x, y, c, wrap=False):
    if wrap:
        x, y = x % 16, y % 16
    if 0 <= x < 16 and 0 <= y < 16 and c is not None:
        img.putpixel((x, y), tuple(c[:3]) + (255,))


def opaque(img, x, y):
    return 0 <= x < 16 and 0 <= y < 16 and img.getpixel((x, y))[3] > 0


def curve(img, p0, p1, p2, colour, wrap=False):
    """A quadratic curve from p0 through the pull of p1 to p2, one pixel wide and unbroken; {@code colour} is a colour
    or a function of how far along (0-1) the pixel is. Returns the pixels drawn, in order."""
    pts = []
    steps = 64
    for i in range(steps + 1):
        t = i / steps
        x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0]
        y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1]
        p = (round(x), round(y))
        if not pts or pts[-1][0] != p:
            pts.append((p, t))
    # drop a pixel that only turns a corner (keeps the line one pixel thin)
    thin = []
    for i, (p, t) in enumerate(pts):
        if 0 < i < len(pts) - 1:
            a, b = pts[i - 1][0], pts[i + 1][0]
            if abs(a[0] - b[0]) == 1 and abs(a[1] - b[1]) == 1 and (p[0] == a[0] or p[0] == b[0]) and (p[1] == a[1] or p[1] == b[1]):
                continue
        thin.append((p, t))
    for p, t in thin:
        px(img, p[0], p[1], colour(t) if callable(colour) else colour, wrap)
    return [p for p, _ in thin]


def stamp(img, x, y, rows, palette, flip=False, wrap=False, under=False):
    """Small art placed with its top left at (x, y); '.' is clear; flip mirrors it left to right. With under, it is
    drawn only where the image is still clear (it goes behind what is there)."""
    for j, row in enumerate(rows):
        if flip:
            row = row[::-1]
        for i, ch in enumerate(row):
            if ch == "." or ch == " ":
                continue
            xx, yy = x + i, y + j
            if wrap:
                xx, yy = xx % 16, yy % 16
            if under and opaque(img, xx, yy):
                continue
            px(img, xx, yy, palette[ch])


def over(*layers):
    out = new()
    for layer in layers:
        out.alpha_composite(layer)
    return out



def along(dark, mid, light, high=None, split=(0.3, 0.75)):
    """A stem's colour by how far up it is: dark at the foot, mid, light near the tip, the highlight at the very tip."""
    def colour(t):
        if high is not None and t > 0.95:
            return high
        return dark if t < split[0] else mid if t < split[1] else light
    return colour


def plant(img, seed, **tuning):
    settings = dict(texkit.PLANT)
    settings.update(tuning)
    return texkit.shade(img, seed, material="plain", **settings)


def save(img, folder, name):
    folder.mkdir(parents=True, exist_ok=True)
    img.save(folder / f"{name}.png")


# ---- barley ----
# A glaucous, blue-green grass that goes to straw. Its heads come out in a fan of long awns (the beard, what tells
# barley from wheat at a glance), the grains braided in two rows, and turn gold. Stages 0-4 are placed pixel by pixel
# (the leaves arching out from the tillers, 4 the beards just out of the flag leaves), 5-7 a stand of five heads.

BARLEY_LEAF = {"d": (40, 84, 56), "m": (64, 116, 70), "l": (94, 146, 86), "h": (128, 172, 104)}
BARLEY_TURNING = {"d": (92, 100, 46), "m": (124, 126, 56), "l": (156, 150, 72), "h": (180, 170, 92)}
BARLEY_STRAW = {"d": (118, 98, 48), "m": (154, 130, 68), "l": (184, 158, 88), "h": (204, 180, 108)}
# the lit row of a head (g, its joints e) stays lighter than the shaded one (G, its joints k) all the way down: grains
# that swap light and dark from one row to the next make a chequer that flickers over a field
HEAD_GREEN = {"g": (146, 182, 92), "e": (132, 168, 84), "G": (112, 150, 72), "k": (98, 136, 66), "a": (136, 172, 100)}
HEAD_TURNING = {"g": (200, 184, 96), "e": (186, 168, 84), "G": (160, 142, 68), "k": (144, 126, 58), "a": (184, 172, 106)}
HEAD_RIPE = {"g": (216, 182, 100), "e": (202, 166, 86), "G": (176, 140, 68), "k": (158, 122, 58), "a": (204, 180, 114)}

BARLEY_YOUNG = [
    ["................"] * 13 + [
        "..h.......h.....",
        "..l..h....l...h.",
        ".dm..m..h.m...m."],
    ["................"] * 10 + [
        "...h............",
        "...l......h.....",
        "..l...h...l...h.",
        "..m..l..h.m..l..",
        ".dm..m..l.m..m..",
        ".d...d..m.d..d.."],
    ["................"] * 7 + [
        ".......h........",
        "...h...l...h....",
        "...l..l....l..h.",
        "h..l..m...l...l.",
        ".l.m..m..hm..l..",
        ".m.m.m...lm..m..",
        "..dm.m...m.m.m.h",
        "..d..d..m..m.ml.",
        "..d..d..d..d.d.."],
    ["................"] * 4 + [
        "..h.....h.......",
        "..l.....l....h..",
        "..l..h..l....l..",
        "..m..l.l..h..l..",
        "h.m..l.m..l.l..h",
        ".lm..m.m..l.m.l.",
        ".m.mm..m.l..m.m.",
        ".m..m.mm.m.mm.m.",
        "..dm..m..m.m.m..",
        "..dm..d.dm.d.m..",
        "..d..d..d..d.d..",
        "..d..d..d..d.d.."],
    ["................"] * 2 + [
        "..a.....a.......",
        "..a.....a....a..",
        "..g.....g....a..",
        "..l.....l....g..",
        "..l..h..l....l..",
        "..m..l.lm.h..m..",
        "h.m..l.m..l.lm.h",
        ".lm..m.m..l.m.l.",
        ".m.mm..m.l..m.m.",
        ".m..m.mm.m.mm.m.",
        "..dm..m..m.m.m..",
        "..dm..d.dm.d.m..",
        "..d..d..d..d.d..",
        "..d..d..d..d.d.."],
]
# the grown stand: five heads at five heights, each two pixels broad, its lit row of grains beside the shaded one, the beards a haze of single
# pixels over them; stalks and leaves close together at the foot
BARLEY_GROWN = {
    5: ["................",
        ".......a........",
        "..a....a........",
        "..a....a..a...a.",
        "..a.a..gk.a...a.",
        ".eG.a..eG.a.a.a.",
        ".gk.a..gk.eG.a..",
        ".eG.gk.eG.gk.eG.",
        ".s..eG.s..eG.gk.",
        "hs..gk.sl.s..eG.",
        ".sl.s..s.hs.hs.l",
        ".s.ls.hs.ls..sm.",
        "ms.ms.ls.ms.ls..",
        ".t..tm.t..t.mt.m",
        "dt.dt..tm.tm.t..",
        ".t.dt.dt.dt.dt.d"],
    6: ["........a.......",
        "..a....a........",
        "..a....a..a.....",
        "..aa...aa.a...a.",
        ".gk.a..gk.a.a.a.",
        ".eG.a..eG.gk.a..",
        ".gk.eG.gk.eG.gk.",
        ".eG.gk.eG.gk.eG.",
        ".gk.eG.gk.eG.gk.",
        "hs..gk.s..gk.eG.",
        ".sl.eG.sl.s..gk.",
        ".s.ls..s.hs.ls.l",
        "ms.ms.ls.ls..sm.",
        ".t..tm.t.mt.mt..",
        "dt.dt..tm.t..t.m",
        ".t.dt.dt.dt.dt.d"],
    7: ["...a............",
        "..a.....a.......",
        "..a....a...a....",
        ".aa.a..a..a...a.",
        ".gk.a..aa.a..a..",
        ".eG.a..eG.aa.a..",
        ".gk.eG.gk.eG.aa.",
        ".eG.gk.eG.gk.eG.",
        ".gk.eG.gk.eG.gk.",
        ".k..gk.eG.gk.eG.",
        "hs..eG.k..eG.gk.",
        ".sl.s..sl.s..k.l",
        "ms.ls.hs.ls.ls..",
        ".t..tm.t..tm.tm.",
        "dt.dt..tm.t..t.d",
        ".t.dt.dt.dt.dt.."],
}


def barley(stage):
    img = new()
    if stage < 5:
        stamp(img, 0, 0, BARLEY_YOUNG[stage], {**BARLEY_LEAF, "a": HEAD_GREEN["a"], "g": HEAD_GREEN["g"]})
    else:
        leaf, head = {5: (BARLEY_LEAF, HEAD_GREEN), 6: (BARLEY_TURNING, HEAD_TURNING), 7: (BARLEY_STRAW, HEAD_RIPE)}[stage]
        stamp(img, 0, 0, BARLEY_GROWN[stage], {**leaf, **head, "s": leaf["m"], "t": leaf["d"]})
    return plant(img, 510 + stage)


# ---- hops ----
# Two bines wind up the pole, three-lobed rough leaves at each node. Grown (3), the lowest leaves are stripped, as
# growers strip them, and side arms reach out along which the cones hang: burrs first (4), then the papery pale cones.

# Matte, as a leaf block is (the user, 2026-12-21: 「ホップとかぶどうの葉とか、ちょっとギラギラしすぎてる…もう少し自然な色合いと
# 形に」): the tones close together and a little dull, the lightest only a step over the body, the cones a soft green-gold
HOP_LEAF = {"d": (38, 72, 30), "m": (56, 100, 40), "l": (72, 120, 48), "v": (64, 110, 44), "h": (84, 132, 54)}
HOP_BINE = {"d": (64, 86, 40), "m": (80, 104, 48), "l": (98, 122, 58), "r": (110, 82, 60)}
HOP_CONE = {"s": (80, 104, 44), "d": (96, 124, 54), "m": (118, 146, 66), "l": (138, 164, 80), "h": (156, 178, 94)}
HOP_BURR = {"m": (104, 138, 60), "l": (124, 156, 74)}
# a leaf held out to the left, its stalk at the right of its middle row, its lobes ragged; the small one on the side arms
HOP_LEAF_BIG = [".m.l..", "lmlmd.", "mmvmmm", ".dmmmd", "..d.d."]
HOP_LEAF_SMALL = [".l.", "lmm", ".dm"]
HOP_CONE_ART = [".s.", "mlm", "lmd", "mld", ".d."]


def hop_bines(img, top):
    """The two bines, swinging from side to side a row at a time as they wind round the pole."""
    for phase in (0.0, 3.4):
        last = None
        for y in range(15, top - 1, -1):
            x = round(8 + 1.4 * math.sin((y + phase) * 0.9))
            c = HOP_BINE["m"] if (y + int(phase)) % 3 else HOP_BINE["d"]
            if last is not None and abs(x - last) > 1:
                px(img, (x + last) // 2, y, c)
            px(img, x, y, c)
            last = x


def hop_leaf(img, x, y, side, big=True):
    art = HOP_LEAF_BIG if big else HOP_LEAF_SMALL
    w = max(len(r) for r in art)
    px(img, x + side, y, HOP_BINE["l"])  # its stalk
    if side < 0:
        stamp(img, x - 1 - w, y - len(art) // 2, art, HOP_LEAF, under=True)
    else:
        stamp(img, x + 2, y - len(art) // 2, art, HOP_LEAF, flip=True, under=True)


def hop_arm(img, x, y, side, reach):
    """A side arm out from a node, rising a little toward its tip, small leaves along it; returns its pixels."""
    pts = []
    for i in range(1, reach + 1):
        pts.append((x + side * i, y - i // 3))
        px(img, *pts[-1], HOP_BINE["l"])
    for i, (ax, ay) in enumerate(pts):
        if i % 2 == 1:
            stamp(img, ax - 1, ay - 3, HOP_LEAF_SMALL, HOP_LEAF, flip=side > 0, under=True)
    return pts


def hop_base(half, age):
    """The bines and leaves of one half at one age (3 for every grown age), and where cones hang from it."""
    img = new()
    cones = []
    if half == "lower" and age == 0:
        # the first shoots up out of the rhizome, red at the foot
        for x, top, side in ((7, 11, -1), (9, 10, 1)):
            for y in range(15, top - 1, -1):
                px(img, x, y, HOP_BINE["r"] if y > 13 else HOP_BINE["m"])
            px(img, x + side, top - 1, HOP_BINE["l"])
            stamp(img, x - 3 if side < 0 else x + 1, top - 1, HOP_LEAF_SMALL, HOP_LEAF, flip=side > 0, under=True)
        return img, cones
    grown = age >= 3
    top = 2 if (half == "lower" and age == 1) or (half == "upper" and age == 2) else 0
    hop_bines(img, top)
    if top:
        px(img, round(8 + 1.4 * math.sin(top * 0.9)) + 1, top - 1, HOP_BINE["l"])  # the growing tip, hooked
    bare = 5 if half == "lower" and grown else 0
    for k, y in enumerate(range(13 - bare, top + 1, -3 if grown else -4)):
        side = -1 if k % 2 == 0 else 1
        x = 7 if side < 0 else 9
        if grown:
            arm = hop_arm(img, x, y + 1, side, 6)
            cones += [arm[-1], arm[2]]
            hop_leaf(img, x, y - 1, -side)
        else:
            hop_leaf(img, x, y, side)
            hop_leaf(img, x - side * 2, y - 2, -side, big=False)
    return img, cones


def hop_bine(half, age):
    base, spots = hop_base(half, min(age, 3))
    base = plant(base, 600 + age + 10 * (half == "upper"))
    if age >= 4:
        cones = new()
        for x, y in spots:
            if age == 4:
                px(cones, x, y + 1, HOP_BURR["m"])
                px(cones, x, y + 2, HOP_BURR["l"])
                px(cones, x + 1, y + 2, HOP_BURR["m"])
            else:
                stamp(cones, x - 1, y + 1, HOP_CONE_ART, HOP_CONE)
        base = over(base, plant(cones, 640 + age, clusters=0.3, grain=0.0, size=3))
    return base


# ---- grapevines ----

VINE_BARK = {"d": (72, 54, 40), "m": (104, 80, 58), "l": (136, 110, 82), "h": (160, 136, 104)}
# a step darker than they were, nearer vanilla's leaves as a temperate biome tints them (the user, 2026-12-21: 「バニラやNWに
# 馴染む、自然な」; another AI's look the same day: too bright a green beside the grass)
VINE_LEAF = {"d": (34, 66, 26), "m": (50, 92, 34), "l": (64, 110, 40), "h": (78, 124, 48), "v": (58, 102, 38)}
VINE_SHOOT = ((72, 96, 40), (90, 114, 48), (108, 132, 58), (126, 148, 68))
GRAPE_GREEN = {"s": (92, 118, 46), "d": (72, 118, 44), "m": (104, 152, 58), "l": (146, 188, 84), "h": (184, 214, 120)}
GRAPES = {
    # small, tight, blue-black with a grey bloom
    "cabernet_sauvignon": {"s": (86, 98, 46), "d": (30, 24, 48), "m": (52, 44, 82), "l": (84, 78, 122), "h": (128, 130, 166)},
    # larger, looser, blue-purple
    "merlot": {"s": (86, 98, 46), "d": (50, 26, 60), "m": (84, 46, 96), "l": (122, 78, 132), "h": (160, 128, 176)},
    # green-gold, going amber where the sun takes it
    "chardonnay": {"s": (100, 112, 50), "d": (124, 140, 52), "m": (170, 184, 80), "l": (210, 214, 122), "h": (236, 232, 168)},
}
# bunches, each a cone of berries hanging from its stalk; the small tight one, the big winged one, the compact one
BUNCH_GREEN = ["..s..", ".dmd.", "dmlmd", ".mhm.", ".dmd.", "..d.."]
BUNCH_SMALL = ["..s..", ".dmld", "dmhmd", "mlmdm", "dmlmd", ".mdm.", ".dm..", "..d.."]
BUNCH_WINGED = ["..s...", ".dmdm.", "dmlmld", "mlhmdm", "dmdmlm", ".dmlm.", ".dmd..", "..d..."]
BUNCH_COMPACT = ["..s..", ".mlm.", "dmhmd", "mlmlm", "dmlmd", "mdmlm", ".dmd.", "..d.."]
BUNCH_OF = {"cabernet_sauvignon": BUNCH_SMALL, "merlot": BUNCH_WINGED, "chardonnay": BUNCH_COMPACT}
# grape leaves, five-lobed and toothed, the veins pale: as they hang, one spread wide, and a small one
VINE_LEAF_ART = [".l.l.", "lmlml", "mmvmm", "dmvmd", ".d.d."]
VINE_LEAF_WIDE = ["..l.l.", ".lmhml", "lmmvmm", "dmmvmd", ".dd.d."]
VINE_LEAF_SMALL = [".l.l", "lmml", "mmvm", ".dd."]


def vine_cutting():
    """A cutting just struck: a length of cane with its buds at the nodes, a pair of first leaves and a bud at its
    top. Drawn on the centre line of crossed planes."""
    img = new()
    for y in range(15, 8, -1):
        px(img, 8, y, VINE_BARK["m"] if y % 3 else VINE_BARK["d"])
    for x, y in ((9, 13), (7, 10)):
        px(img, x, y, VINE_BARK["l"])  # the buds at the nodes
    px(img, 8, 8, VINE_SHOOT[1])
    px(img, 8, 7, VINE_SHOOT[2])
    px(img, 8, 6, VINE_SHOOT[3])
    stamp(img, 4, 6, [".l.", "lmm", ".dd"], VINE_LEAF)
    stamp(img, 9, 5, [".l.", "mml", "dd."], VINE_LEAF)
    return plant(img, 700)


def vine_young():
    """A young vine in its first year: a thin woody stem, its green shoot on up to the wire, leaves alternating along it
    and a tendril reaching out."""
    img = new()
    for y in range(15, 9, -1):
        px(img, 8, y, VINE_BARK["m"] if y % 4 else VINE_BARK["d"])
    for y in range(9, 0, -1):
        px(img, 8 + (1 if y in (6, 7, 2) else 0), y, VINE_SHOOT[1] if y > 4 else VINE_SHOOT[2])
    px(img, 8, 0, VINE_SHOOT[3])
    for x, y, flip in ((3, 7, False), (10, 4, True), (3, 1, False)):
        stamp(img, x, y, VINE_LEAF_SMALL, VINE_LEAF, flip=flip, under=True)
    for x, y in ((9, 9), (10, 9), (11, 10), (11, 11), (10, 12)):  # a tendril, curling
        px(img, x, y, VINE_SHOOT[2])
    return plant(img, 701)


def vine_bark():
    """The old wood of the trunk and its arms: shaggy bark peeling in long strips up the trunk, dark between them."""
    img = Image.new("RGBA", (16, 16), VINE_BARK["m"] + (255,))
    rng = random.Random(703)
    for x in range(0, 16, 3):
        y = rng.randrange(16)
        while y < 32:
            run = rng.randrange(4, 9)
            for k in range(run):
                px(img, x, (y + k) % 16, VINE_BARK["d"])
                if k < run - 2:
                    px(img, (x + 1) % 16, (y + k) % 16, VINE_BARK["l"])
            y += run + rng.randrange(2, 4)
    return texkit.shade(img, 704, tile=True, **texkit.PLANT)


# where the leaves of the canopy sit: (column, row) of each one's top left corner on a sheet two blocks tall (row 0 the
# top of the upper block). Placed, not scattered: each leaf to be seen whole or nearly, the light coming through between
# them as through a leaf block, the bottom and top edges ragged. The inner ones are in the shade between the two sides.
VINE_INNER = [(2, 4), (9, 6), (14, 9), (4, 10), (10, 12), (0, 14), (6, 16), (13, 17), (2, 19), (9, 20)]
VINE_OUTER = [(1, 3), (9, 2), (5, 7), (13, 6), (0, 9), (9, 10), (4, 13), (13, 13), (8, 16), (1, 17), (12, 19), (5, 20)]
VINE_SHADE = {"d": (24, 48, 22), "m": (32, 62, 26), "l": (40, 74, 30), "v": (38, 70, 29), "h": (44, 80, 32)}


def vine_canopy(spots, palette, top_row=0):
    """One plane of the leaves on the wires, both blocks of it, {@code top_row} where they start (the young vine's lower).
    Grown on a sheet two blocks tall so a leaf may lie across the two; see-through between the leaves."""
    img = Image.new("RGBA", (16, 32), CLEAR)
    for x, foot, head in ((3, 23, 4), (8, 23, 3), (13, 23, 5)):  # the shoots, tied up between the wires
        for y in range(max(head, top_row + 1), foot):
            img.putpixel(((x + (1 if y % 7 > 3 else 0)) % 16, y), (VINE_SHOOT[0] if y % 4 else VINE_SHOOT[1]) + (255,))
    for i, (x, y) in enumerate(spots):
        if y < top_row:
            continue
        art = VINE_LEAF_WIDE if i % 3 == 0 else VINE_LEAF_SMALL if i % 5 == 2 else VINE_LEAF_ART
        for dy, line in enumerate(art):
            line = line[::-1] if (i * 7) % 3 == 1 else line
            for dx, ch in enumerate(line):
                if ch != "." and y + dy < 32:
                    img.putpixel(((x + dx) % 16, y + dy), palette[ch] + (255,))
    return texkit.shade(img, 705, tile=False, **{**texkit.PLANT, "grain": 0.06})


def vine_top():
    """The canopy from above: leaves across the row, the gap between its two sides half covered."""
    img = new()
    for i, (x, y) in enumerate([(3, 0), (8, 2), (4, 5), (7, 8), (3, 11), (8, 13)]):
        stamp(img, x, y, VINE_LEAF_ART if i % 2 else VINE_LEAF_SMALL, VINE_LEAF, flip=i % 2 == 0, wrap=True)
    return texkit.shade(img, 707, tile=True, **texkit.PLANT)


# where the bunches hang, in three ways a vine may bear (one picked by where it stands): (column, rows down from row 6)
BUNCH_WAYS = {"small": [((0, 0), (5, 2), (11, 1)), ((2, 1), (9, 0)), ((1, 2), (6, 0), (12, 1))],
              "big": [((1, 0), (9, 1)), ((4, 1),), ((0, 1), (7, 0), (12, 2))]}


def vine_bunches(colours, art, green=False, way=0):
    """The bunches along the fruit zone, rows 6-15, tiling side to side: three small ones to a block's width, or two of
    Merlot's big winged ones, with room between them; {@code way} one of BUNCH_WAYS, the bunches elsewhere and fewer
    or more of them."""
    img = new()
    leaf_pal = {"l": VINE_LEAF["l"], "m": VINE_LEAF["m"], "d": VINE_LEAF["d"], "v": VINE_LEAF["v"]}
    for i, (x, down) in enumerate(BUNCH_WAYS["big" if art is BUNCH_WINGED and not green else "small"][way]):
        rows = art if not green else BUNCH_GREEN
        stamp(img, x, 6 + down, rows, colours, wrap=True, flip=(i + way) % 2 == 1)
    # a leaf or two among them, low on the shoots
    stamp(img, 4, 6, [".l.", "lmm", ".d."], leaf_pal, wrap=True, under=True)
    stamp(img, 14, 6, [".l.", "mml", ".d."], leaf_pal, wrap=True, under=True)
    return texkit.shade(img, 706, tile=True, clusters=0.3, grain=0.05, size=3, keep=[colours["h"]])


# ---- coffee ----

COFFEE_LEAF = {"d": (26, 58, 32), "m": (40, 79, 40), "l": (55, 99, 48), "h": (80, 124, 64)}
COFFEE_SHADE = {"d": (18, 42, 24), "m": (28, 58, 30), "l": (38, 74, 36), "h": (50, 90, 44)}  # the leaves inside
COFFEE_WOOD = ((88, 74, 54), (112, 96, 70), (138, 122, 92), (156, 142, 108))
COFFEE_TWIG = (56, 76, 44)
COFFEE_FLOWER = {"w": (244, 244, 236), "g": (206, 212, 200)}
CHERRY_GREEN = {"d": (78, 120, 44), "m": (108, 152, 56), "l": (150, 186, 84)}
CHERRY_RIPE = {"d": (112, 18, 32), "m": (164, 30, 38), "l": (208, 62, 48)}
# coffee leaves, long, pointed and glossy, the midrib lit, on the grown shrub's branches - one hanging under its branch, one held up over it, one pointing out past the branch's tip (each as on the
# right of the trunk; mirrored on the left)
LEAF_DOWN = ["mlh", "dml", ".dm"]
LEAF_UP = [".lh", "lmd", "m.."]
LEAF_TIP = ["lh.", "mlh", ".dm"]
# The grown shrub's branches, from the ground up: (rows up from the ground at the trunk, reach to the left, reach to
# the right, how far it rises on the way out, how far its tip hangs under where it started - negative for a tip held
# up). The leaves stand two pixels out past a branch's reach. A bare foot of trunk, short branches low down, the
# longest half-way up, shorter again and held up toward a rounded crown: a shrub widest in its middle. (Every branch
# drooped and the longest were at the bottom: a fir.)
COFFEE_BRANCHES = ((4, 2, 2, 0, 1), (8, 4, 3, 1, 1), (12, 5, 5, 1, 1), (16, 5, 5, 1, 0), (20, 5, 4, 1, 0),
                   (24, 3, 4, 1, -1), (27, 2, 1, 1, -1))


def coffee_grown():
    """The grown shrub whole, 16 x 32 (the upper block's texture its top half): the trunk, the branches arching out of
    it by COFFEE_BRANCHES - the two sides two rows apart, so they do not line up as tiers - a pair of leaves at every
    other pixel of each, one over it and one under, a leaf past its tip, and a cap of leaves for the crown. Returns it
    with its branches, each a list of the nodes along it where flowers and cherries come, from the trunk outward."""
    img = Image.new("RGBA", (16, 32), CLEAR)

    def dot(x, y, c):
        if 0 <= x < 16 and 0 <= y < 32:
            img.putpixel((x, y), tuple(c[:3]) + (255,))

    def leaf(x, y, rows, flip):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row[::-1] if flip else row):
                if ch != ".":
                    dot(x + i, y + j, COFFEE_SHADE[ch])

    for y in range(31, 4, -1):  # the trunk: thick and dark at its foot, thinner and paler up among the leaves
        dot(7, y, COFFEE_WOOD[0] if y > 24 else COFFEE_WOOD[1])
        if y > 16:
            dot(8, y, COFFEE_WOOD[0])
    branches = []
    for up, left, right, rise, hang in COFFEE_BRANCHES:
        for side, reach, apart in ((-1, left, 0), (1, right, 2)):
            x0, y0 = (7 if side < 0 else 8), 31 - up - apart
            pts = []
            for i in range(reach + 1):  # an arch: up by its rise at mid reach, down to its hang at the tip
                t = i / reach
                y = y0 - round(4 * rise * t * (1 - t)) + round(hang * t * t)
                pts.append((x0 + side * i, y))
            nodes = []
            for i, (x, y) in enumerate(pts[1:], 1):
                dot(x, y, COFFEE_WOOD[0] if i < 2 else COFFEE_TWIG)
            for i, (x, y) in enumerate(pts[1:], 1):
                if i % 2 == 0:
                    leaf(x - (2 if side < 0 else 0), y + 1, LEAF_DOWN, side < 0)
                    if i < reach:
                        nodes.append((x, y))
                else:
                    leaf(x - (2 if side < 0 else 0), y - 3, LEAF_UP, side < 0)
            x, y = pts[-1]
            leaf(x + (-2 if side < 0 else 0), y - 1, LEAF_TIP, side < 0)
            branches.append(nodes)
    # leaves across the trunk higher up, so it shows as a stem at the foot and only in glimpses above
    for x, y, flip in ((6, 18, False), (7, 14, True), (6, 10, False), (7, 6, True), (8, 4, True)):
        leaf(x, y, ["lh", "dm"], flip)
    for j, row in enumerate(["..lh..", ".lmmh.", "lmlmml", "mdmmdm", ".dmld."]):  # the crown
        for i, ch in enumerate(row):
            if ch != ".":
                dot(5 + i, j, COFFEE_LEAF[ch])
    return img, branches


# The leaves outside: a pair of long pointed leaves at a time, hanging out and down from the shrub's middle; how far the
# shrub reaches to each side at a row (from its top, row 0, to the ground, row 31): a rounded crown, widest half-way, a
# hem drawn in over the bare foot of the trunk.
COFFEE_LEAF_OUT = [".lh.", "lmml", ".dml", "..dm", "...d"]  # on the right; mirrored on the left
COFFEE_LEAF_HANG = [".lh", "lml", "dml", ".d."]
COFFEE_REACH = ((2, 3.0), (5, 5.0), (9, 6.5), (13, 7.5), (17, 7.0), (21, 5.5), (25, 4.0))
# where cherries (and flowers before them) sit on the outer leaves: (column, row)
COFFEE_NODES = ((6, 7), (11, 9), (3, 11), (8, 13), (12, 15), (4, 17), (9, 19), (6, 22))


def coffee_reach(row):
    for (r0, w0), (r1, w1) in zip(COFFEE_REACH, COFFEE_REACH[1:]):
        if r0 <= row <= r1:
            return w0 + (w1 - w0) * (row - r0) / (r1 - r0)
    return 0


def coffee_outside(age):
    """A sheet of the outer leaves, 16 x 32, with what they bear. Laid from the hem up, so each leaf lies over the one
    under it; a leaf left out here and there, to see in through."""
    img = Image.new("RGBA", (16, 32), CLEAR)
    rng = random.Random(851)

    def dot(x, y, c, on_leaf=False):
        if 0 <= x < 16 and 0 <= y < 32 and (not on_leaf or img.getpixel((x, y))[3]):
            img.putpixel((x, y), tuple(c) + (255,))

    for k, row in enumerate(range(22, 0, -3)):
        reach = coffee_reach(row + 1)
        x = 7.5 - reach + (k % 2) * 1.5
        while x < 7.5 + reach - 1:
            if rng.random() > 0.12:
                left, middle = x + 1.5 < 6, 6 <= x + 1.5 <= 10
                art = COFFEE_LEAF_HANG if middle else COFFEE_LEAF_OUT
                y = row + rng.choice((-1, 0, 0, 1))
                for j, line in enumerate(art):
                    for i, ch in enumerate(line[::-1] if left else line):
                        if ch != ".":
                            dot(round(x) + i, y + j, COFFEE_LEAF[ch])
            x += 3.2
    for n, (x, y) in enumerate(COFFEE_NODES):
        if age == 3:
            for dx, dy, c in ((0, 0, "w"), (1, 0, "g"), (0, 1, "g")) if n % 2 else ((0, 0, "w"), (1, 1, "w")):
                dot(x + dx, y + dy, COFFEE_FLOWER[c], True)
        elif age > 3:
            colours = CHERRY_GREEN if age == 4 else CHERRY_RIPE
            for dx, dy, c in (((0, 0, "l"), (1, 0, "m"), (1, 1, "d")), ((0, 0, "l"), (0, 1, "d")),
                              ((0, 0, "l"), (1, 0, "m"), (0, 1, "m"), (1, 1, "d")))[n % 3]:
                dot(x + dx, y + dy, colours[c], True)
    keep = [COFFEE_FLOWER["w"], *CHERRY_RIPE.values(), *CHERRY_GREEN.values()]
    return texkit.shade(img, 852, tile=False, **{**texkit.PLANT, "grain": 0.05, "keep": keep})


def coffee_trunk():
    """Smooth grey-brown bark, lit streaks and dark ones up it."""
    img = Image.new("RGBA", (16, 16), COFFEE_WOOD[1] + (255,))
    rng = random.Random(853)
    for x in range(16):
        y = rng.randrange(16)
        for _ in range(2):
            tone = COFFEE_WOOD[rng.choice((0, 0, 2))]
            for k in range(rng.randrange(3, 7)):
                px(img, x, (y + k) % 16, tone)
            y += 8
    return texkit.shade(img, 854, tile=True, **texkit.PLANT)


def coffee_base(half, age):
    img = new()
    if half == "lower" and age == 0:
        # a seedling: a pale stem, its two round seed leaves, the first true pair over them
        for y in range(15, 9, -1):
            px(img, 8, y, COFFEE_WOOD[3] if y < 13 else COFFEE_WOOD[2])
        stamp(img, 4, 9, [".ll.", "lmmm", ".dd."], COFFEE_LEAF)
        stamp(img, 9, 9, [".ll.", "mmml", ".dd."], COFFEE_LEAF)
        stamp(img, 6, 7, ["l.", "md"], COFFEE_LEAF)
        stamp(img, 9, 7, [".l", "dm"], COFFEE_LEAF)
        return img
    if half == "lower" and age == 1:
        # a young shrub: one stem, three pairs of long leaves hanging out from it
        for y in range(15, 1, -1):
            px(img, 8, y, COFFEE_WOOD[1] if y > 8 else COFFEE_WOOD[2])
        for y, reach in ((10, 1), (6, 1), (3, 0)):
            for side in (-1, 1):
                if reach:
                    px(img, 8 + side, y + 1, COFFEE_TWIG)
                x = 8 + side * (reach + 1)
                stamp(img, x - (3 if side < 0 else 0), y, COFFEE_LEAF_OUT[:4] if reach else COFFEE_LEAF_HANG, COFFEE_LEAF, flip=side < 0)
        stamp(img, 7, 0, [".l.", "lmh", ".d."], COFFEE_LEAF)
        return img
    whole, _ = coffee_grown()
    return whole.crop((0, 0, 16, 16)) if half == "upper" else whole.crop((0, 16, 16, 32))


def coffee_fruit(half, age):
    """What the grown shrub bears, laid over its leaves: on some of its branches and not on others - a branch in
    flower or in fruit bears along its whole length - the white flowers at the nodes (age 3), then the cherries packed
    under the branch there, green (age 4) and ripe (age 5) in two or three dark reds, the lightest toward the light.
    (They were scattered one by one over the whole shrub in a bright red, with yellow and orange among them: baubles.)"""
    whole = Image.new("RGBA", (16, 32), CLEAR)
    shrub, branches = coffee_grown()
    rng = random.Random(830)

    def dot(x, y, c):  # on the shrub only: nothing hangs in the air beside it
        if 0 <= x < 16 and 0 <= y < 32 and shrub.getpixel((x, y))[3]:
            whole.putpixel((x, y), tuple(c) + (255,))

    for nodes in branches:
        if rng.random() < 0.25:
            continue
        for x, y in nodes:
            side = 1 if x > 7 else -1
            if age == 3:
                dot(x, y - 1, COFFEE_FLOWER["w"])
                if rng.random() < 0.5:
                    dot(x - side, y, COFFEE_FLOWER["g"])
            else:
                colours = CHERRY_GREEN if age == 4 else CHERRY_RIPE
                for (dx, dy), tone in zip(((0, 1), (-side, 1), (0, 2), (-side, 0))[:rng.randint(2, 4)], "lmdm"):
                    dot(x + dx, y + dy, colours[tone])
    return whole.crop((0, 0, 16, 16)) if half == "upper" else whole.crop((0, 16, 16, 32))


def coffee_shrub(half, age):
    base = coffee_base(half, min(age, 2))
    base = plant(base, 810 + min(age, 2) * 2 + (half == "upper"), keep=[COFFEE_LEAF["h"]])
    if age >= 3:
        fruit = coffee_fruit(half, age)
        base = over(base, plant(fruit, 840 + age, clusters=0.3, grain=0.0, keep=[COFFEE_FLOWER["w"]]))
    return base


# ---- tea ----

TEA_LEAF = {"d": (26, 62, 34), "m": (40, 88, 44), "l": (62, 116, 56), "h": (96, 146, 76)}
TEA_STEM = ((70, 58, 46), (98, 84, 66), (124, 110, 88))
TEA_FLUSH = {"d": (112, 160, 56), "m": (150, 194, 80), "l": (190, 220, 118), "b": (214, 230, 160)}
TEA_LEAF_ART = ["lh", "ml", "dm"]
TEA_LEAF_ART2 = ["hl.", "mml", ".dm"]


def tea_seedling():
    img = new()
    for y in range(15, 8, -1):
        px(img, 8, y, TEA_STEM[1] if y > 12 else (64, 104, 52))
    for x, y, flip in ((5, 11, True), (9, 9, False), (6, 8, True)):
        stamp(img, x, y, TEA_LEAF_ART2, TEA_LEAF, flip=flip)
    px(img, 8, 7, TEA_FLUSH["l"])
    return plant(img, 900)


def tea_young():
    img = new()
    for p0, p1, p2 in (((8, 15), (7, 10), (5, 5)), ((8, 15), (9, 9), (11, 4)), ((8, 15), (8, 9), (8, 3))):
        curve(img, p0, p1, p2, along(TEA_STEM[0], TEA_STEM[1], TEA_STEM[2]))
    spots = [(3, 5), (5, 8), (10, 3), (11, 7), (7, 2), (9, 10), (4, 2), (12, 10), (6, 11), (2, 9), (13, 5)]
    for i, (x, y) in enumerate(spots):
        stamp(img, x, y, TEA_LEAF_ART2 if i % 2 else TEA_LEAF_ART, TEA_LEAF, flip=i % 3 == 0, under=False)
    return plant(img, 901)


def tea_mat(seed, rows, leaves, ragged=False):
    """A close mat of small leaves over {@code rows}, see-through here and there as a leaf block is, the dark inside of the
    bush behind some of the gaps; {@code ragged}, thinning out over its last three rows."""
    img = new()
    rng = random.Random(seed)
    for y in rows:
        for x in range(16):
            if rng.random() < (0.2 if ragged and y >= rows[-1] - 2 else 0.6):
                px(img, x, y, TEA_LEAF["d"])
    for k in range(leaves):
        x, y = rng.randrange(16), rng.choice(rows[:-3] if ragged else rows)
        stamp(img, x, y, TEA_LEAF_ART if k % 2 else ["lh", "mm"], TEA_LEAF, flip=k % 3 == 0, wrap=True)
    return img


def tea_side():
    """The hedge's side: leaves down to the ground nearly, thin and ragged at its foot, where the stems inside show."""
    return texkit.shade(tea_mat(902, range(0, 15), 32, ragged=True), 903, tile=False, **texkit.PLANT)


def tea_inner():
    """What is seen through it: the stems forking up the middle of the bush and the leaves on its far side, in the shade."""
    img = new()
    rng = random.Random(907)
    shade = {"d": (30, 54, 30), "m": (38, 68, 36), "l": (46, 80, 42), "h": (52, 88, 46)}
    for k in range(22):
        stamp(img, rng.randrange(1, 14), rng.randrange(3, 10), TEA_LEAF_ART if k % 2 else ["lh", "mm"], shade, flip=k % 3 == 0)
    for x, y in ((8, 15), (8, 14), (7, 13), (9, 13), (6, 12), (10, 12), (5, 11), (10, 11), (5, 10), (11, 10), (4, 9), (12, 9), (8, 13), (8, 12), (8, 11)):
        px(img, x, y, TEA_STEM[1] if y < 14 else TEA_STEM[0])
    return texkit.shade(img, 908, **texkit.PLANT)


def tea_top(flush):
    base = texkit.shade(tea_mat(904, range(0, 16), 34), 905, tile=True, **texkit.PLANT)
    if not flush:
        return base
    shoots = new()
    rng = random.Random(906)
    for k in range(11):
        x, y = rng.randrange(16), rng.randrange(16)
        stamp(shoots, x, y, ["b.", "ml"], TEA_FLUSH, wrap=True)
    return over(base, shoots)


def tea_flush():
    """The flush, standing over the clipped top: two leaves and a bud on each pale new shoot, rows 0-3."""
    img = new()
    for i, x in enumerate((1, 4, 6, 9, 11, 14)):
        h = 2 + (i % 2)
        for y in range(3, 3 - h, -1):
            px(img, x, y, TEA_FLUSH["d"])
        px(img, x, 3 - h, TEA_FLUSH["b"])
        px(img, x - 1, 3 - h + 1, TEA_FLUSH["l"])
        px(img, x + 1, 3 - h + 2, TEA_FLUSH["m"])
    return img


# ---- all of it ----

def blocks():
    out = {}
    for stage in range(8):
        out[f"barley_stage{stage}"] = barley(stage)
    for age in range(6):
        out[f"hop_bine_lower_{age}"] = hop_bine("lower", age)
    for age in range(2, 6):
        out[f"hop_bine_upper_{age}"] = hop_bine("upper", age)
    out["grapevine_cutting"] = vine_cutting()
    out["grapevine_young"] = vine_young()
    out["grapevine_bark"] = vine_bark()
    for name, sheet in (("grapevine_leaves", vine_canopy(VINE_OUTER, VINE_LEAF)), ("grapevine_inner", vine_canopy(VINE_INNER, VINE_SHADE)),
                        ("grapevine_leaves_young", vine_canopy(VINE_OUTER, VINE_LEAF, 9)),
                        ("grapevine_inner_young", vine_canopy(VINE_INNER, VINE_SHADE, 9))):
        out[f"{name}_upper"] = sheet.crop((0, 0, 16, 16))
        out[f"{name}_lower"] = sheet.crop((0, 16, 16, 32))
    out["grapevine_leaves_top"] = vine_top()
    for way, end in enumerate(("", "_b", "_c")):
        out[f"grapevine_bunches_green{end}"] = vine_bunches(GRAPE_GREEN, BUNCH_GREEN, green=True, way=way)
        for v in VARIETIES:
            out[f"{v}_bunches{end}"] = vine_bunches(GRAPES[v], BUNCH_OF[v], way=way)
    for age in range(6):
        out[f"coffee_shrub_lower_{age}"] = coffee_shrub("lower", age)
    for age in range(2, 6):
        out[f"coffee_shrub_upper_{age}"] = coffee_shrub("upper", age)
        sheet = coffee_outside(age)
        out[f"coffee_leaves_upper_{age}"] = sheet.crop((0, 0, 16, 16))
        out[f"coffee_leaves_lower_{age}"] = sheet.crop((0, 16, 16, 32))
    out["coffee_shrub_trunk"] = coffee_trunk()
    out["tea_seedling"] = tea_seedling()
    out["tea_young"] = tea_young()
    out["tea_bush_side"] = tea_side()
    out["tea_bush_inner"] = tea_inner()
    out["tea_bush_top"] = tea_top(False)
    out["tea_bush_top_flush"] = tea_top(True)
    out["tea_flush"] = tea_flush()
    return out


def main():
    for name, img in blocks().items():
        save(img, BLOCK, name)
    print("wrote the plants' block textures")


if __name__ == "__main__":
    main()
