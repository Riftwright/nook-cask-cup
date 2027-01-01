"""The wood of the add-on's building blocks: the cork oak - its bark, the trunk under it, the cork growing back, the ends, leaves and
sapling - and the panelled front of the Bar Counter in every wood. Drawn by hand, a letter a pixel, four to seven colours a
picture, as vanilla's woods are; nothing is read from vanilla's textures. After the proposals several drew on 2026-12-24
(DECISIONS.md). Run from the mod root:  python tools/textures/gen_wood_textures.py
"""
from pathlib import Path

from PIL import Image

BLOCK = Path(__file__).resolve().parents[2] / "src/main/resources/assets/nookcask/textures/block"


def art(rows, palette):
    """A picture from letters: a dot is clear, any other its colour in the palette."""
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        assert len(row) == 16, row
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), tuple(int(palette[ch][i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    return img


def tones(colours):
    return dict(zip("0123456789", colours.split()))


# ---- the cork oak ----

# its bark: thick pale cork in upright plates three to five pixels wide, broken cracks between them going down to red-dark. The same
# cracks are where the cork comes back on a trunk it was taken from
BARK = [
    "3320433204214233",
    "4320433204214221",
    "3420433204332043",
    "3421433204432053",
    "3321433214432043",
    "4332114333332031",
    "4332053321432031",
    "4332043320422131",
    "2142044320423233",
    "2142144214321434",
    "2142333205320434",
    "5321433204320433",
    "4320433214320421",
    "4320434321421421",
    "3320434214342143",
    "3332333204332143",
]
# the trunk with its cork off: the red mother bark, quiet, its grain in streaks of unequal length
RAW = [
    "2331211232322123",
    "2341121232322123",
    "2342121232321223",
    "3232122233221223",
    "3232022224220223",
    "4232022324220222",
    "4222022323220222",
    "3222022423221232",
    "3222112423221232",
    "3222112423211242",
    "3222212322212242",
    "3322202322202232",
    "2321202332202132",
    "2321202332302132",
    "2321212332312132",
    "2321212232312122",
]
# the ends: the bark's furrows run over the edge, a red ring between it and the wood
LOG_TOP = [
    "4420744207442074",
    "7241424414241424",
    "0155355533555542",
    "745aa9aaaa9aa510",
    "425a86688868a547",
    "443a699999989324",
    "243969868898a344",
    "015a89866896a542",
    "745a89668896a510",
    "423a69888698a347",
    "445a699999989524",
    "245986688668a544",
    "015aaa9aaaa9a542",
    "7255533555535510",
    "4421424144241427",
    "2407442074420744",
]
STRIPPED_TOP = [
    "1011001110111011",
    "1554555545554550",
    "1522332223322351",
    "0525545555455350",
    "1435322333235241",
    "1535244444434251",
    "0524243233435350",
    "1525343223425341",
    "1435342233425251",
    "0535243332435250",
    "1525244444434351",
    "1524322332235351",
    "0435554555545240",
    "1532233222332251",
    "1554555455554550",
    "1011101100111011",
]
# domed clumps lit from above, real gaps between them
LEAVES = [
    "22221.00343....1",
    "01104.00222....0",
    "3032232001003203",
    "222212200..02203",
    "221001000..01001",
    "0343003200...000",
    "0222..220034.333",
    "0010..100322.222",
    "2300000002210010",
    "220033...1033000",
    "01022230330223..",
    "03301213222122..",
    "3222000121000330",
    "12100..343003222",
    "30033..222001213",
    "23322..01000...2",
]
SAPLING = [
    "................",
    ".....585........",
    "...553335..55...",
    "..5331303.5835..",
    "..3303310533315.",
    ".50330.00330330.",
    ".331074.003100..",
    ".1033074..74585.",
    "..000.67.745333.",
    ".585...67723310.",
    ".33306.674..00..",
    "..00.6761.......",
    "......6675......",
    ".......7435.....",
    ".......740......",
    "......6742......",
]
SIDES = {"cork_oak_log": (BARK, "462f25 5a4031 6f5641 836950 957b5f a88e70"),
         "stripped_cork_oak_log": (RAW, "8d4934 9c553a a85f3f b36946 be744e"),
         "stripped_cork_oak_log_1": (BARK, "5c3024 6a3b2c 744331 7d4b37 86513b 8e5840"),  # darkened, the furrows coming back
         "stripped_cork_oak_log_2": (BARK, "6c4634 81624c 8b6e57 937960 9a8167 a0896e")}  # thin new cork, the red still down in them
WOOD = "9a6d4d a97c58 b88b64 c4996f"


def cork_oak():
    out = {name: art(rows, tones(colours)) for name, (rows, colours) in SIDES.items()}
    out["cork_oak_log_top"] = art(LOG_TOP, tones("523e2f 664a39 745b45 9d5638 846a50 a85f3f 9a6d4d 93795b a97c58 b88b64") | {"a": "c4996f"})
    for stage, rim in (("", "9d5638 a85f3f"), ("_1", "6a3e2d 7a4c37"), ("_2", "7b644e 8a725a")):  # each end's rim in its side's colours
        out["stripped_cork_oak_log_top" + stage] = art(STRIPPED_TOP, tones(f"{rim} {WOOD}"))
    out["cork_oak_leaves"] = art(LEAVES, tones("2a3b27 38502d 496436 5f7c42 7a9056"))
    out["cork_oak_sapling"] = art(SAPLING, tones("2a3b27 38502d 5c4833 496436 68583e 5f7c42 776748 847552 7a9056"))
    return out


# ---- the Bar Counter's front ----

# as vanilla paints a trapdoor or a door, its relief in the picture (a sunk panel dark along its top and left, lit along its right and
# foot). Two panels a block with a stile two pixels wide between, half of one at each edge: a run of counters is one long
# panelled front. Rows, from the block's top: 0-1 the top's edge, 2 the moulding, 3 its shadow, 4-11 the panels, 12-15 the toe space
FRONT = [
    "4455444554444554",
    "2332223333222332",
    "3433343333433343",
    "1111011111111011",
    "4344443443444434",
    "3000001430000014",
    "4012225340122253",
    "4022325340223253",
    "3022335430232354",
    "4123235441223354",
    "4155455341545553",
    "3233323332333233",
    "0000000000000000",
    "1101111011101111",
    "1101111011101111",
    "0100101001010010",
]
# six tones a wood, dark to light, after the planks each stands beside
WOODS = {
    "oak": "67502c 7e6237 987843 ab8953 b8945f c9a56b", "spruce": "4b331a 5d4425 6d512c 7a5a34 846239 95734a",
    "birch": "9a875d ab9a6d baaa76 c8b77c d3c085 e0d49a", "jungle": "64432d 7a5539 926541 a4754f b18060 c59674",
    "acacia": "7a3e22 8c4928 9c532d aa5b32 b86538 cc7a49", "dark_oak": "26180a 33200f 3d270e 4a3017 54381b 68492a",
    "mangrove": "541a1b 642424 6f2d2e 7a3734 84443a 9a5b48", "cherry": "c47a76 d6938b dda49c e6b5ae e8c1ba f0d6d0",
    "pale_oak": "b5a6a6 c6b8b8 d3c6c5 e4dad8 efe6e4 fffaf7", "poplar": "6c5e5d 7e6f6c 897c74 978b81 a3978b b4aa9b",
    "crimson": "381a28 482535 572c3f 6a344b 7b3b56 944a69", "warped": "103331 1e4844 265854 2f7069 38847e 4c9c98",
    "bamboo": "836d2e 9b8940 b0a046 c5b14e d3be56 e8d474", "dawnwood": "5a5637 726d47 868056 989266 a6a171 bab583",
}


def main():
    made = cork_oak() | {f"bar/{wood}_front": art(FRONT, tones(colours)) for wood, colours in WOODS.items()}
    for name, img in made.items():
        path = BLOCK / f"{name}.png"
        path.parent.mkdir(parents=True, exist_ok=True)
        img.save(path)
    print(f"wrote {len(made)} woods' textures")


if __name__ == "__main__":
    main()
