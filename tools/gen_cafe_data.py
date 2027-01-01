"""The café's data (dev.nookcask.registry.DrinkCafe): what the Coffee Roaster roasts (nookcask:roasting, by
turns of the handle), the entries the café adds to Nookworks' own tables - its Hand Quern grinds the roasted
beans (nookworks:milling), its drying lines dry the coffee cherries and the fresh tea leaves (nookworks:drying) -, the
machines' crafting recipes, their drops (keeping the liquids in them, and the Espresso Machine its charge, as
Nookworks' machines keep theirs), their tags (the Wrench's #nookworks:wrench_pickup among them), and the sounds. The
cherries and leaves hang on Nookworks' Thin Rope (#nookworks:hangs_from_rope), the only place its drying is done.

NeoForge merges a data map's files across packs, so our milling.json and drying.json add to Nookworks' own and take
nothing of theirs out (no "replace"). The drying keys are the tags the crops make (#nookcask:coffee_cherries,
#nookcask:tea_leaves); a tag nothing is in yet is simply empty. The sounds here are the few that are Nookworks' files under
events of our own, so a subtitle names the Beer Tap and not a Kitchen Tap; the rest are in our own files
(tools/sounds/picked.py). Run from the mod root:  python tools/gen_cafe_data.py
"""
import json

from gen_data import ASSETS, DATA, merge_tag, write

# the Coffee Roaster: turns of the handle a bean takes over the fire
ROASTING = {
    "nookcask:green_coffee_beans": {"result": "nookcask:roasted_coffee_beans", "turns": 6},
    "minecraft:cocoa_beans": {"result": "nookcask:roasted_cocoa_beans", "turns": 4},
}
# Nookworks' Hand Quern: turns a bean takes to grind (its flour's three)
MILLING = {
    "nookcask:roasted_coffee_beans": {"result": "nookcask:ground_coffee", "turns": 3},
    "nookcask:roasted_cocoa_beans": {"result": "nookcask:cocoa_powder", "turns": 3},
    # malt is only cracked, not floured: fewer turns (the brewery's, 2026-12-21)
    "nookcask:malt": {"result": "nookcask:malt_grist", "turns": 2},
}
# Nookworks' drying lines: ticks in the sun (its dried fish's half a day; leaves only go limp there, in two minutes)
DRYING = {
    "#nookcask:coffee_cherries": {"result": "nookcask:green_coffee_beans", "ticks": 12000},
    "#nookcask:tea_leaves": {"result": "nookcask:withered_tea_leaves", "ticks": 2400},
}
# black tea's steps after that (the user, 2026-12-20: what makes the drink what it is, not left out): rolled by turns of the
# Tea Roller's handle, oxidized on a Tea Tray by time alone, fired in any furnace, smoker or campfire to stop it
ROLLING = {"nookcask:withered_tea_leaves": {"result": "nookcask:rolled_tea_leaves", "turns": 6}}
OXIDIZING = {"nookcask:rolled_tea_leaves": {"result": "nookcask:oxidized_tea_leaves", "ticks": 2400}}
FIRING = {"smelting": 200, "smoking": 100, "campfire_cooking": 600}

# the machines: (pattern, key), each made one at a time
MACHINES = {
    # an iron drum on a stand, its hopper on top and its crank to the side
    "coffee_roaster": (["IHI", "RUI", "I I"], {"I": "minecraft:iron_ingot", "H": "minecraft:hopper", "R": "#c:rods/wooden",
                                               "U": "minecraft:bucket"}),
    # a red case round a boiler, its lever and its wiring
    "coffee_machine": (["ILI", "IUI", "IRI"], {"I": "minecraft:iron_ingot", "L": "minecraft:lever", "U": "minecraft:bucket",
                                               "R": "minecraft:redstone"}),
    # a brass urn round a water tank, a firebox under it
    "samovar": ([" B ", "BUB", "BFB"], {"B": "#c:ingots/brass", "U": "minecraft:bucket", "F": "minecraft:furnace"}),
    # a table on four legs, a brass plate in it, the handle's rod over it
    "tea_roller": (["PRP", "BBB", "P P"], {"P": "#minecraft:planks", "R": "#c:rods/wooden", "B": "#c:ingots/brass"}),
    # a shallow tray, woven at the bottom
    "tea_tray": (["SBS", "SSS"], {"S": "#minecraft:wooden_slabs", "B": "minecraft:bamboo"}),
    # a copper pot, its whisk through the lid
    "cocoa_pot": ([" R ", "C C", "CCC"], {"R": "#c:rods/wooden", "C": "#c:ingots/copper"}),
}
CHARGED = ("coffee_machine",)
WOODEN = ("tea_roller", "tea_tray")  # mined with an axe

# event: (Nookworks' files, volume); the subtitle is subtitles.nookcask.<event>. The Beer Tap's lever the user heard beside
# another and kept (2026-12-26).
SOUNDS = {
    "block.beer_tap.pull": ([f"kitchen_tap_turn_{i}" for i in range(1, 4)], 0.6),
    "item.glass.clink": ([f"placed_bottles_clink_{i}" for i in range(1, 5)], 1.0),
    "item.cup.clink": ([f"plate_clink_{i}" for i in range(1, 5)], 1.0),
}


# what of Nookworks' a machine's use stands on: with that switched off in a pack or a world (features.json), the machine
# is not made at all, and Nookworks' parts screen counts it, as it counts Nook Technology's (the Nookworks session's
# review, A-6). Roasted beans are ground on the Hand Quern (the kitchen's) before the espresso machine or pot takes them, tea leaves and
# coffee cherries dry on a Thin Rope, and what is made with brass goes with it (its zinc is the Sifter's, its making the Sealed Retort's).
NEEDS = {"coffee_roaster": ["nookworks:hand_quern", "nookworks:thin_rope"], "coffee_machine": ["nookworks:hand_quern", "nookworks:thin_rope"],
         "cocoa_pot": ["nookworks:hand_quern"], "tea_roller": ["nookworks:thin_rope", "nookworks:brass_ingot"], "tea_tray": ["nookworks:thin_rope"],
         "samovar": ["nookworks:thin_rope", "nookworks:brass_ingot"]}


def recipe(name, pattern, key):
    made = {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern,
            "result": {"id": f"nookcask:{name}", "count": 1}}
    if name in NEEDS:
        made = {"neoforge:conditions": [{"type": "nookworks:available", "items": NEEDS[name]}], **made}
    return made


def loot(name):
    include = ["nookworks:held_fluids", "nookcask:kept", "minecraft:max_stack_size", "minecraft:custom_name"]  # kept: a brew under way
    if name in CHARGED:
        include.insert(1, "nookworks:held_energy")
    entry = {"type": "minecraft:item", "name": f"nookcask:{name}",
             "modifier": {"type": "minecraft:copy_components", "source": "block_entity", "include": include}}
    pool = {"rolls": 1, "bonus_rolls": 0.0, "condition": {"type": "minecraft:survives_explosion"}, "entries": [entry]}
    return {"type": "minecraft:block", "random_sequence": f"nookcask:blocks/{name}", "pools": [pool]}


def sounds():
    """Nookworks' files under our events, beside the entries of the files of our own (tools/sounds/picked.py writes those)."""
    path = ASSETS / "sounds.json"
    table = {event: entry for event, entry in json.loads(path.read_text(encoding="utf-8")).items()
             if entry["sounds"][0]["name"].startswith("nookcask:")}
    for event, (files, volume) in SOUNDS.items():
        table[event] = {"sounds": [{"name": f"nookworks:block/{f}", "volume": volume} for f in files],
                        "subtitle": f"subtitles.nookcask.{event}"}
    write(path, dict(sorted(table.items())))


def main():
    write(DATA / "nookcask/data_maps/item/roasting.json", {"values": ROASTING})
    write(DATA / "nookcask/data_maps/item/rolling.json", {"values": ROLLING})
    write(DATA / "nookcask/data_maps/item/oxidizing.json", {"values": OXIDIZING})
    for kind, ticks in FIRING.items():
        write(DATA / f"nookcask/recipe/black_tea_leaves_from_{kind}.json",
              {"type": f"minecraft:{kind}", "category": "food", "cookingtime": ticks, "experience": 0.1,
               "ingredient": "nookcask:oxidized_tea_leaves", "result": {"id": "nookcask:black_tea_leaves"}})
    write(DATA / "nookworks/data_maps/item/milling.json", {"values": MILLING})
    write(DATA / "nookworks/data_maps/item/drying.json", {"values": DRYING})
    # the drying lines dry only what hangs on a Thin Rope (#nookworks:hangs_from_rope): whatever dries there hangs there
    merge_tag(DATA / "nookworks/tags/item/hangs_from_rope.json", list(DRYING))
    for name, (pattern, key) in MACHINES.items():
        write(DATA / f"nookcask/recipe/{name}.json", recipe(name, pattern, key))
        write(DATA / f"nookcask/loot_table/blocks/{name}.json", loot(name))
    merge_tag(DATA / "minecraft/tags/block/mineable/pickaxe.json", [f"nookcask:{name}" for name in MACHINES if name not in WOODEN])
    merge_tag(DATA / "minecraft/tags/block/mineable/axe.json", [f"nookcask:{name}" for name in WOODEN])
    # the Wrench's Recover mode takes them up whole, liquids and charge in them, as it takes Nookworks' machines
    merge_tag(DATA / "nookworks/tags/block/wrench_pickup.json", [f"nookcask:{name}" for name in MACHINES])
    sounds()
    print("wrote the cafe's data")


if __name__ == "__main__":
    main()
