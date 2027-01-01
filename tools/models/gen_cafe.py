"""The café's machines (dev.nookcask.registry.DrinkCafe): block models facing north, in whole and half pixels, put
together of kit.py's solids; blockstates
turning them to face the player who set them down (the Samovar and the Cocoa Pot lit too); item models (the roaster with its drum and
crank on, the tea roller too, the cocoa pot with its whisk). The moving parts are models of their own, turned by client/CafeClient: the
roaster's crank (and its axle when a Nookworks Motor drives it) and drum, the cocoa pot's whisk.

Textures: the kit's materials (tools/textures/gen_kit_textures.py), the roaster's drum and beans and the lamp
(gen_cafe_textures.py), Nookworks' Wooden Tray. Run from the mod root:  python tools/models/gen_cafe.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import paint  # noqa: E402
from gen_machines import ASSETS, blockstate, box, drive_axle, item, joined, model, t, write  # noqa: E402
from kit import Kit, heap, side_crank  # noqa: E402



def lit(elements, level=15):
    for e in elements:
        e["light_emission"] = level
    return elements


# ---- where a cup stands ----

# The cup a machine fills is set into the machine itself, on the plate at its front under its tap (the user, 2026-12-20:
# 「1っ個前のブロックに置くんじゃなくて、サモワールにカップをセットするっていう挙動が必要じゃない？」): its middle at x 8, CUP_Z, its
# foot on CUP_Y, the spout's mouth at SPOUT_Y - the seven pixels of the tallest vessel over the plate. The same numbers
# are dev.nookcask.machine.CupStand's.
CUP_Z, CUP_Y, SPOUT_Y = 3, 1, 8


def tap(k, body_z):
    """A tap out of a body whose front is at {@code body_z}: its pipe, and the spout down over the cup. The key on it is a part of
    its own ({@code tap_key}), turned while it runs."""
    k.box(7, 9, CUP_Z + 1, 9, 11, body_z, "bronze").box(7, SPOUT_Y, CUP_Z - 1, 9, 11, CUP_Z + 1, "brass", down="black")
    return k


def tap_key():
    """The key of the Samovar's and the Cocoa Pot's tap, across it: turned a quarter by the renderer while it pours."""
    k = Kit().box(7.5, 11, CUP_Z - 0.5, 8.5, 12, CUP_Z + 0.5, "gold").box(6, 12, CUP_Z - 0.5, 10, 13, CUP_Z + 0.5, "dark")
    return k.model(sheet="tap_key")


def hearth(k, fire, plate):
    """The foot of an urn that has a fire under it: the plate a cup stands on in front, the fire box and its door behind -
    burning while it works, embers when not."""
    k.box(3, 0, 0, 13, 1, 7, "iron" if plate == "drain" else "bronze", up=plate).box(3, 0, 7, 13, 1, 16, "iron").sq(8, 1, 11, 7, 3, "iron")
    for side in ("east", "west", "south"):  # the air it draws, through slots
        k.draw(side, 4 if side == "south" else 9 if side == "west" else 3, 3, ["x.x.x"], {"x": "black 1"})
    return k.box(5, 1, 7, 11, 4, 7.5, "bronze").box(5.5, 1.25, 6.9, 10.5, 3.75, 7, "coal", north="fire" if fire else "embers", glow=13 if fire else 0)


# ---- the Coffee Roaster ----

def roaster():
    """
    The Coffee Roaster: a copper drum lying across it (x) between two cast-iron cheeks on legs, behind a copper front it
    shows through; a red enamel hood with the steel bean hopper open on top and the chimney behind it; the cooling tray in
    front. The green beans in the hopper and the roasted ones in the tray are parts of their own, there while there are
    beans. The drum turns on the block's middle line, so a drive meets its axle from the east or the west, end to end;
    the handle is on the east.
    """
    sheet = "coffee_roaster"
    k = Kit()
    for x in (1, 13):
        for z in (3, 11):
            k.box(x, 0, z, x + 2, 3, z + 2, "iron")
        k.box(x, 3, 3, x + 2, 12, 13, "iron")
    k.box(3, 3, 3, 13, 12, 4, "copper").cut(4, 4, 3, 12, 11, 4)  # the front, the drum behind its opening
    k.box(3, 3, 12, 13, 12, 13, "iron", south="vent")
    k.box(2, 12, 3, 14, 13, 13, "red").hoop(7, 13, 8, 6, 3, "steel").box(11, 13, 9, 13, 15, 11, "iron").box(10.5, 15, 8.5, 13.5, 16, 11.5, "iron", up="black")
    k.box(0.5, 6, 6, 1, 10, 10, "brass").box(0.5, 7, 7, 1, 9, 9, "iron")  # the bearing its shaft runs in
    for side in ("east", "west"):
        k.bolts(side, 11, (4, 11), light=3).bolts(side, 5, (4, 11), light=3)
    k.bolts("north", 12, (3, 12), 3)
    # the cooling tray in front, under the drum: a sieve in a bronze rim
    k.box(2, 1, 0, 14, 2, 4, "steel", up="sieve").box(2, 2, 0, 14, 3, 1, "bronze").box(2, 2, 1, 3, 3, 3, "bronze").box(13, 2, 1, 14, 3, 3, "bronze")
    for x in (2, 13):
        k.box(x, 0, 1, x + 1, 1, 2, "iron")
    # the drum: an octagon across, its bands at the ends, its door - turned by the renderer about x
    d = Kit()
    for x0, x1, face in ((3, 4, "bronze"), (4, 12, "drum"), (12, 13, "bronze")):
        d.box(x0, 4.5, 5.5, x1, 11.5, 10.5, face).box(x0, 5.5, 4.5, x1, 10.5, 11.5, face)
    d.box(6, 6.5, 4.1, 10, 9.5, 5, "brass").box(7.5, 7.5, 4, 8.5, 8.5, 5, "dark")
    for side in ("north", "south", "up", "down"):  # rows of small holes, so one sees it go round
        d.draw(side, 5, 7 if side in ("up", "down") else 9, ["x.x.x.", "......", ".x.x.x"] if side != "north" else ["......"], {"x": "bronze 1"})
    return k.model(sheet=sheet), d.model(sheet=sheet), side_crank(15, sheet), model({"iron": t("cast_iron")}, drive_axle(1))


# ---- tea ----

def tea_roller():
    """
    The Tea Roller: a round table of oak on four beams, a rim round its plate of worn boards and their ribs; two posts and
    a beam over it carrying the spindle. The drum on the leaves is a part of its own, carried round under the beam by the
    handle (client/CafeClient), and so are the leaves. The handle is on the east; a drive meets its shaft from the east or the
    west.
    """
    sheet = "tea_roller"
    k = Kit().legs(3, 3, 0, 6, "beam").box(5, 2, 3.5, 11, 3, 4.5, "beam_h").box(5, 2, 11.5, 11, 3, 12.5, "beam_h")
    k.octa(8, 6, 8, 14, 3, "beam_h", 2, up="oak").octa(8, 8, 8, 12, 1, "oak", 2).cut(3, 8.25, 3, 13, 9, 13)
    k.box(3, 8, 3, 13, 8.25, 13, "oak")
    for z in (4, 6, 9, 11):
        k.box(4, 8.25, z, 12, 8.5, z + 1, "end")
    k.box(2, 8.25, 7, 3, 15, 9, "beam").box(13, 8.25, 7, 14, 15, 9, "beam").box(1.5, 15, 6.5, 14.5, 16, 9.5, "oak").sq(8, 13, 8, 2, 2, "iron")
    for x in (1.5, 13.5):  # the beam pinned to its posts
        k.box(x, 14, 7.5, x + 1, 14.75, 8.5, "iron")
    d = Kit().octa(8, 8.75, 8, 6, 3.25, "staves", 1, up="oak", down="oak").octa(8, 10, 8, 6.5, 0.75, "hoop", 1).box(5.5, 12, 7, 10.5, 13, 9, "iron")
    return k.model(sheet=sheet), d.model(sheet=sheet), side_crank(14, sheet), model({"iron": t("cast_iron")}, drive_axle(1))


# ---- the Espresso Machine ----

def espresso():
    """
    The Espresso Machine, an old lever machine in Nook Technology's hand: red enamel in a frame of its black iron with
    bright steel corners, the brass-banded copper boiler lying on top; out over the drip tray the group head with its lever
    (a part of its own, pulled down while a cup is drawn) and the portafilter, where the cup is set; beside it the round gauge, its needle a part of its own, over the button and
    its lamp, which lights when a cup can be served; the steam wand on the other side. (The user, 2026-12-21:
    「レトロな雰囲気を出しつつ、もう少しtecの機械に寄せて」.)
    """
    sheet = "coffee_machine"
    k = Kit().box(1, 0, 0, 15, 1, 7, "casing", up="drain").box(0, 0, 7, 16, 2, 16, "casing")
    k.box(1, 2, 8, 15, 11, 15, "red", north="silver", south="casing_panel")
    for x in (0, 14):
        for z in (7, 14):
            k.box(x, 0, z, x + 2, 13, z + 2, "casing").box(x, 0, z, x + 2, 2, z + 2, "corner").box(x, 11, z, x + 2, 13, z + 2, "corner")
    k.box(2, 11, 7, 14, 13, 9, "casing").box(2, 11, 14, 14, 13, 16, "casing").box(0, 11, 9, 2, 13, 14, "casing").box(14, 11, 9, 16, 13, 14, "casing")
    k.box(2, 11, 9, 14, 12, 14, "iron").box(2, 10.25, 7.5, 14, 11, 8, "brass")
    for side in ("east", "west"):  # its trim, two cream lines round the red
        k.draw(side, 2, 9, ["wwwww"], {"w": "cream 5"}, 1 if side == "west" else 15).draw(side, 2, 4, ["wwwww"], {"w": "cream 5"}, 1 if side == "west" else 15)
    k.box(3, 12, 9, 13, 16, 14, "copper", up="lid").cut(3, 15, 9, 13, 16, 10).cut(3, 15, 13, 13, 16, 14)
    for x in (4, 11):
        k.box(x, 12, 8.75, x + 1, 15.25, 14.25, "brass").box(x, 15, 9.75, x + 1, 16, 13.25, "brass")
    # the group head out of the cabinet, the portafilter under it with its two spouts, its handle to the front
    k.box(6, 10, 1, 10, 12, 7, "silver", up="plate").box(6, 9, 1, 10, 10, 5, "brass").box(7, SPOUT_Y, 2, 9, 9, 4, "steel", down="black")
    k.box(7, 9, -3, 9, 10, 1, "dark")
    k.gauge(10, 8, 6.25, 0.75, marks=("wwr", "wkr", "www"))
    k.box(11, 5, 6.5, 14, 8, 8, "casing").box(11.5, 5.5, 6, 12.5, 6.5, 6.5, "jade").box(12.75, 6.5, 6.25, 13.5, 7.25, 6.5, t("machine_lamp"))
    k.box(3, 4, 5, 4, 10, 6, "silver").box(3, 9, 6, 4, 10, 8, "silver").box(2.5, 10, 4.5, 4.5, 11, 6.5, "dark")
    needle = Kit().box(12.375, 10.375, 5.8, 12.625, 12, 5.95, "wax")  # straight up from the hub
    lever = Kit().box(7.5, 12, 3, 8.5, 15, 4, "silver").box(7, 14.5, 2.5, 9, 16, 4.5, "dark")
    lamp = model({"lamp": t("machine_lamp_lit")}, lit([box([12.7, 6.45, 6.15], [13.55, 7.3, 6.5], "lamp")]))
    return k.model(sheet=sheet), needle.model(), lamp, lever.model(sheet=sheet)


# ---- the Samovar ----

def samovar(fire):
    """
    The Samovar: a brass urn drawn in at its waist, on the fire box (its fire seen while it boils), dark grips either side,
    on its crown a small porcelain teapot, its spout to one side and its handle to the other; its tap reaches out over the plate at the front, where the cup is set.
    """
    k = hearth(Kit(), fire, "drain_bronze")
    for y, h, w, m, cap in ((4, 1, 8, "bronze", "bronze"), (5, 1, 6, "brass", "gold"), (6, 2, 9, "brass", "gold"), (8, 4, 10, "brass", "gold"),
                            (12, 1, 11, "bronze", "bronze"), (13, 0.5, 7, "gold", "gold")):
        k.octa(8, y, 10.5, w, h, m, up=cap)
    k.octa(8, 13.5, 10.5, 6, 1.5, "cream").octa(8, 14, 10.5, 6, 0.5, "blue").sq(8, 15, 10.5, 4, 0.5, "cream").sq(8, 15.5, 10.5, 1.5, 0.5, "gold")
    k.box(4, 13.75, 10, 5, 14.75, 11, "cream").box(3.25, 14.25, 10, 4, 15.25, 11, "cream", up="dark")
    k.box(11, 14.5, 10, 12.25, 15, 11, "cream").box(12.25, 13.5, 10, 12.75, 15, 11, "cream").box(11, 13.5, 10, 12.25, 14, 11, "cream")
    return tap(k, 6).model(sheet="samovar")


def samovar_grips():
    """Its grips, east and west: parts of their own, off where a pipe comes in (ports.py)."""
    out = {}
    for side, x, g in (("west", 1, 1), ("east", 14, 13)):
        k = Kit().box(x, 8, 10, x + 1, 12, 11, "dark")
        for y in (8, 11):
            k.box(g, y, 10, g + 2, y + 1, 11, "bronze")
        out[side] = k.model(sheet="samovar")
    return out


# ---- the Cocoa Pot ----

def cocoa_pot(fire):
    """
    The Cocoa Pot: a copper chocolate pot over its fire box, the lid with the whisk's handle up through it (twirled by the
    renderer), a wooden handle out to the east; a tap at its front over the plate where the cup is set.
    """
    sheet = "cocoa_pot"
    k = hearth(Kit(), fire, "drain").octa(8, 4, 11, 10, 1, "iron").octa(8, 5, 11, 9, 7, "copper").octa(8, 5, 11, 9, 1, "bronze")
    k.octa(8, 12, 11, 10, 1, "brass").octa(8, 13, 11, 8, 1, "lid").sq(8, 13, 11, 3, 1.25, "brass")
    whisk = Kit().box(7.5, 14, 10.5, 8.5, 17, 11.5, "dark").box(6, 17, 10, 10, 18, 12, "dark")
    handle = Kit().box(12, 10, 10, 13, 12, 12, "brass").box(13, 10, 10, 16, 12, 12, "dark")  # off where a pipe comes in
    return tap(k, 7).model(sheet=sheet), whisk.model(sheet=sheet), handle.model(sheet=sheet)


# ---- writing ----

def main():
    models = ASSETS / "models/block"
    body, drum, crank, axle = roaster()
    write(models / "coffee_roaster.json", body)
    write(models / "coffee_roaster_drum.json", drum)
    write(models / "coffee_roaster_green.json", heap(5, 13, 6, 9, 15, 10, t("roaster_beans"), ((5.5, 6.5, 8.5, 9, 0.5),)))
    write(models / "coffee_roaster_roasted.json", heap(3, 2, 1, 13, 2.5, 3, t("roasted_beans"), ((4, 1.25, 8, 2.75, 0.375), (9, 1.5, 12, 3, 0.25))))
    write(models / "coffee_roaster_crank.json", crank)
    write(models / "coffee_roaster_axle.json", axle)
    blockstate("coffee_roaster")
    item("coffee_roaster", joined(body, drum, crank))

    table, round_drum, roller_crank, roller_axle = tea_roller()
    write(models / "tea_roller.json", table)
    write(models / "tea_roller_drum.json", round_drum)
    write(models / "tea_roller_crank.json", roller_crank)
    write(models / "tea_roller_axle.json", roller_axle)
    for name, texture in (("withered", "tea_withered"), ("rolled", "tea_leaves_1")):
        write(models / f"tea_roller_{name}.json", heap(3, 8.25, 3, 13, 9, 13, t(texture)))
    blockstate("tea_roller")
    item("tea_roller", joined(table, round_drum, roller_crank))
    # Nookworks' own Wooden Tray, the leaves spread on it (the user, 2026-12-21: 「トレーはNWの物を使う感じでいいと思う」)
    write(models / "tea_tray.json", {"parent": "nookworks:block/wooden_tray"})
    for shade in range(1, 6):
        write(models / f"tea_tray_leaves_{shade}.json", heap(2, 1, 2, 14, 1.5, 14, t(f"tea_leaves_{shade}"),
                                                                   ((3, 3, 8, 6, 0.375), (9, 4, 13, 8, 0.25), (3, 8, 7, 13, 0.25), (8, 9, 12, 12, 0.5))))
    blockstate("tea_tray")
    item("tea_tray")

    machine, needle, lamp, lever = espresso()
    write(models / "coffee_machine.json", machine)
    write(models / "coffee_machine_needle.json", needle)
    write(models / "coffee_machine_lamp.json", lamp)
    write(models / "coffee_machine_lever.json", lever)
    blockstate("coffee_machine")
    item("coffee_machine", joined(machine, needle, lever))

    key = tap_key()
    write(models / "tap_key.json", key)
    write(models / "samovar.json", samovar(False))
    write(models / "samovar_lit.json", samovar(True))
    grips = samovar_grips()
    for side, m in grips.items():
        write(models / f"samovar_grip_{side}.json", m)
    blockstate("samovar", lit=True, parts=[({"clear": side}, f"nookcask:block/samovar_grip_{side}") for side in grips])
    item("samovar", joined(samovar(False), key, *grips.values()))

    write(models / "cocoa_pot_lit.json", cocoa_pot(True)[0])
    pot, whisk, handle = cocoa_pot(False)
    write(models / "cocoa_pot_handle.json", handle)
    write(models / "cocoa_pot.json", pot)
    write(models / "cocoa_pot_whisk.json", whisk)
    blockstate("cocoa_pot", lit=True, parts=[({"clear": "east"}, "nookcask:block/cocoa_pot_handle")])
    # in a slot a block's view left it thin and small beside the Teapot (the CLI team's review, V9): drawn larger, as it
    pot_item = joined(pot, key, whisk, handle)
    pot_item["display"] = {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]}}
    item("cocoa_pot", pot_item)

    # what is made on the way: flat items
    for name in ("green_coffee_beans", "roasted_coffee_beans", "ground_coffee", "withered_tea_leaves", "rolled_tea_leaves",
                 "oxidized_tea_leaves", "black_tea_leaves", "roasted_cocoa_beans", "cocoa_powder"):
        write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"nookcask:item/{name}"}})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:item/{name}"}})
    paint.flush()
    print("wrote the cafe's models")


if __name__ == "__main__":
    main()
