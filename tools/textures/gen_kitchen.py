"""The kitchen's pictures and models (dev.nookcask.registry.DrinkKitchen): the cheese, from curd to a ripe wheel. Original pixel
art, drawn flat with a few colours to a shape and finished with Nookworks' texkit, as the rest; the icons ringed in a dark shade
of their own colour (its itemkit).

- cheese_wheel_{top,side,cut}_0..3: a wheel six pixels high and twelve across, round in whole pixels, at each of its four
  ages; `cut` is what shows where a quarter has been taken. Its models are the quarters left of it (slices 4 to 1).
- models/dish/nookcask/<item>: what a dish is on Nookworks' Plate or table (its DishModels finds them by their files): the food
  alone, for the plate is drawn under it; models/dish_in_pot/nookcask/<item> what lies in its Iron Pot.

Run from the mod root:  python tools/textures/gen_kitchen.py
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))

import itemkit  # noqa: E402
import texkit  # noqa: E402
from gen_tableware import blob, box, disc, wobble  # noqa: E402

ASSETS = MOD / "src/main/resources/assets/nookcask"
BLOCK = ASSETS / "textures/block"
ITEM = ASSETS / "textures/item"
CLEAR = (0, 0, 0, 0)
NS = "nookcask"
DISH = f"{NS}:block/dish/"


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((json.dumps(data, indent=2) + "\n").encode("utf-8"))


def save(img, folder, name):
    folder.mkdir(parents=True, exist_ok=True)
    img.save(folder / f"{name}.png")


def new():
    return Image.new("RGBA", (16, 16), CLEAR)


def px(img, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16 and c is not None:
        img.putpixel((int(x), int(y)), tuple(c[:3]) + (255,))


# ---- the icons ----

CHEESE_ROWS = itemkit.check([
    "................",
    "................",
    "................",
    "...........tt...",
    "........tttTTs..",
    ".....tttTTTTTs..",
    "..tttTTTTTTTTs..",
    ".ttTTTTTTTTTTs..",
    ".fffffffffffss..",
    ".fFFFFFFFFFFFs..",
    ".fFFFFFFFFFFFs..",
    ".fFFFFFFFFFFFs..",
    ".fFFFFFFFFFFFs..",
    ".ffffffffffffs..",
    "................",
    "................"])


def wedge(pal, holes=(), hole=None):
    img = itemkit.paint(CHEESE_ROWS, pal)
    for x, y in holes:
        px(img, x, y, hole)
    return texkit.outline(img, lit=0.82, dark=0.6)


def fresh_cheese():
    return wedge({"t": (252, 250, 240), "T": (246, 242, 226), "f": (238, 230, 206), "F": (232, 222, 194), "s": (208, 194, 160)})


def aged_cheese():
    return wedge({"t": (252, 222, 122), "T": (246, 206, 92), "f": (238, 186, 66), "F": (232, 174, 54), "s": (176, 108, 34)},
                 ((4, 10), (5, 10), (4, 11), (9, 9), (8, 11), (9, 11), (9, 12), (11, 10), (6, 5 + 7), (8, 6), (11, 5)), (202, 136, 36))


CURD_COLOURS = {"w": (252, 250, 242), "W": (242, 238, 224), "s": (222, 216, 198), "d": (196, 190, 172)}
CURD_ICON = itemkit.check([
    "................",
    "................",
    "................",
    "................",
    "................",
    "......www.......",
    ".....wwWWs......",
    ".....wWWWs.ww...",
    "...wwsWWsswWWs..",
    "..wwWWssdwwWWs..",
    "..wWWWsdwWWWWs..",
    ".wwsWssddsWWsd..",
    ".wWWsdwwwdssdww.",
    ".sWWswwWWWsdwWs.",
    "..ssdsWWWssdssd.",
    "................"])


def icons():
    table = {"curd": itemkit.sprite(CURD_ICON, CURD_COLOURS, lit=0.84, dark=0.68), "cheese": fresh_cheese(), "aged_cheese": aged_cheese()}
    for name, img in table.items():
        save(img, ITEM, name)
        write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{name}"}})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}"}})


# ---- the wheel of cheese ----

# at each age: the rind on top, its shade at the rim, the side, the paste where it is cut, and the holes in it
WHEEL = [((250, 247, 236), (236, 230, 212), (240, 234, 216), (250, 246, 232), None),
         ((246, 234, 196), (230, 212, 164), (234, 218, 172), (252, 242, 210), None),
         ((240, 208, 128), (218, 176, 90), (224, 184, 98), (250, 226, 150), (230, 194, 110)),
         ((214, 150, 58), (178, 112, 36), (188, 120, 42), (248, 204, 96), (214, 154, 52))]


def wheel_textures():
    for age, (top, rim, side, cut, hole) in enumerate(WHEEL):
        mottled = lambda c, x, y, s, n=6, d=8: tuple(v - d for v in c) if wobble(x, y, s, n) == 0 else c
        t = new()
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - 7.5, y - 7.5)
                px(t, x, y, mottled(rim if r > 5 else top, x, y, 5 + age))
        if age == 3:  # the cloth's weave pressed into the ripe rind
            for i in range(3, 13):
                for j in (5, 10):
                    px(t, i, j, tuple(v - 14 for v in top))
                    px(t, j, i, tuple(v - 14 for v in top))
        s = new()
        for y in range(16):
            for x in range(16):
                px(s, x, y, mottled(tuple(v - 16 for v in side) if y in (10, 15) else side, x, y, 15 + age))
        c = new()
        for y in range(16):
            for x in range(16):
                px(c, x, y, side if y in (10, 15) else mottled(cut, x, y, 25 + age, 9, 6))
        if hole:
            for x, y in ((3, 12), (6, 13), (7, 13), (5, 11), (10, 12), (11, 12), (10, 13), (13, 14), (9, 14), (12, 11)) if age == 3 else ((4, 13), (7, 12), (11, 13), (13, 12)):
                px(c, x, y, hole)
        for name, img, seed in (("top", t, 61), ("side", s, 62), ("cut", c, 63)):
            save(texkit.shade(img, seed + age, material="plain", keep=[hole] if hole else [], **texkit.SMOOTH), BLOCK, f"cheese_wheel_{name}_{age}")


def wheel_elements(slices):
    """The quarters left of a wheel, a pixel to a step: the last to go is to the north-west, then north-east, south-west."""
    round_ = disc(8, 8, 6.1)
    out = []
    for north in (True, False):
        have = [x0 for x0, there in ((0, slices >= (1 if north else 3)), (8, slices >= (2 if north else 4))) if there]
        if not have:
            continue
        area = (min(have), max(have) + 8, 0 if north else 8, 8 if north else 16)
        for e in blob(round_, 0, 6, "side", step=1, area=area, top="top", bottom="top"):
            (x0, _, z0), (x1, _, z1) = e["from"], e["to"]
            if x1 == 8:
                e["faces"]["east"]["texture"] = "#cut"
            if north and z1 == 8 and slices < 4:
                e["faces"]["south"]["texture"] = "#cut"
            out.append(e)
    return out


def wheel():
    wheel_textures()
    variants = {}
    for age in range(4):
        for slices in range(1, 5):
            name = f"cheese_wheel_{age}" + ("" if slices == 4 else f"_slices{slices}")
            write(ASSETS / f"models/block/{name}.json", {"parent": "minecraft:block/block", "textures": {
                **{k: f"{NS}:block/cheese_wheel_{k}_{age}" for k in ("top", "side", "cut")}, "particle": f"{NS}:block/cheese_wheel_cut_{age}"},
                # an item, it fills its slot: a low thing twelve across was a crumb in it at a block's own size
                "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, 3.2, 0], "scale": [0.86, 0.86, 0.86]}},
                "elements": wheel_elements(slices)})
            variants[f"age={age},slices={slices}"] = {"model": f"{NS}:block/{name}"}
    write(ASSETS / "blockstates/cheese_wheel.json", {"variants": variants})
    model = lambda age: {"type": "minecraft:model", "model": f"{NS}:block/cheese_wheel_{age}"}
    write(ASSETS / "items/cheese_wheel.json", {"model": {"type": "minecraft:select", "property": "minecraft:block_state", "block_state_property": "age",
                                                          "cases": [{"when": str(age), "model": model(age)} for age in (1, 2, 3)], "fallback": model(0)}})


# ---- the dishes, as they lie on a plate and in the pot ----

def picture(name, colours, seed, weights):
    """A 16-pixel material: its colours mixed in clumps."""
    img = new()
    for y in range(16):
        for x in range(16):
            n = wobble(x // 2 + (y // 2) % 2, y // 2, seed, 100) if wobble(x, y, seed + 7, 5) else wobble(x, y, seed + 3, 100)
            total, c = 0, colours[-1]
            for colour, w in zip(colours, weights):
                total += w
                if n < total:
                    c = colour
                    break
            px(img, x, y, c)
    save(texkit.shade(img, seed, **texkit.SMOOTH), BLOCK / "dish", name)
    return DISH + name


def dish(path, textures, elements):
    write(ASSETS / f"models/{path}.json", {"parent": "minecraft:block/block", "textures": {**textures, "particle": next(iter(textures.values()))},
                                           "elements": elements})


def dishes():
    # a quarter of a wheel lying on its cut foot: rind round the back, the paste to the front
    for name, age in (("cheese", 0), ("aged_cheese", 3)):
        quarter = []
        for e in blob(lambda x, z: x < 8 and z < 8 and math.hypot(x - 8, z - 8) <= 6.1, 0, 3, "side", step=1, area=(0, 8, 0, 8), top="top", bottom="top"):
            if e["to"][0] == 8:
                e["faces"]["east"]["texture"] = "#cut"
            if e["to"][2] == 8:
                e["faces"]["south"]["texture"] = "#cut"
            for end in ("from", "to"):
                e[end] = [e[end][0] + 3, e[end][1], e[end][2] + 3]
            quarter.append(e)
        dish(f"dish/nookcask/{name}", {k: f"{NS}:block/cheese_wheel_{k}_{age}" for k in ("top", "side", "cut")}, quarter)
    curds = picture("curds", [(222, 216, 198), (240, 236, 222), (252, 250, 242)], 926, (22, 40))
    dish("dish_in_pot/nookcask/curd", {"c": curds}, [box([5, 0, 5.5], [8, 2, 8.5], "c"), box([8, 0, 7], [11, 2.5, 10], "c"), box([6, 0, 9], [8.5, 1.5, 11], "c"),
                                                       box([8.5, 0, 4.5], [10.5, 1.5, 6.5], "c")])
    # in the Basket Press, as the grapes are (gen_machines.py)
    side = {"uv": [3.5, 5, 12.5, 13], "texture": "#curds"}
    dish("block/basket_press_curd", {"curds": curds}, [{"from": [3.5, 3, 3.5], "to": [12.5, 11, 12.5], "faces": {
        **{f: side for f in ("west", "east", "north", "south")}, "up": {"uv": [3.5, 3.5, 12.5, 12.5], "texture": "#curds"}}}])


def main():
    icons()
    wheel()
    dishes()
    print("wrote the kitchen's pictures and models")


if __name__ == "__main__":
    main()
