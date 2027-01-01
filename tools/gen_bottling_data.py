"""Bottling's data (dev.nookcask.bottling, registry/DrinkBottling.java): what each drink is bottled in (the data map
nookcask:bottling), the bottles', corks', caps' and Bottler's recipes, the Bottler's drop (keeping the drink in its
reservoir, as every machine of ours does) and its tag. A full bottle holds its servings at a glass (250 mB) each:
dev.nookcask.bottling.BottledDrinkItem, and BottlingTests checks the two agree.
Run from the mod root:  python tools/gen_bottling_data.py
"""
from gen_data import DATA, merge_tag, write

GLASS = 250
# liquid -> (empty bottle, closure, bottled, servings)
BOTTLING = {
    "nookcask:red_wine": ("nookcask:empty_wine_bottle", "nookcask:cork", "nookcask:bottled_red_wine", 3),
    "nookcask:white_wine": ("nookcask:empty_wine_bottle", "nookcask:cork", "nookcask:bottled_white_wine", 3),
    "nookcask:beer": ("nookcask:empty_beer_bottle", "nookcask:crown_cap", "nookcask:bottled_beer", 1),
    "nookcask:whisky": ("nookcask:empty_spirits_bottle", "nookcask:cork", "nookcask:bottled_whisky", 3),
    "nookcask:vodka": ("nookcask:empty_spirits_bottle", "nookcask:cork", "nookcask:bottled_vodka", 3),
}

SHAPELESS = {
    # the bottling line's own bottles, from glass bottles: green and brown by a dye, the spirits' heavier glass by a block
    "empty_wine_bottle": (["minecraft:glass_bottle"] * 3 + ["#c:dyes/green"], 3),
    "empty_beer_bottle": (["minecraft:glass_bottle"] * 3 + ["#c:dyes/brown"], 3),
    "empty_spirits_bottle": (["minecraft:glass_bottle"] * 2 + ["#c:glass_blocks/colorless"], 2),
    # corks cut from cork oak bark (stripped off a living tree with an axe), caps pressed from iron
    "cork": (["#nookcask:cork_bark"], 4),
    "crown_cap": (["#c:nuggets/iron", "#c:nuggets/iron"], 4),
}


def main():
    write(DATA / "nookcask/data_maps/fluid/bottling.json", {"values": {
        liquid: {"bottle": bottle, "closure": closure, "result": result, "amount": servings * GLASS}
        for liquid, (bottle, closure, result, servings) in BOTTLING.items()}})
    for name, (ingredients, count) in SHAPELESS.items():
        write(DATA / f"nookcask/recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
                                                       "ingredients": ingredients, "result": {"id": f"nookcask:{name}", "count": count}})
    write(DATA / "nookcask/recipe/bottler.json", {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "key": {"I": "minecraft:iron_ingot", "B": "minecraft:bucket", "P": "#minecraft:wooden_slabs"},
        "pattern": [" I ", "IBI", "PPP"], "result": {"id": "nookcask:bottler", "count": 1}})
    write(DATA / "nookcask/loot_table/blocks/bottler.json", {
        "type": "minecraft:block", "random_sequence": "nookcask:blocks/bottler",
        "pools": [{"rolls": 1, "bonus_rolls": 0.0, "condition": {"type": "minecraft:survives_explosion"},
                   "entries": [{"type": "minecraft:item", "name": "nookcask:bottler",
                                "modifier": {"type": "minecraft:copy_components", "source": "block_entity",
                                             "include": ["nookworks:held_fluids", "minecraft:max_stack_size", "minecraft:custom_name"]}}]}]})
    # two groups to sort by (the Precision Sorter lists a tag of ours that has a name: lang_tags.py)
    write(DATA / "nookcask/tags/item/bottled_drinks.json", {"values": [result for _, _, result, _ in BOTTLING.values()]})
    write(DATA / "nookcask/tags/item/empty_bottles.json", {"values": list(dict.fromkeys(bottle for bottle, *_ in BOTTLING.values()))})
    merge_tag(DATA / "minecraft/tags/block/mineable/pickaxe.json", ["nookcask:bottler"])
    # the Wrench's Recover mode takes it up whole, the drink in its reservoir, as it takes Nookworks' machines
    merge_tag(DATA / "nookworks/tags/block/wrench_pickup.json", ["nookcask:bottler"])
    print("wrote bottling's data")


if __name__ == "__main__":
    main()
