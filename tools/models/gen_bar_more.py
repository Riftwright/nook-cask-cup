"""The Keg and the Beer Tap (dev.nookcask.registry.DrinkBar): models, blockstates, item definitions, loot tables,
recipes and their axe tag (and the Teapot's, but for the axe), as tools/models/gen_bar.py makes the bar's wooden pieces (its helpers: box, model, write).
Vanilla's and Nookworks' textures composed by name; boxes in whole or half pixels.

- Keg (facing north = its head to whoever set it down): a cask lying along z from z 1 to 15 like the Oak Cask, straighter
  and of darker wood, on two chocks; a brass spigot low on the north head, a bung on top (kit.py's solids).
- Beer Tap (facing north = its glass to the north): a beer engine - a dark oak plinth with a brass plate, a turned handle
  with a pump clip (tint 0: the colour of what is on tap) between brass rims, a part of its own, pulled back
  while it pours; a brass swan neck rising from the plinth's front and reaching north over the
  drip tray, its spout where every machine's that pours is (dev.nookcask.machine.CupStand: x 8, z 3, the mouth at y 8
  over a tray a pixel high), so the glass stands in the tap's own block and two taps face to face keep apart (the user,
  2026-12-20). The glass and the stream into it are drawn by client/CupView.

- Teapot (facing north = its spout to the north): a round pot of cream porcelain, as the Tea Cup's (kit.py's solids).

Run from the mod root:  python tools/models/gen_bar_more.py
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import paint  # noqa: E402
from gen_bar import ASSETS, DATA, FACINGS, loot, merge_tag  # noqa: E402
from kit import Kit  # noqa: E402

BLANK_CLIP = 0xFFE6DCC6  # BarTints.BLANK_CLIP: a cream card, nothing on tap


def write(path, data):
    """Written once all is painted (paint.flush)."""
    paint.later(path, data, indent=2)


# ---------------------------------------------------------------------------------------------------------- the keg
def keg():
    """
    The Keg: a cask lying along z like the Oak Cask (kit.py's cask), straighter, of darker
    wood, in black hoops; two dark chocks under it, a brass spigot low on the north head, the bung on top.
    """
    k = Kit()
    for z in (2, 12):
        k.box(3, 0, z, 13, 1, z + 2, "dark").box(1.5, 0, z, 4, 3, z + 2, "dark").box(12, 0, z, 14.5, 3, z + 2, "dark")
    k.cask("keg", "keg_head_boards", ((1, 15, 6.5), (3, 13, 7)), ((2, 6.75), (5, 7.25)), rim="dark")
    k.box(7, 4, 0, 9, 6, 3, "bronze").box(7.25, 3, -0.75, 8.75, 6, 0.75, "brass", down="black").box(6.5, 6, -0.5, 9.5, 7, 0.5, "dark")
    k.sq(8, 14.75, 8, 2, 0.75, "dark")
    return k.model(particle="keg_staves", sheet="keg")


# ------------------------------------------------------------------------------------------------------ the tap
def tap_body():
    """The tray, the plinth in two steps with its brass plate, the swan neck out over the tray."""
    k = Kit().box(4, 0, 0, 12, 1, 8, "iron", up="drain").box(5, 0, 8, 11, 2, 15, "dark_oak").box(5.5, 2, 8.5, 10.5, 3, 14.5, "dark_oak")
    k.box(6, 3, 9, 10, 3.5, 13, "brass").box(7, 2, 7.5, 9, 11, 9, "brass").box(7, 9, 4, 9, 11, 8, "brass")
    k.box(7, 8, 2, 9, 11, 4, "brass", down="black").box(7.5, 11, 2.5, 8.5, 11.5, 3.5, "gold").box(6.75, 5, 7.25, 9.25, 6, 9.25, "bronze")
    return k


def tap_handle():
    """The turned handle with its clip, white here and tinted with what is on tap: a part of its own, pulled back while it
    pours (bar/client/BeerTapRenderer, about y 3.5, z 11)."""
    k = Kit().box(7, 3.5, 10, 9, 4.5, 12, "brass").box(7.5, 4.5, 10.5, 8.5, 9, 11.5, "dark_oak")
    k.box(6.5, 9, 9.5, 9.5, 9.5, 12.5, "brass").box(6.5, 9.5, 9.5, 9.5, 13.5, 12.5, "clip").box(6.5, 13.5, 9.5, 9.5, 14, 12.5, "brass")
    k.box(7, 14, 10, 9, 15, 12, "dark_oak").box(7.5, 15, 10.5, 8.5, 15.5, 11.5, "dark_oak")
    return k


# ------------------------------------------------------------------------------------------------------ the teapot
def teapot():
    """A round teapot of cream porcelain, the spout rising north, the handle to the south: a brass line under its lid, a
    gold knob, and on either side the rose the Tea Cups have."""
    k = Kit().octa(8, 0, 8, 6, 1, "ivory").octa(8, 1, 8, 8, 4.5, "cream", 1.5).octa(8, 5.5, 8, 8, 0.5, "brass", 1.5)
    k.octa(8, 6, 8, 6.5, 0.75, "cream").sq(8, 6.75, 8, 1.5, 1, "gold")
    k.box(7, 2, 2.5, 9, 4.5, 4, "cream").box(7, 3.5, 1.5, 9, 5.5, 3, "cream").box(7, 5.5, 0.75, 9, 6, 2.5, "gold", up="dark")
    k.box(7.25, 1.5, 12, 8.75, 2.5, 14.5, "cream").box(7.25, 4.25, 12, 8.75, 5.25, 14.5, "cream").box(7.25, 2.5, 13.5, 8.75, 4.25, 14.5, "cream")
    k.decal(3.9, 1.5, 6, 4, 4.5, 10, "west", "rosebud").decal(12, 1.5, 6, 12.1, 4.5, 10, "east", "rosebud")
    return k.model(ambient=False, particle="cream", sheet="teapot")


# small on a table: its item drawn larger, raised to the slot's middle and turned to show it in profile, spout and handle
TEAPOT_DISPLAY = {
    "gui": {"rotation": [25, 300, 0], "translation": [0, 2.5, 0], "scale": [1.05, 1.05, 1.05]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.4, 0.4, 0.4]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 3, 1], "scale": [0.5, 0.5, 0.5]},
    "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, 3, 0], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 315, 0], "translation": [0, 3, 0], "scale": [0.6, 0.6, 0.6]},
}


# the tap's item: a block's slot view, a little larger
TAP_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, -0.5, 0], "scale": [0.72, 0.72, 0.72]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}


def main():
    write(ASSETS / "models/block/keg.json", keg())
    # its pipes' ports are ports.py's (gen_machines by its path: Nookworks' tools/textures holds a gen_machines of its own, ahead on the path)
    import importlib.util
    spec = importlib.util.spec_from_file_location("nookcask_gen_machines", Path(__file__).resolve().parent / "gen_machines.py")
    machines = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(machines)
    machine_blockstate = machines.blockstate
    machine_blockstate("keg")
    write(ASSETS / "items/keg.json", {"model": {"type": "minecraft:model", "model": "nookcask:block/keg"}})

    body, handle = tap_body().model(particle="dark", sheet="beer_tap"), tap_handle().model(particle="dark", sheet="beer_tap")
    write(ASSETS / "models/block/beer_tap.json", body)
    write(ASSETS / "models/block/beer_tap_handle.json", handle)
    write(ASSETS / "blockstates/beer_tap.json", {"variants": {
        f"facing={facing}": {"model": "nookcask:block/beer_tap", **({"y": y} if y else {})} for facing, y in FACINGS.items()}})
    write(ASSETS / "models/item/beer_tap.json", dict(machines.joined(body, handle), display=TAP_DISPLAY))
    # the item is drawn with the block's tints: the clip blank (cream) as a tap with nothing on tap
    write(ASSETS / "items/beer_tap.json",
          {"model": {"type": "minecraft:model", "model": "nookcask:item/beer_tap",
                     "tints": [{"type": "minecraft:constant", "value": BLANK_CLIP - (1 << 32)}]}})

    # the teapot: block, its turns, its item
    # no smooth lighting's shade: in the corners of its small steps it drew white triangles (V4), as on the machines
    write(ASSETS / "models/block/teapot.json", teapot())
    write(ASSETS / "blockstates/teapot.json",
          {"variants": {f"facing={f}": ({"model": "nookcask:block/teapot", "y": y} if y else {"model": "nookcask:block/teapot"})
                        for f, y in FACINGS.items()}})
    write(ASSETS / "models/item/teapot.json", {"parent": "nookcask:block/teapot", "display": TEAPOT_DISPLAY})
    write(ASSETS / "items/teapot.json", {"model": {"type": "minecraft:model", "model": "nookcask:item/teapot"}})
    teapot_loot = loot("teapot")
    teapot_loot["pools"][0]["entries"][0]["modifier"] = {
        "type": "minecraft:copy_components", "source": "block_entity", "include": ["nookworks:fluid_contents", "minecraft:custom_name"]}
    write(DATA / "nookcask/loot_table/blocks/teapot.json", teapot_loot)
    write(DATA / "nookcask/recipe/teapot.json",
          {"type": "minecraft:crafting_shaped", "category": "misc", "key": {"T": "minecraft:white_terracotta", "N": "#c:nuggets/gold"},
           "pattern": [" N ", "TTT", " T "], "result": {"id": "nookcask:teapot", "count": 1}})

    # loot: the keg keeps what is in it (and so stacks to one while it does); the tap drops itself
    keg_loot = loot("keg")
    keg_loot["pools"][0]["entries"][0]["modifier"] = {
        "type": "minecraft:copy_components", "source": "block_entity",
        "include": ["nookworks:fluid_contents", "minecraft:max_stack_size", "minecraft:custom_name"]}
    write(DATA / "nookcask/loot_table/blocks/keg.json", keg_loot)
    write(DATA / "nookcask/loot_table/blocks/beer_tap.json", loot("beer_tap"))

    # recipes: a cask of spruce staves in iron hoops; a tap of dark oak and brass
    write(DATA / "nookcask/recipe/keg.json",
          {"type": "minecraft:crafting_shaped", "category": "misc", "key": {"P": "minecraft:spruce_planks", "I": "minecraft:iron_ingot",
                                                                            "S": "minecraft:spruce_slab"},
           "pattern": ["PSP", "I I", "PSP"], "result": {"id": "nookcask:keg", "count": 1}})
    write(DATA / "nookcask/recipe/beer_tap.json",
          {"neoforge:conditions": [{"type": "nookworks:available", "items": ["nookworks:brass_ingot"]}],  # with no brass to be had, no tap
           "type": "minecraft:crafting_shaped", "category": "misc",
           "key": {"B": "#c:ingots/brass", "L": "#c:rods/wooden", "P": "minecraft:dark_oak_slab"},
           "pattern": ["BB ", "B L", "PPP"], "result": {"id": "nookcask:beer_tap", "count": 1}})

    merge_tag(DATA / "minecraft/tags/block/mineable/axe.json", ["nookcask:keg", "nookcask:beer_tap"])
    # china, as Nookworks' Mug and Plate
    merge_tag(DATA / "minecraft/tags/block/mineable/pickaxe.json", [f"nookcask:{name}" for name in (
        "teapot", "tea_cup", "coffee_cup", "saucerless_tea_cup", "saucerless_coffee_cup", "saucer")])
    # the Wrench's Recover mode takes a keg up with its beer in it, as it does Nookworks' Copper Tank
    merge_tag(DATA / "nookworks/tags/block/wrench_pickup.json", ["nookcask:keg"])
    paint.flush()
    print("wrote the keg and the beer tap")


if __name__ == "__main__":
    main()
