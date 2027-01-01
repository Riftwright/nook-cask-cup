"""Models of bottling (dev.nookcask.bottling): the bottles as they stand - in the hand, on the ground, in a frame, set
down on a table, under the Bottler's filler - and their flat icons in the inventory (vanilla's way with a spyglass);
the Bottler with its handle and the axle a drive meets; the set-down bottles' block, which its renderer draws.

The bottles are square, as Nookworks' tableware is, a label on their front and back, their corks under wax (the look the
user picked, 2026-12-21). Each bottle stands on its foot at 0 in the middle of its space (the renderers
draw it there at its own size). Textures by tools/textures/gen_kit_textures.py; the corks and
caps in the Bottler's magazine, gen_bottle_textures.py's. Run from the mod root:
python tools/models/gen_bottles.py
"""
import sys
from pathlib import Path

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools"))

import paint  # noqa: E402
from gen_machines import IRON, blockstate, drive_axle, joined, model, write  # noqa: E402
from gen_vessels import held_in_the_fist  # noqa: E402
from kit import Kit, heap, side_crank  # noqa: E402
from gen_item_displays import displays  # noqa: E402  Nookworks' transforms for small models, worked out from their size

ASSETS = MOD / "src/main/resources/assets/nookcask"


def t(name):
    return "nookcask:block/" + name


def wine(name, glass, closed, wax):
    """A wine bottle: a square body 4 across and 7 high, a short shoulder, a long thin neck, its cork under wax."""
    k = Kit().sq(8, 0, 8, 4, 7, glass).sq(8, 7, 8, 3, 1, glass).sq(8, 8, 8, 1.5, 2.25, glass)
    return finished(k, name, 1.5, 2, closed and k.sq(8, 9.75, 8, 2, 1.25, wax))


def beer(name, glass, closed, wax):
    """A beer bottle: shorter, its neck wider and shorter, a crown cap on it."""
    k = Kit().sq(8, 0, 8, 4, 5, glass).sq(8, 5, 8, 3, 1.5, glass).sq(8, 6.5, 8, 2, 2, glass)
    return finished(k, name, 1, 2, closed and k.sq(8, 8.5, 8, 2.5, 0.75, wax, up="cap_top"))


def spirits(name, glass, closed, wax):
    """A spirits bottle: a flat-sided flask 6 across and 4 deep, a short neck, a wide stopper."""
    k = Kit().box(5, 0, 6, 11, 6, 10, glass).box(6, 6, 6.5, 10, 7, 9.5, glass).sq(8, 7, 8, 2, 1.5, glass)
    return finished(k, name, 1.25, 2, closed and k.sq(8, 8.5, 8, 3, 1.5, wax), 4.5)


def finished(k, name, foot, deep, closed, wide=3.5):
    """Its label, {@code wide} across and three and a half pixels high, on its front and its back (a bottle is turned either way)."""
    if closed:
        a, b = 8 - wide / 2, 8 + wide / 2
        k.box(a, foot, 8 - deep - 0.1, b, foot + 3.5, 8 - deep, name, east="ivory", west="ivory", up="ivory", down="ivory")
        k.box(a, foot, 8 + deep, b, foot + 3.5, 8 + deep + 0.1, name, east="ivory", west="ivory", up="ivory", down="ivory")
    see_through = any(s[2] == "glass_spirits" for s in k.solids)
    return k.model(render="minecraft:translucent" if see_through else None, particle=k.solids[0][2], sheet="bottles")


# item -> (shape, its label, glass, shut, what shuts it)
BOTTLES = {
    "empty_wine_bottle": (wine, None, "glass_green", False, None),
    "empty_beer_bottle": (beer, None, "glass_brown", False, None),
    "empty_spirits_bottle": (spirits, None, "glass_spirits", False, None),
    "bottled_red_wine": (wine, "label_red_wine", "glass_green", True, "wax"),
    "bottled_white_wine": (wine, "label_white_wine", "glass_pale", True, "wax_gold"),
    "bottled_beer": (beer, "label_beer", "glass_brown", True, "gold"),
    "bottled_whisky": (spirits, "label_whisky", "glass_whisky", True, "wax_black"),
    "bottled_vodka": (spirits, "label_vodka", "glass_vodka", True, "blue"),
}


def bounds(elements):
    lo = [min(e["from"][i] for e in elements) for i in range(3)]
    hi = [max(e["to"][i] for e in elements) for i in range(3)]
    return lo, hi


def bottler():
    """
    The Bottler, facing north, in Nook Technology's hand (the user, 2026-12-21: 「もう少し、Tecの機械に寄せたほうがいいと思う」):
    a frame of its black iron on four posts, bright steel at every corner, so it stands over a Nook Technology belt as well
    as on the floor; across its top the reservoir's casing, louvred at the sides, a brass-framed sight glass in front; the
    brass valve under its middle, over the bottle (on a small steel rest between the posts, carried by a rail of the frame,
    {@code bottler_rest}: the user, 2026-12-25; or on the belt under it - then a filling tube reaches down,
    {@code bottler_tube}), the filler that comes down out of it onto the bottle's mouth a part of its own; the gearbox on
    the east side, its handle on the block's middle line where a drive meets it; the magazine of corks in a brass trough on
    the west.
    """
    k = Kit().legs(1, 1, 0, 12, "casing").legs(1, 1, 0, 2, "corner")
    k.box(3, 0, 1, 13, 1, 3, "casing").box(3, 0, 13, 13, 1, 15, "casing").box(3, 1, 13.5, 13, 12, 14.5, "casing_panel")
    k.box(1, 11, 1, 15, 16, 15, "casing", east="casing_panel", west="casing_panel", south="casing_panel")
    for x in (0.75, 13.25):
        for z in (0.75, 13.25):
            k.box(x, 14, z, x + 2, 16, z + 2, "corner").box(x, 11, z, x + 2, 13, z + 2, "corner")
    k.octa(8, 15, 8, 8, 1, "steel", 1, up="plate").sq(8, 15.5, 8, 4, 0.5, "brass", up="lid")
    k.window(4, 11, 12, 16, 1, "brass").sq(8, 10, 8, 4, 1, "brass")
    k.box(13, 5, 5, 14, 11, 11, "casing").box(14, 5, 5, 15, 11, 11, "casing", east="casing_panel").box(14.5, 6, 6, 15, 10, 10, "brass")
    # the closures' magazine, an open trough, and its feed: the corks or caps in it are a part of their own
    k.box(1, 5, 5, 4, 6, 11, "brass").box(1, 6, 5, 1.5, 9, 11, "brass").box(3.5, 6, 5, 4, 9, 11, "brass")
    k.box(1.5, 6, 5, 3.5, 9, 5.5, "brass").box(1.5, 6, 10.5, 3.5, 9, 11, "brass").box(4, 7, 7, 6, 8, 9, "steel").box(5, 8, 7.5, 6, 10.5, 8.5, "steel")
    tube = Kit().box(7, 6, 7, 9, 11, 9, "steel").box(6.5, 5, 6.5, 9.5, 6, 9.5, "brass")
    # what the bottle stands on: a rail from the frame's front foot to its back one, and a plate on it a little larger than the
    # largest bottle's foot (spirits, 6 by 4), its top a pixel up (BottlerBlock.FLOOR)
    rest = Kit().box(6, 0, 3, 10, 0.5, 13, "casing").box(4.5, 0.5, 5, 11.5, 1, 11, "steel")
    # what comes down onto the bottle's mouth as it is filled, up in the valve - or in the tube - till then
    filler = Kit().sq(8, 10.125, 8, 2.75, 0.875, "gold", down="black").sq(8, 11, 8, 1.5, 3, "steel")
    for side in ("east", "west"):
        k.bolts(side, 12, (4, 11), light=3)
    k.bolts("east", 11, (6, 9), 15, light=3).bolts("east", 6, (6, 9), 15, light=3)
    return (k.model(sheet="bottler"), side_crank(15, "bottler"), model({"iron": IRON}, drive_axle(1)), tube.model(sheet="bottler"),
            rest.model(sheet="bottler"), filler.model(sheet="bottler"))


def main():
    for name, (shape, label, glass, shut, wax) in BOTTLES.items():
        m = shape(label, glass, shut, wax)
        lo, hi = bounds(m["elements"])
        m["display"] = displays(lo, hi)
        held_in_the_fist(m["display"], (3 if shape is spirits else 2, 3.5 if shape is wine else 2.75), False)
        write(ASSETS / f"models/item/{name}_standing.json", m)
        write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"nookcask:item/{name}"}})
        # the flat icon in the inventory, the bottle itself everywhere else
        write(ASSETS / f"items/{name}.json", {"model": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"nookcask:item/{name}"}}],
            "fallback": {"type": "minecraft:model", "model": f"nookcask:item/{name}_standing"}}})
    for name in ("cork", "crown_cap"):
        write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"nookcask:item/{name}"}})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:item/{name}"}})

    base, crank, axle, tube, rest, filler = bottler()
    models = ASSETS / "models/block"
    write(models / "bottler.json", base)
    write(models / "bottler_crank.json", crank)
    write(models / "bottler_axle.json", axle)
    write(models / "bottler_tube.json", tube)
    write(models / "bottler_rest.json", rest)
    write(models / "bottler_filler.json", filler)
    for name in ("cork", "crown_cap"):
        write(models / f"bottler_{name}.json", heap(1.5, 6, 5.5, 3.5, 8.5, 10.5, t(name)))
    blockstate("bottler",
               parts=[({"on_belt": "true"}, "nookcask:block/bottler_tube"), ({"on_belt": "false"}, "nookcask:block/bottler_rest")])
    write(ASSETS / "models/item/bottler.json", joined(base, rest, crank))
    write(ASSETS / "items/bottler.json", {"model": {"type": "minecraft:model", "model": "nookcask:item/bottler"}})

    # the set-down bottles: all of them drawn by their renderer; the model gives the bits they break into
    write(models / "standing_bottles.json", {"textures": {"particle": "nookcask:block/kit/glass_green"}})
    write(ASSETS / "blockstates/standing_bottles.json", {"variants": {"": {"model": "nookcask:block/standing_bottles"}}})
    paint.flush()
    print(f"wrote {len(BOTTLES)} bottles and the Bottler")


if __name__ == "__main__":
    main()
