"""The add-on's glasses, mugs and cups (dev.nookcask.registry.DrinkVessels): one to four to a block, as Nookworks' Wine
Glass and Mug are: square, four across, thin-walled, the cups with a loop of a handle (kit.py's solids; the look the user
picked, 2026-12-21). Hollow, so what is poured in is seen to rise. Over each vessel its water (tint 0, the water round it)
and an add-on's liquid (tint place + 1, the liquid's colour; not see-through, for a glass before it is: kit/drink), as theirs have,
and on it its head: beer's foam, coffee's crema, cocoa's froth (tint place + 5: client/DrinkTints; the drink's own colour
for one that has none). One held up to drink from is emptied as it is drunk ({@code sinking}).

- Beer mug: a glass mug on a thick foot, a little taller than the china mug.
- Tea cup: cream porcelain, low on its saucer, a gold line under the rim and a small rose on its front and back.
- Coffee cup: jade-green, taller, a band of ivory under its cream rim, on a saucer.
  Held out or drunk from, both are without their saucer ({@code SAUCERS}; client/SaucerSeen draws that where it stays).
- Saucer: the one of both, alone, with the well its cup stands in; and the two cups without it ({@code ALONE}), half a pixel lower.
- Whisky glass: a tumbler of clear glass on a heavy foot.
- Shot glass: small and straight, taller than it is wide, thick-footed.

The spots here are DrinkVessels' shapes, in the same numbers. Run from the mod root: python tools/models/gen_vessels.py
"""
import copy
import json
import sys
from pathlib import Path

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools"))

from gen_item_displays import GUI, displays, gui_for, low  # noqa: E402  Nookworks' transforms for small models
from gen_tableware import box, dish, water  # noqa: E402  Nookworks' tableware geometry

sys.path.insert(0, str(Path(__file__).resolve().parent))
import paint  # noqa: E402
from kit import Kit  # noqa: E402

ASSETS = MOD / "src/main/resources/assets/nookcask"
DATA = MOD / "src/main/resources/data/nookcask"


def keyed(elements, key):
    """A fill's faces drawn with the texture its model names {@code key}: the fills below are made with a stand-in
    key, x, which no model defines (left so, a face draws the missing texture)."""
    for element in elements:
        for face in element["faces"].values():
            face["texture"] = "#" + key
    return elements


def liquid(elements, place, head, unshaded=False):
    """
    An add-on's liquid in the vessel at place, tint index place + 1, and its head on it,
    {@code head} of its height, tint index place + 5. Seen through a glass vessel's side ({@code unshaded}) it is drawn
    without the side faces' darkening: shaded and behind the glass, beer's column was a dull khaki and only its top amber
    (the CLI team's review, V6, 2026-12-08).
    """
    (drink,) = keyed(elements, "liquid")
    foam = copy.deepcopy(drink)
    drink["to"][1] = foam["from"][1] = round(drink["to"][1] - head, 3)
    del drink["faces"]["up"], foam["faces"]["down"]  # where they meet
    half = (foam["to"][0] - foam["from"][0]) / 2
    foam["faces"]["up"] = {"texture": "#top", "uv": [1.5 - half, 1.5 - half, 1.5 + half, 1.5 + half]}  # its picture is three across
    for element, tint in ((drink, place + 1), (foam, place + 5)):
        for face in element["faces"].values():
            face["tintindex"] = tint
        if unshaded:
            element["shade_direction_override"] = "up"  # 26.4 has no "shade": false, and says nothing of one
    return dish({"liquid": "nookcask:block/kit/drink", "top": "nookcask:block/kit/drink_top"}, [drink, foam])


def square(x, z, half, y0, y1):
    """What is in a vessel: a box filling its inside from y0 to y1."""
    return [box([x - half, y0, z - half], [x + half, y1, z + half], "x")]


def handle(k, x, z, y0, y1, tex):
    """A square loop out of the east wall, open between: half a pixel thick, a pixel broad."""
    k.box(x + 2, y1 - 0.5, z - 0.5, x + 3.5, y1, z + 0.5, tex).box(x + 2, y0, z - 0.5, x + 3.5, y0 + 0.5, z + 0.5, tex)
    k.box(x + 3.5, y0, z - 0.5, x + 4, y1, z + 0.5, tex)


def cup(k, x, z, h, body, band, saucer):
    """A cup of china four across: its saucer, its walls half a pixel thick, a band under the rim, the rim cream."""
    if saucer:
        k.sq(x, 0, z, 6, SAUCER, "ivory", up="cream")
    k.sq(x, 0.5, z, 4, 0.5, body, up="cream").hoop(x, 1, z, 4, h - 2, body, 0.5).hoop(x, h - 1, z, 4, 0.5, band, 0.5)
    k.hoop(x, h - 0.5, z, 4, 0.5, "cream", 0.5)


def saucer(k, x, z):
    """A saucer with nothing on it: as much of it as is seen under a cup, and the well the cup stands in."""
    k.hoop(x, 0, z, 6, SAUCER, "ivory", 1, up="cream").sq(x, 0, z, 4, SAUCER / 2, "ivory", up="cream")


def tumbler(k, x, z, w, h):
    """A glass: a thick foot, thin clear walls, and no more than a breath of white along its corners and its rim (the
    user, 2026-12-21, of a drawing with coloured ones: 「屈折色がはっきりしすぎて、変な模様にみえる」)."""
    k.sq(x, 0, z, w, 1, "glass_edge").hoop(x, 1, z, w, h - 1.5, "clear", 0.5).hoop(x, h - 0.5, z, w, 0.5, "glass_edge", 0.5)


# how high a cup stands on its saucer
SAUCER = 0.5


# each vessel: its spots (DrinkVessels), the body at one spot, what is in it (its inside, from the floor to its full
# mark), whether it is of glass, and how much of what is in it is the head (all of it the same numbers as client/CupView's,
# which draws it filling)
def beer_mug(k, x, z):
    tumbler(k, x, z, 4, 7)
    handle(k, x, z, 1.5, 6, "glass_edge")


def beer_mug_fill(x, z):
    return square(x, z, 1.5, 1, 6.25)


def tea_cup(k, x, z, saucer=True):
    cup(k, x, z, 3.5, "cream", "gold", saucer)
    handle(k, x, z, 1, 3, "cream")
    for z0, face in ((z - 2.05, "north"), (z + 2, "south")):  # a small rose on its front and its back
        k.decal(x - 1.2, 0.75, z0, x + 1.2, 2.5, z0 + 0.05, face, "rosebud")


def tea_cup_fill(x, z):
    return square(x, z, 1.5, 1, 2.75)


def coffee_cup_body(k, x, z, saucer=True):
    cup(k, x, z, 4.5, "glaze", "ivory", saucer)
    handle(k, x, z, 1.25, 4, "glaze")


def coffee_cup_fill(x, z):
    return square(x, z, 1.5, 1, 3.75)


def whisky_glass(k, x, z):
    tumbler(k, x, z, 4, 4)


def whisky_glass_fill(x, z):
    return square(x, z, 1.5, 1, 2.75)


def shot_glass(k, x, z):
    tumbler(k, x, z, 2.5, 3.5)


def shot_glass_fill(x, z):
    return square(x, z, 0.75, 1, 2.75)


# the cups', a pixel between two saucers at four
CUPS = {1: [(8, 8)], 2: [(4.5, 7.5), (11.5, 8.5)], 3: [(4.5, 4.5), (11.5, 5), (8, 11.5)], 4: [(4, 4), (12, 4), (4, 12), (12, 12)]}

VESSELS = {
    "beer_mug": ({1: [(8, 8)], 2: [(4.5, 7.5), (11, 8.5)], 3: [(4.5, 5.5), (11, 6), (7.5, 11)], 4: [(5, 5), (11, 5), (5, 11), (11, 11)]},
                 beer_mug, beer_mug_fill, True, 1.25),
    "tea_cup": (CUPS, tea_cup, tea_cup_fill, False, 0.25),
    "coffee_cup": (CUPS, coffee_cup_body, coffee_cup_fill, False, 0.25),
    "whisky_glass": ({1: [(8, 8)], 2: [(5.5, 7.5), (10.5, 8.5)], 3: [(5.5, 6), (10.5, 6.5), (8, 10.5)], 4: [(5, 5), (11, 5), (5, 11), (11, 11)]},
                     whisky_glass, whisky_glass_fill, True, 0.5),
    "shot_glass": ({1: [(8, 8)], 2: [(6, 8), (10, 8)], 3: [(6, 6.5), (10, 6.5), (8, 10)], 4: [(6, 6), (10, 6), (6, 10), (10, 10)]},
                   shot_glass, shot_glass_fill, True, 0.5),
}


# those with a saucer: drunk from by the cup alone (the user, 2026-12-25: 「コーヒーとか飲む時に、ソーサーごと持っちゃってる気がするから
# まだ直ってなかったら直して欲しい」)
SAUCERS = ("tea_cup", "coffee_cup")
# and those cups without it, which stays on the table as they are taken up (the user, 2026-12-26: 「ソーサーはテーブルの上に残る」)
ALONE = {f"saucerless_{name}": name for name in SAUCERS}
IN_HAND = [f"{person}person_{side}hand" for person in ("first", "third") for side in ("left", "right")]


def write(path, data):
    """Written once all is painted (paint.flush)."""
    paint.later(path, data, indent=2)


def count_loot(name):
    """As Nookworks' Wine Glass: a set_count for each count over one, by the block's state, then explosion decay."""
    modifier = [{"type": "minecraft:set_count", "condition": {"type": "minecraft:match_block", "blocks": f"nookcask:{name}",
                                                              "state": {"count": str(n)}}, "count": n} for n in range(2, 5)]
    modifier.append({"type": "minecraft:explosion_decay"})
    return {"type": "minecraft:block", "pools": [{"entries": [{"type": "minecraft:item", "modifier": modifier, "name": f"nookcask:{name}"}],
                                                  "rolls": 1}], "random_sequence": f"nookcask:blocks/{name}"}


def china(draw, spots, sheet):
    """
    Pieces of china on {@code spots}: one, painted in the block's middle, and moved to each. Painted where they stand, on half a
    pixel, no two had the same picture, and a cup's changed as the one beside it was taken up.
    """
    k = Kit()
    draw(k, 8, 8)
    made = k.model(particle="cream", sheet=sheet)
    pieces = []
    for x, z in spots:
        for element in copy.deepcopy(made["elements"]):
            for end in ("from", "to"):
                at = element[end]
                element[end] = [round(at[0] + x - 8, 3), at[1], round(at[2] + z - 8, 3)]
            pieces.append(element)
    return {**made, "elements": pieces}


def lowered(model, by):
    """{@code model} so much lower, its pictures as they were painted where it was."""
    for element in model["elements"]:
        for end in ("from", "to"):
            element[end][1] = round(element[end][1] - by, 3)
    return model


# a sip's ticks (dev.nookcask.drink.HandDrinks: client/DrinkingHand brings the glass up in the first and down in the last)
# from which to which what is in the glass sinks, and in how many steps
DRUNK_FROM, DRUNK_BY, STEPS = 6, 28, 11


def sinking(model, tints, y0):
    """
    What is in a held vessel: {@code model}, and while it is drunk from, less and less of it, down to its foot at y0, by the
    ticks it has been in use: the same model, squeezed.
    """
    def left(part):
        squeezed = {"translation": [0, round(y0 * (1 - part) / 16, 5), 0], "left_rotation": [0, 0, 0, 1], "scale": [1, round(part, 4), 1],
                    "right_rotation": [0, 0, 0, 1]}
        return {"type": "minecraft:model", "model": model, "tints": tints, "transformation": squeezed}

    ticks = (DRUNK_BY - DRUNK_FROM) / STEPS
    entries = [{"threshold": DRUNK_FROM + ticks * i, "model": left(1 - i / STEPS)} for i in range(1, STEPS)]
    entries.append({"threshold": DRUNK_BY, "model": {"type": "minecraft:empty"}})
    return {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "entries": entries,
            "fallback": {"type": "minecraft:model", "model": model, "tints": tints}}


def poured_item(plain, water_model, liquid_model, y0, held=None):
    """
    A vessel's item as Nookworks' Wine Glass's (its gen_tableware.py poured_item, on the drinks API's branch): taken up
    from a table with something in it (component nookworks:poured), it shows it - water or a liquid, tinted by
    nookworks:poured, its head by nookcask:head - in the hand and on a Wooden Tray. Each model in it carries the same
    display transforms ({@code item_display}). Held out or drunk from it is {@code held}, if it is another one then.
    """
    bare = {"type": "minecraft:model", "model": plain}
    if held:
        raised = {"type": "minecraft:condition", "property": "nookcask:off_its_saucer",
                  "on_true": {"type": "minecraft:model", "model": held}, "on_false": bare}
        bare = {"type": "minecraft:select", "property": "minecraft:display_context", "cases": [{"when": IN_HAND, "model": raised}], "fallback": bare}
    tint = {"type": "nookworks:poured"}
    none = {"type": "minecraft:constant", "value": -1}

    def holding(model, tints):
        return {"type": "minecraft:composite", "models": [bare, sinking(model, tints, y0)]}

    return {"model": {
        "type": "minecraft:condition", "property": "minecraft:has_component", "component": "nookworks:poured",
        "on_false": bare,
        "on_true": {"type": "minecraft:select", "property": "minecraft:component", "component": "nookworks:poured",
                    "cases": [{"when": "minecraft:water", "model": holding(water_model, [tint])}],
                    "fallback": holding(liquid_model, [none, tint, none, none, none, {"type": "nookcask:head"}])}}}


# a vessel's slot view grown past Nookworks' cap to this many of the slot's 16 pixels at its longest, where the cap
# leaves it short of reading beside Nookworks' Mug (9 x 11) and our Beer Mug (8 x 12): the icon session's review,
# 2026-12-08 (the Shot Glass stayed 3.5 x 4.5 pixels), and the CLI team's, V1 (the glasses small and alike, the cups a
# size under the Mug)
GUI_TARGET = {"tea_cup": 12.0, "coffee_cup": 12.0, "whisky_glass": 11.5, "shot_glass": 11.0}


def gui_extent(elements):
    """How wide and tall the model is in the slot's view (block/block's turn), in its own pixels: as gui_for measures."""
    import math
    rx, ry = (math.radians(a) for a in GUI["rotation"][:2])
    xs, ys = [], []
    for e in elements:
        for i in range(8):
            x, y, z = (c - 8 for c in (e["from"][0] if i & 1 == 0 else e["to"][0], e["from"][1] if i & 2 == 0 else e["to"][1],
                                        e["from"][2] if i & 4 == 0 else e["to"][2]))
            x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
            y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
            xs.append(x)
            ys.append(y)
    return max(xs) - min(xs), max(ys) - min(ys)


# where a vessel with a handle is held (the user, 2026-12-21: 「コップやジョッキを持つときに、ちゃんと取っ手をつかむようにすると、
# いいと思うな」): the middle of the handle's upright bar, of the one-vessel model, in pixels
HANDLES = {"beer_mug": (11.75, 3.75, 8), "tea_cup": (11.75, 2, 8), "coffee_cup": (11.75, 2.625, 8)}
# the side of a vessel the hand is at, seen from outside: how far from its middle and how high up
SIDES = {**{name: (2, handle[1]) for name, handle in HANDLES.items()}, "whisky_glass": (2, 2), "shot_glass": (1.25, 1.75), "saucer": (2.5, 0.25)}


def turned(rotation, v):
    """{@code v} turned as an item transform turns it: z, then y, then x (vanilla's rotationXYZ)."""
    import math
    x, y, z = v
    rx, ry, rz = (math.radians(a) for a in rotation)
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    return x, y, z


def held_in_the_fist(display, side, handle):
    """
    The hand transforms others see of a vessel: upright, its side at the fist, a glass in it a little, one with a handle
    a little before it, its handle in the fist. Item space with the arm down is +y ahead, +z up the arm, 0 the arm's front
    at its very end: so the model is stood up and turned with its +x, where the handle is, to the back, less the 18 degrees
    an arm with a thing in the hand is raised by; and its side is at the fist's middle, a pixel and a half up the arm. In
    either hand: the game turns a transform over for the left one, and there the vessel stood away from the hand.
    """
    scale = display["thirdperson_righthand"]["scale"]
    rot = [90 - 18, -90, 0]
    _, y, z = turned(rot, (side[0] * scale[0], (side[1] - 8) * scale[0], 0))
    at = [0, round((0.35 if handle else -0.3) - y, 2), round(1.5 - z, 2)]
    display["thirdperson_righthand"] = {"rotation": rot, "translation": at, "scale": scale}
    display["thirdperson_lefthand"] = {"rotation": [rot[0], -rot[1], 0], "translation": at, "scale": scale}


def held_by_handle(display, handle):
    """
    The hand transforms its holder sees of a vessel held by its handle: the handle at the right, a little towards them, the
    vessel left of it. The cup is where it was, only moved over so that its handle is at the hand.
    """
    hx, hy, hz = (c - 8 for c in handle)
    first = display["firstperson_righthand"]
    s, up = first["scale"][0], first["translation"][1]
    for key, turn, side in (("firstperson_righthand", -30, 1), ("firstperson_lefthand", 210, -1)):
        at = turned([0, turn, 0], (hx * s, 0, hz * s))
        display[key] = {"rotation": [0, turn, 0], "translation": [round(side * 1.5 - at[0], 2) + 0.0, up, round(-at[2], 2) + 0.0],
                        "scale": first["scale"]}


def item_display(name, elements):
    """
    How one vessel is shown as an item - in a slot, in the hand, on the ground, in a frame - worked out from its size by
    Nookworks' gen_item_displays, as its Mug's and Wine Glass's are (without them a cup was a speck of 3 x 3 pixels).
    Every model of the item's composite carries it: each is drawn with its own transforms, so a drink layer without them
    sat in the stem under an empty bowl (the Nookworks session's review, N-1).
    """
    _, lo, hi = low(elements)
    display = displays(lo, hi)
    gui = gui_for(elements)
    if name in GUI_TARGET:
        base = gui_for(elements) or {"rotation": GUI["rotation"], "translation": [0, 0, 0], "scale": [GUI["scale"]] * 3}
        scale = round(GUI_TARGET[name] / max(gui_extent(elements)), 2)
        grow = scale / base["scale"][0]
        gui = {"rotation": base["rotation"], "translation": [round(t * grow, 2) + 0.0 for t in base["translation"]],
               "scale": [scale] * 3}
    if gui:
        display["gui"] = gui
    held_in_the_fist(display, SIDES[name], name in HANDLES)
    if name in HANDLES:
        held_by_handle(display, HANDLES[name])
    return {k: display[k] for k in sorted(display)}


def standing_lower(display, by):
    """The transforms of a model that stands {@code by} lower, for it to be where the other one is in every view."""
    lifted = {}
    for view, shown in display.items():
        up = turned(shown["rotation"], (0, by * shown["scale"][0], 0))
        lifted[view] = {**shown, "translation": [round(a + b, 2) + 0.0 for a, b in zip(shown["translation"], up)]}
    return lifted


def on_trays(items):
    """Our vessels go on Nookworks' Wooden Tray (its tag, merged with its own and with any other of ours there)."""
    path = MOD / "src/main/resources/data/nookworks/tags/item/goes_on_trays.json"
    values = json.loads(path.read_text(encoding="utf-8"))["values"] if path.exists() else []
    values += [item for item in items if item not in values]
    write(path, {"values": values})


RECIPES = {
    # glass ones from colourless glass, as Nookworks' Wine Glass; china from white terracotta, as its Mug. Each grid its
    # own (RecipeTests): the mug thick glass all round, the tumbler thin walls of pane on a heavy base of block
    "beer_mug": ({"G": "#c:glass_blocks/colorless"}, ["G G", "GGG"], 3),
    "whisky_glass": ({"P": "#c:glass_panes/colorless", "G": "#c:glass_blocks/colorless"}, ["P P", "GGG"], 6),
    "shot_glass": ({"G": "#c:glass_panes/colorless"}, ["G G", " G "], 6),
    "tea_cup": ({"T": "minecraft:white_terracotta", "N": "#c:nuggets/gold"}, ["TNT", " T "], 4),
    # white china as the tea cup; not Nookworks' Mug's grid (T T over T), whose its own is: five, the saucers with them
    "coffee_cup": ({"T": "minecraft:white_terracotta"}, ["T T", "TTT"], 4),
    # two to a terracotta, as Nookworks' plates
    "saucer": ({"T": "minecraft:white_terracotta"}, ["TT"], 4),
}
ROT = {"north": 0, "east": 90, "south": 180, "west": 270}


def recipe(name):
    key, pattern, count = RECIPES[name]
    write(DATA / f"recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": key,
                                         "pattern": pattern, "result": {"id": f"nookcask:{name}", "count": count}})


def cups_alone(name, whole, seen):
    """
    A cup without its saucer: {@code whole}'s own, painted in its place there and set down as much lower as the saucer is
    high, so that it looks the same with and without. {@code seen}: how the whole is shown as an item.
    """
    spots, body, fill, _, head = VESSELS[whole]
    seen = standing_lower(seen, SAUCER)
    for n in range(1, 5):
        made = china(lambda k, x, z: body(k, x, z, saucer=False), spots[n], whole)
        shown = lowered(dish(made["textures"], made["elements"]), SAUCER)
        layers = {f"{name}_{n}": shown}
        for place, (x, z) in enumerate(spots[n]):
            layers[f"{name}_water_{n}_{place}"] = lowered(water(keyed(fill(x, z), "water")), SAUCER)
            layers[f"{name}_liquid_{n}_{place}"] = lowered(liquid(fill(x, z), place, head), SAUCER)
        for model, layer in layers.items():
            write(ASSETS / f"models/block/{model}.json", {**layer, "display": seen} if n == 1 else layer)
    write(ASSETS / f"blockstates/{name}.json", {"multipart": parts_of(name)})
    write(ASSETS / f"items/{name}.json", poured_item(f"nookcask:block/{name}_1", f"nookcask:block/{name}_water_1_0",
                                                     f"nookcask:block/{name}_liquid_1_0", fill(8, 8)[0]["from"][1] - SAUCER))
    write(DATA / f"loot_table/blocks/{name}.json", count_loot(name))
    # put on a saucer in the grid, with what is in it
    write(DATA / f"recipe/{whole}_on_saucer.json", {"type": "minecraft:crafting_transmute", "category": "misc", "input": f"nookcask:{name}",
                                                    "material": "nookcask:saucer", "result": {"id": f"nookcask:{whole}"}})


def saucers():
    """The saucer alone, one to four to a block where the cups' are."""
    states = {}
    for n in range(1, 5):
        made = china(saucer, CUPS[n], "saucer")
        shown = dish(made["textures"], made["elements"])
        if n == 1:
            shown["display"] = item_display("saucer", made["elements"])
        write(ASSETS / f"models/block/saucer_{n}.json", shown)
        for f, y in ROT.items():
            states[f"count={n},facing={f}"] = {"model": f"nookcask:block/saucer_{n}", **({"y": y} if y else {})}
    write(ASSETS / "blockstates/saucer.json", {"variants": states})
    write(ASSETS / "items/saucer.json", {"model": {"type": "minecraft:model", "model": "nookcask:block/saucer_1"}})
    write(DATA / "loot_table/blocks/saucer.json", count_loot("saucer"))
    recipe("saucer")


def parts_of(name):
    """A vessel's block: by how many there are and which way they face, and what each holds."""
    parts = []
    for n in range(1, 5):
        for f, y in ROT.items():
            turn = {"y": y} if y else {}
            parts.append({"when": {"facing": f, "count": str(n)}, "apply": {"model": f"nookcask:block/{name}_{n}", **turn}})
            for place in range(n):
                parts.append({"when": {"facing": f, "count": str(n), f"drink_{place}": "water"},
                              "apply": {"model": f"nookcask:block/{name}_water_{n}_{place}", **turn}})
                parts.append({"when": {"facing": f, "count": str(n), f"drink_{place}": "liquid"},
                              "apply": {"model": f"nookcask:block/{name}_liquid_{n}_{place}", **turn}})
    return parts


def main():
    for name, (spots, body, fill, clear, head) in VESSELS.items():
        for n in range(1, 5):
            if clear:
                k = Kit()
                for x, z in spots[n]:
                    body(k, x, z)
                made = k.model(particle="clear")
            else:
                made = china(body, spots[n], name)
            elements = made["elements"]
            shown = dish(made["textures"], elements, translucent=clear)
            seen = item_display(name, elements) if n == 1 else None  # the item is the one-vessel model
            if seen:
                shown["display"] = seen
            write(ASSETS / f"models/block/{name}_{n}.json", shown)
            if seen and name in SAUCERS:
                k = Kit()
                body(k, 8, 8, saucer=False)
                write(ASSETS / f"models/block/{name}_held.json", {**k.model(particle="cream", sheet=name), "display": seen})
                cups_alone(next(alone for alone, whole in ALONE.items() if whole == name), name, seen)
            for place, (x, z) in enumerate(spots[n]):
                layers = (water(keyed(fill(x, z), "water")), liquid(fill(x, z), place, head, unshaded=clear))
                if seen:
                    for layer in layers:
                        layer["display"] = seen
                write(ASSETS / f"models/block/{name}_water_{n}_{place}.json", layers[0])
                write(ASSETS / f"models/block/{name}_liquid_{n}_{place}.json", layers[1])
        write(ASSETS / f"blockstates/{name}.json", {"multipart": parts_of(name)})
        write(ASSETS / f"items/{name}.json", poured_item(f"nookcask:block/{name}_1", f"nookcask:block/{name}_water_1_0",
                                                         f"nookcask:block/{name}_liquid_1_0", fill(8, 8)[0]["from"][1],
                                                         f"nookcask:block/{name}_held" if name in SAUCERS else None))
        write(DATA / f"loot_table/blocks/{name}.json", count_loot(name))
        recipe(name)
    saucers()
    on_trays(sorted(f"nookcask:{name}" for name in (*VESSELS, *ALONE, "saucer")))
    paint.flush()
    print(f"wrote {len(VESSELS)} vessels, {len(ALONE)} cups without their saucer, and the saucer")


if __name__ == "__main__":
    main()
