"""The winery's and brewery's data (dev.nookcask.registry.DrinkMachines): what each machine makes of what (the data maps
of dev.nookcask.machine.DrinkRecipes), the machines' crafting recipes, their drops (keeping the liquids in them, as
Nookworks' machines keep theirs), and their tags (the Wrench's #nookworks:wrench_pickup among them). Nookworks' own
machines do the grinding (its Hand Quern) and the drying (its drying lines), so their tables get the café's entries
elsewhere, not here.

The numbers are first tries at Nook Technology's pace (a batch a few seconds to half a minute, a whisky three days of the
world in its cask): a quarter bucket of must from a bunch of grapes, a bucket of beer from four malt, a third of the
wash back as spirit. Run from the mod root:  python tools/gen_machines_data.py
"""
from gen_data import DATA, merge_tag, write

# item tables: key (an item or #tag) -> entry
CRUSHING = {"#nookcask:red_grapes": {"liquid": "nookcask:red_must", "amount": 250, "turns": 4}}
PRESSING = {
    # white grapes pressed whole, before they ferment; half the time the skins and stems come out as a cake
    "#nookcask:white_grapes": {"liquid": "nookcask:grape_juice", "amount": 250, "turns": 6, "leftover": "nookcask:pomace",
                                "chance": 0.5},
    # a red's skins after fermenting: the press wine in them, and what is left
    "nookcask:fermented_pomace": {"liquid": "nookcask:red_wine", "amount": 250, "turns": 6, "leftover": "nookcask:pomace"},
}
MALTING = {"#c:crops/barley": {"result": "nookcask:malt", "ticks": 100, "water": 100}}
# the grist mashed (ticks), and with hops boiled after (boil); whisky's wort is not boiled (the user, 2026-12-21)
MASHING = {"nookcask:malt_grist": {"result": "nookcask:wort", "hopped": "nookcask:hopped_wort", "amount": 250, "water": 250,
                                    "ticks": 120, "boil": 80}}
# liquid tables
FERMENTING = {
    "nookcask:red_must": {"result": "nookcask:red_wine", "ticks": 600, "byproduct": "nookcask:fermented_pomace", "every": 1000},
    "nookcask:grape_juice": {"result": "nookcask:white_wine", "ticks": 600},
    "nookcask:hopped_wort": {"result": "nookcask:beer", "ticks": 500},
    "nookcask:wort": {"result": "nookcask:wash", "ticks": 400},
}
# three days of the world in the wood, an eighth lost to the air as it matures - the angels' share (2026-12-21): a cup of
# every two buckets, in whole cups (OakCaskBlockEntity)
AGING = {"nookcask:new_make": {"result": "nookcask:whisky", "in": 2000, "out": 1750, "ticks": 72000}}
# run twice, as a pot still is: the wash to low wines, the low wines to new make - a third of the wash in all
DISTILLING = {"nookcask:wash": {"result": "nookcask:low_wines", "in": 750, "out": 375, "ticks": 300},
              "nookcask:low_wines": {"result": "nookcask:new_make", "in": 375, "out": 250, "ticks": 300}}
FILTERING = {"nookcask:new_make": {"result": "nookcask:vodka", "ticks": 200}}

# the machines: (pattern, key, tool), each made one at a time
MACHINES = {
    "crusher_destemmer": (["IHI", "IBI", "I I"], {"I": "minecraft:iron_ingot", "H": "minecraft:hopper", "B": "minecraft:iron_bars"},
                          "pickaxe"),
    "basket_press": (["SIS", "F F", "WWW"], {"S": "#c:rods/wooden", "I": "minecraft:iron_ingot", "F": "#c:fences/wooden",
                                             "W": "#minecraft:wooden_slabs"}, "axe"),
    "fermentation_tank": (["IBI", "IGI", "I I"], {"I": "minecraft:iron_ingot", "B": "minecraft:bucket",
                                                  "G": "#c:glass_panes/colorless"}, "pickaxe"),
    "oak_cask": (["NPN", "P P", "NPN"], {"N": "#c:nuggets/iron", "P": "minecraft:oak_planks"}, "axe"),
    "malt_kiln": (["CTC", "B B", "BBB"], {"C": "#c:ingots/copper", "T": "minecraft:iron_bars", "B": "minecraft:bricks"}, "pickaxe"),
    "brew_kettle": (["CRC", "C C", "CCC"], {"C": "#c:ingots/copper", "R": "minecraft:lightning_rod"}, "pickaxe"),
    "pot_still": (["CRC", "CBC", "CCC"], {"C": "#c:ingots/copper", "R": "minecraft:lightning_rod", "B": "minecraft:copper_block"},
                  "pickaxe"),
    "charcoal_filter": (["IHI", "GCG", "I I"], {"I": "minecraft:iron_ingot", "H": "minecraft:hopper",
                                               "G": "#c:glass_panes/colorless", "C": "minecraft:charcoal"}, "pickaxe"),
}
TALL = ("fermentation_tank", "pot_still")


def ingredient(name):
    return name


# what of Nookworks' a machine's use stands on (as the café's, tools/gen_cafe_data.py NEEDS): the Brew Kettle mashes grist
# ground on the Hand Quern
NEEDS = {"brew_kettle": ["nookworks:hand_quern"]}


def recipe(name, pattern, key):
    made = {"type": "minecraft:crafting_shaped", "category": "misc", "key": {k: ingredient(v) for k, v in key.items()},
            "pattern": pattern, "result": {"id": f"nookcask:{name}", "count": 1}}
    if name in NEEDS:
        made = {"neoforge:conditions": [{"type": "nookworks:available", "items": NEEDS[name]}], **made}
    return made


def loot(name):
    """
    The machine, keeping the liquids in it (as Nookworks' machines' loot keeps theirs) and what else it keeps
    (nookcask:kept - a cask's age, a filter's bed, a batch under way; the name it was given at an anvil); a tall one only from its lower half.
    """
    entry = {"type": "minecraft:item", "name": f"nookcask:{name}",
             "modifier": {"type": "minecraft:copy_components", "source": "block_entity",
                          "include": ["nookworks:held_fluids", "nookcask:kept", "minecraft:max_stack_size", "minecraft:custom_name"]}}
    condition = {"type": "minecraft:survives_explosion"}
    if name in TALL:
        condition = {"type": "minecraft:all_of", "terms": [condition, {"type": "minecraft:match_block", "blocks": f"nookcask:{name}",
                                                                      "state": {"half": "lower"}}]}
    pool = {"rolls": 1, "bonus_rolls": 0.0, "condition": condition, "entries": [entry]}
    return {"type": "minecraft:block", "random_sequence": f"nookcask:blocks/{name}", "pools": [pool]}


def main():
    maps = DATA / "nookcask/data_maps"
    for name, table in (("crushing", CRUSHING), ("pressing", PRESSING), ("malting", MALTING), ("mashing", MASHING)):
        write(maps / f"item/{name}.json", {"values": table})
    for name, table in (("fermenting", FERMENTING), ("aging", AGING), ("distilling", DISTILLING), ("filtering", FILTERING)):
        write(maps / f"fluid/{name}.json", {"values": table})
    pickaxe, axe = [], []
    for name, (pattern, key, tool) in MACHINES.items():
        write(DATA / f"nookcask/recipe/{name}.json", recipe(name, pattern, key))
        write(DATA / f"nookcask/loot_table/blocks/{name}.json", loot(name))
        (pickaxe if tool == "pickaxe" else axe).append(f"nookcask:{name}")
    merge_tag(DATA / "minecraft/tags/block/mineable/pickaxe.json", pickaxe)
    merge_tag(DATA / "minecraft/tags/block/mineable/axe.json", axe)
    # the Wrench's Recover mode takes them up whole, the liquids in them, as it takes Nookworks' machines; a tall one by
    # either half (TallMachineBlock drops the machine below for the Wrench too; MachineTests checks both halves)
    merge_tag(DATA / "nookworks/tags/block/wrench_pickup.json", [f"nookcask:{name}" for name in MACHINES])
    # a Charcoal Filter's bed: charcoal, and any other mod's (not coal)
    write(DATA / "nookcask/tags/item/filter_charcoal.json", {"values": ["minecraft:charcoal", {"id": "#c:charcoal", "required": False}]})
    # malt in the common tag other mods' breweries know it by
    merge_tag(DATA / "c/tags/item/malts.json", ["nookcask:malt"])
    print("wrote the machines' data")


if __name__ == "__main__":
    main()
