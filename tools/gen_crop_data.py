"""The plants' data (dev.nookcask.registry.DrinkCrops): loot tables (what each plant drops broken, what picking it gives,
the cork an axe strips), the finds Nookworks' Sifter turns up (a global loot modifier on each of its sifting tables,
adding a small table of ours), the tags the machines find the harvest by, the cork oak's two tree shapes (used by its
sapling only: nothing places them in the world), the axe's strip of the cork, the recipes, the Wandering Trader's
offer and the peat's burn time.

The sifting finds are kept rare, near Nookworks' own new crops' rate (its corn and onions 0.2-0.3 in 100), so they do
not swell what its Sifter gives in every world with the add-on (the Nookworks session's review, A-8: ours were ten
times its rate). A seed is wanted once, and a Sifter takes a block a second, so a few minutes still start a farm. The
grapevines and the Cork Oak come three times as often as they did (the user, 2026-12-25: 250 blocks of dirt on average for
one of a kind was too long to wait for the first):

- dirt: barley seeds (1 in 100 blocks, one or two), a hop rhizome (1 in 200);
- coarse dirt - poor, stony ground, as vines like it: each grape variety's cutting, 12 in 1,000 each;
- podzol - acid forest soil: tea seeds (8 in 1,000) and a cork oak sapling (12 in 1,000);
- rooted dirt: a coffee seedling (6 in 1,000);
- mud: peat, cut from a bog (6 in 100) - a fuel wanted by the stack, not a seed.

Through Nookworks' Brass Mesh (its sifting_fine tables: half as fast, more small finds) the seeds and cuttings come
half as often again; podzol has no fine table of its own (the Sifter then rolls its coarse one), nor do we.

Run from the mod root:  python tools/gen_crop_data.py
"""
import json
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
DATA = MOD / "src/main/resources/data"
NS = "nookcask"

VARIETIES = ("cabernet_sauvignon", "merlot", "chardonnay")
RED, WHITE = ("cabernet_sauvignon", "merlot"), ("chardonnay",)


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((json.dumps(data, indent=2, ensure_ascii=False) + "\n").encode("utf-8"))


def merge_tag(path, values):
    """A tag file holding {@code values} and whatever it already held (as gen_data.merge_tag): vanilla's tags are shared
    with the other parts' generators, and none takes another's entries out."""
    old = json.loads(path.read_text(encoding="utf-8")).get("values", []) if path.exists() else []
    write(path, {"values": list(dict.fromkeys(old + list(values)))})


def item(name, count=None, condition=None):
    entry = {"type": "minecraft:item", "name": name}
    if count is not None:
        entry["modifier"] = {"type": "minecraft:set_count", "count": count}
    if condition is not None:
        entry["condition"] = condition
    return entry


def uniform(lo, hi):
    return {"type": "minecraft:uniform", "min": lo, "max": hi}


def state_is(block, **props):
    """The block broken is {@code block} in these states: a value, or (min, max) for a range."""
    state = {k: ({"min": str(v[0]), "max": str(v[1])} if isinstance(v, tuple) else str(v)) for k, v in props.items()}
    return {"type": "minecraft:match_block", "blocks": f"{NS}:{block}", "state": state}


def block_table(block, pools, explosion=True):
    table = {"type": "minecraft:block", "pools": pools, "random_sequence": f"{NS}:blocks/{block}"}
    if explosion:
        table = {"type": "minecraft:block", "modifier": {"type": "minecraft:explosion_decay"}, "pools": pools,
                 "random_sequence": f"{NS}:blocks/{block}"}
    write(DATA / f"{NS}/loot_table/blocks/{block}.json", table)


def interact_table(path, pools):
    write(DATA / f"{NS}/loot_table/{path}.json", {"type": "minecraft:block_interact", "pools": pools,
                                                  "random_sequence": f"{NS}:{path}"})


def pool(*entries, condition=None):
    p = {"rolls": 1, "entries": list(entries)}
    if condition is not None:
        p["condition"] = condition
    return p


def self_drop(block, name=None):
    block_table(block, [pool(item(name or f"{NS}:{block}"), condition={"type": "minecraft:survives_explosion"})], explosion=False)


# ---- loot: the plants broken and picked ----

def perennial(block, planting, harvest, grown, ripe, ripe_count, double=True):
    """Broken: what it was planted from, two once grown; its harvest if ripe. From the lower half only (a staked or
    tall plant's upper half drops nothing: breaking it takes the lower with it, which drops)."""
    lower = {"half": "lower"} if double else {}
    pools = [
        pool(item(planting), condition=state_is(block, **lower, age=(0, grown - 1))),
        pool(item(planting, count=2), condition=state_is(block, **lower, age=(grown, 5 if double else 3))),
        pool(item(harvest, count=ripe_count), condition=state_is(block, **lower, age=ripe)),
    ]
    block_table(block, pools)


def loot():
    # barley drops as wheat does: its grain when ripe, else a seed; ripe, up to three more seeds (Fortune adds)
    block_table("barley", [
        pool({"type": "minecraft:alternatives", "children": [
            item(f"{NS}:barley", condition=state_is("barley", age=7)), item(f"{NS}:barley_seeds")]}),
        pool({"type": "minecraft:item", "name": f"{NS}:barley_seeds", "modifier": {
            "type": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:binomial_with_bonus_count",
            "parameters": {"extra": 3, "probability": 0.5714286}}}, condition=state_is("barley", age=7)),
    ])
    # picked by hand: hop cones (two to four), bunches (two or three), a tea bush's flush (two or three shoots), coffee
    # cherries (three to five); broken ripe, a little less than picking gives
    perennial("hop_bine", f"{NS}:hop_rhizome", f"{NS}:hops", grown=3, ripe=5, ripe_count=uniform(1, 3))
    interact_table("harvest/hop_bine", [pool(item(f"{NS}:hops", count=uniform(2, 4)))])
    for v in VARIETIES:
        perennial(f"{v}_vine", f"{NS}:{v}_cutting", f"{NS}:{v}_grapes", grown=3, ripe=5, ripe_count=uniform(1, 2))
        interact_table(f"harvest/{v}_vine", [pool(item(f"{NS}:{v}_grapes", count=uniform(2, 3)))])
    # the trellis gives itself back, from the lower half
    for block, gives in (("trellis_post", "trellis_post"), ("trellis_wires", "trellis_wire"), ("hop_pole", "hop_pole")):
        block_table(block, [pool(item(f"{NS}:{gives}"), condition=state_is(block, half="lower"))])
    perennial("tea_bush", f"{NS}:tea_seeds", f"{NS}:tea_leaves", grown=2, ripe=3, ripe_count=uniform(1, 2), double=False)
    interact_table("harvest/tea_bush", [pool(item(f"{NS}:tea_leaves", count=uniform(2, 3)))])
    perennial("coffee_shrub", f"{NS}:coffee_seedling", f"{NS}:coffee_cherries", grown=2, ripe=5, ripe_count=uniform(2, 3))
    interact_table("harvest/coffee_shrub", [pool(item(f"{NS}:coffee_cherries", count=uniform(3, 5)))])

    # the cork oak: logs and wood drop themselves; the cork an axe strips, two pieces of bark a block
    for block in ("cork_oak_log", "cork_oak_wood", "stripped_cork_oak_log", "stripped_cork_oak_wood", "cork_oak_sapling"):
        self_drop(block)
    interact_table("strip/cork_oak", [pool(item(f"{NS}:cork_bark", count=2))])
    block_table("potted_cork_oak_sapling", [
        pool(item("minecraft:flower_pot"), condition={"type": "minecraft:survives_explosion"}),
        pool(item(f"{NS}:cork_oak_sapling"), condition={"type": "minecraft:survives_explosion"})], explosion=False)
    # its leaves as an oak's: themselves to shears or silk touch, else now and then a sapling or a stick (no apples:
    # an oak's acorns are not food here)
    shear = {"type": "minecraft:any_of", "terms": ["minecraft:tool/can_shear", "minecraft:tool/can_silk_touch"]}
    block_table("cork_oak_leaves", [
        pool({"type": "minecraft:alternatives", "children": [
            item(f"{NS}:cork_oak_leaves", condition=shear),
            item(f"{NS}:cork_oak_sapling", condition={"type": "minecraft:all_of", "terms": [
                {"type": "minecraft:survives_explosion"},
                {"type": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.05, 0.0625, 0.083333336, 0.1]}]})]}),
        pool({"type": "minecraft:item", "name": "minecraft:stick", "condition": {
            "type": "minecraft:table_bonus", "enchantment": "minecraft:fortune",
            "chances": [0.02, 0.022222223, 0.025, 0.033333335, 0.1]},
            "modifier": [{"type": "minecraft:set_count", "count": uniform(1, 2)}, {"type": "minecraft:explosion_decay"}]},
            condition={"type": "minecraft:inverted", "term": shear}),
    ], explosion=False)


# ---- the Sifter's finds ----

SIFTING = {
    # base block: (coarse mesh entries, fine mesh entries) - (item, weight per thousand, count)
    "dirt": ([("barley_seeds", 10, (1, 2)), ("hop_rhizome", 5, None)],
             [("barley_seeds", 15, (1, 2)), ("hop_rhizome", 8, None)]),
    "coarse_dirt": ([(f"{v}_cutting", 12, None) for v in VARIETIES],
                    [(f"{v}_cutting", 18, None) for v in VARIETIES]),
    "podzol": ([("tea_seeds", 8, (1, 2)), ("cork_oak_sapling", 12, None)], None),
    "rooted_dirt": ([("coffee_seedling", 6, None)], [("coffee_seedling", 9, None)]),
    "mud": ([("peat", 60, (1, 2))], [("peat", 60, (1, 2))]),
}


def sifting():
    for block, (coarse, fine) in SIFTING.items():
        for mesh, entries in (("sifting", coarse), ("sifting_fine", fine)):
            if entries is None:
                continue
            found = [item(f"{NS}:{name}", count=uniform(*count) if count else None) | {"weight": weight}
                     for name, weight, count in entries]
            empty = {"type": "minecraft:empty", "weight": 1000 - sum(w for _, w, _ in entries)}
            write(DATA / f"{NS}/loot_table/{mesh}/{block}.json", {
                "type": "minecraft:chest", "pools": [pool(empty, *found)], "random_sequence": f"{NS}:{mesh}/{block}"})
            write(DATA / f"{NS}/loot_modifiers/{mesh}_{block}.json", {
                "type": "neoforge:add_table",
                "condition": {"type": "neoforge:loot_table_id", "loot_table_id": f"nookworks:{mesh}/minecraft/{block}"},
                "table": f"{NS}:{mesh}/{block}"})


# ---- tags ----

def tags():
    def tag(kind, name, values):
        # vanilla's tags are shared with the other parts' generators (the axe's holds the bar's wood and the machines):
        # added to, never written over
        ns, path = name.split(":")
        if ns == "minecraft":
            merge_tag(DATA / f"{ns}/tags/{kind}/{path}.json", values)
        else:
            write(DATA / f"{ns}/tags/{kind}/{path}.json", {"values": values})

    grapes = [f"{NS}:{v}_grapes" for v in VARIETIES]
    tag("item", "c:seeds/barley", [f"{NS}:barley_seeds"])
    # (tea's word is Croptopia's, for the crop and for its seeds)
    tag("item", "c:seeds/tea_leaves", [f"{NS}:tea_seeds"])
    tag("item", "c:seeds", ["#c:seeds/barley", "#c:seeds/tea_leaves"])
    tag("item", "c:crops/barley", [f"{NS}:barley"])
    tag("item", "c:crops/hops", [f"{NS}:hops"])
    tag("item", "c:crops/grape", grapes)
    tag("item", "c:crops/tea_leaves", [f"{NS}:tea_leaves"])
    tag("item", "c:crops/coffee_cherries", [f"{NS}:coffee_cherries"])
    tag("item", "c:crops", [f"#c:crops/{crop}" for crop in ("barley", "hops", "grape", "tea_leaves", "coffee_cherries")])
    tag("item", "c:foods/fruit", grapes)
    tag("item", f"{NS}:red_grapes", [f"{NS}:{v}_grapes" for v in RED])
    tag("item", f"{NS}:white_grapes", [f"{NS}:{v}_grapes" for v in WHITE])
    tag("item", f"{NS}:grapes", [f"#{NS}:red_grapes", f"#{NS}:white_grapes"])
    tag("item", f"{NS}:grape_cuttings", [f"{NS}:{v}_cutting" for v in VARIETIES])
    # what withers and what dries on a Thin Rope (gen_cafe_data.py): any mod's
    tag("item", f"{NS}:tea_leaves", ["#c:crops/tea_leaves"])
    tag("item", f"{NS}:coffee_cherries", ["#c:crops/coffee_cherries"])
    tag("item", f"{NS}:cork_bark", [f"{NS}:cork_bark"])
    tag("item", f"{NS}:peat", [f"{NS}:peat"])
    # chickens and parrots eat barley seed as they eat wheat seed
    tag("item", "minecraft:chicken_food", [f"{NS}:barley_seeds"])
    tag("item", "minecraft:parrot_food", [f"{NS}:barley_seeds"])
    # a farmer villager replants barley it has harvested (and so picks its seed up: vanilla's villager_picks_up holds this tag)
    tag("item", "minecraft:villager_plantable_seeds", [f"{NS}:barley_seeds"])

    logs = [f"{NS}:cork_oak_log", f"{NS}:cork_oak_wood", f"{NS}:stripped_cork_oak_log", f"{NS}:stripped_cork_oak_wood"]
    for kind in ("block", "item"):
        tag(kind, f"{NS}:cork_oak_logs", logs)
        tag(kind, "minecraft:logs_that_burn", [f"#{NS}:cork_oak_logs"])
        tag(kind, "minecraft:leaves", [f"{NS}:cork_oak_leaves"])
        tag(kind, "minecraft:saplings", [f"{NS}:cork_oak_sapling"])
        tag(kind, "c:stripped_logs", [f"{NS}:stripped_cork_oak_log"])
        tag(kind, "c:stripped_woods", [f"{NS}:stripped_cork_oak_wood"])
    tag("block", "minecraft:overworld_natural_logs", [f"{NS}:cork_oak_log"])
    for kind in ("block", "item"):
        tag(kind, "c:natural_logs/overworld", [f"{NS}:cork_oak_log"])
        tag(kind, "c:natural_woods", [f"{NS}:cork_oak_wood"])
    # (the vines and the bine as vanilla's vine)
    tag("block", "minecraft:mineable/axe", [*logs, f"{NS}:trellis_post", f"{NS}:hop_pole", *(f"{NS}:{v}_vine" for v in VARIETIES), f"{NS}:hop_bine"])
    tag("block", "minecraft:flower_pots", [f"{NS}:potted_cork_oak_sapling"])
    # (the bine: tilled Nourished Soil bears what is in it; barley it knows by its class too)
    tag("block", "minecraft:crops", [f"{NS}:barley", f"{NS}:hop_bine"])
    tag("block", "minecraft:bee_growables", [f"{NS}:barley"])
    vines = [f"{NS}:{v}_vine" for v in VARIETIES]
    # a crop in farmland keeps it from drying back to dirt
    tag("block", "minecraft:maintains_farmland", [f"{NS}:barley", f"{NS}:hop_pole", f"{NS}:hop_bine", *vines, f"{NS}:tea_bush",
                                                  f"{NS}:coffee_shrub"])
    # the soils: hops in farmland as a crop; vines in any soil, poor or tilled; tea in acid podzol or any soil; coffee too
    tag("block", f"{NS}:supports_hops", ["minecraft:farmland"])
    soil = ["#minecraft:dirt", "#minecraft:grass_blocks", "minecraft:farmland"]
    tag("block", f"{NS}:supports_grapevines", soil)
    tag("block", f"{NS}:supports_tea", soil)
    tag("block", f"{NS}:supports_coffee", soil)


# ---- the cork oak ----

def tree(name, trunk, foliage, size):
    write(DATA / f"{NS}/worldgen/feature/{name}.json", {
        "type": "minecraft:tree",
        "below_trunk_provider": "minecraft:soil_beneath_tree",
        "decorators": [],
        "foliage_placer": foliage,
        "foliage_provider": {"id": f"{NS}:cork_oak_leaves", "properties": {"distance": "7", "persistent": "false", "waterlogged": "false"}},
        "ignore_vines": True,
        "minimum_size": size,
        "trunk_placer": trunk,
        # a log the tree grows is part of a living tree: stripped, it grows its bark back (CorkOakLogBlock.LIVING)
        "trunk_provider": {"id": f"{NS}:cork_oak_log", "properties": {"axis": "y", "living": "true"}},
    })


def limbs(base, reach, counts):
    """Cherry's trunk placer: a short bole that parts near its top into two or three limbs reaching out sideways."""
    return {"type": "minecraft:cherry_trunk_placer", "base_height": base, "height_rand_a": 1, "height_rand_b": 0,
            "branch_count": {"type": "minecraft:weighted_list",
                             "distribution": [{"data": n, "weight": w} for n, w in counts]},
            "branch_horizontal_length": {"type": "minecraft:uniform", "min_inclusive": reach[0], "max_inclusive": reach[1]},
            "branch_start_offset_from_top": {"min_inclusive": -3, "max_inclusive": -2},
            "branch_end_offset_from_top": {"type": "minecraft:uniform", "min_inclusive": -1, "max_inclusive": 0}}


def cork_oak():
    # Shapes tried against each other in renders of grown trees (tools/render_trees.py): fancy-oak trunks made
    # lollipops, a forked trunk under blob domes made flat slabs that hid the trunk. A cork oak is a short, stout bole
    # under a broad, lumpy crown, the limbs showing beneath it: cherry's limbs under fancy oak's rounded clumps
    two = {"type": "minecraft:two_layers_feature_size", "limit": 1, "lower_size": 0, "upper_size": 2}
    tree("cork_oak", limbs(5, (2, 3), ((2, 1), (3, 1))),
         {"type": "minecraft:fancy_foliage_placer", "radius": 2, "offset": 1, "height": 3}, two)
    # an older, wider one: lower and longer limbs, the leaves scattered loosely over them
    tree("cork_oak_spreading", limbs(4, (3, 4), ((2, 1), (3, 2))),
         {"type": "minecraft:random_spread_foliage_placer", "radius": 3, "offset": 0, "foliage_height": 2,
          "leaf_placement_attempts": 120}, two)

    # the axe strips the cork - from the face struck, as a hoe's hanging roots from rooted dirt - and keeps the way
    # the log lies, and whether a living tree grew it
    transforms = {}
    for barked, stripped in (("cork_oak_log", "stripped_cork_oak_log"), ("cork_oak_wood", "stripped_cork_oak_wood")):
        transforms[f"{NS}:{barked}"] = {"transformer": "minecraft:axe", "transform_data": {
            "block_state_provider": {"type": "minecraft:rule_based", "rules": [{
                "if_true": {"type": "minecraft:matching_blocks", "blocks": f"{NS}:{barked}"},
                "then": {"type": "minecraft:copy_properties", "source": {"id": f"{NS}:{stripped}", "properties": {"axis": "y"}}}}]},
            "item_damage_per_use": 1,
            "sound": "minecraft:item.axe.strip",
            "loot": f"{NS}:strip/cork_oak",
            "drop_strategy": "clicked_face"}}
    write(DATA / "neoforge/data_maps/block/transformables.json", {"values": transforms})

    # recipes: wood from logs as vanilla's, and the logs saw into oak planks (no planks of its own)
    for log, wood in (("cork_oak_log", "cork_oak_wood"), ("stripped_cork_oak_log", "stripped_cork_oak_wood")):
        write(DATA / f"{NS}/recipe/{wood}.json", {"type": "minecraft:crafting_shaped", "category": "building", "group": "bark",
                                                  "key": {"#": f"{NS}:{log}"}, "pattern": ["##", "##"],
                                                  "result": {"count": 3, "id": f"{NS}:{wood}"}})
    write(DATA / f"{NS}/recipe/oak_planks_from_cork_oak.json", {
        "type": "minecraft:crafting_shapeless", "category": "building", "group": "planks",
        "ingredients": [f"#{NS}:cork_oak_logs"], "result": {"count": 4, "id": "minecraft:oak_planks"}})


def trellis():
    """Two fences make two posts, three iron nuggets six lengths of wire: a row of six vines. Three sticks end to end make a
    hop pole."""
    write(DATA / f"{NS}/recipe/hop_pole.json", {
        "type": "minecraft:crafting_shaped", "category": "building", "key": {"#": "#c:rods/wooden"}, "pattern": ["#", "#", "#"],
        "result": {"count": 1, "id": f"{NS}:hop_pole"}})
    write(DATA / f"{NS}/recipe/trellis_post.json", {
        "type": "minecraft:crafting_shaped", "category": "building", "key": {"#": "#minecraft:wooden_fences"}, "pattern": ["#", "#"],
        "result": {"count": 2, "id": f"{NS}:trellis_post"}})
    write(DATA / f"{NS}/recipe/trellis_wire.json", {
        "type": "minecraft:crafting_shaped", "category": "building", "key": {"#": "minecraft:iron_nugget"}, "pattern": ["###"],
        "result": {"count": 6, "id": f"{NS}:trellis_wire"}})


# ---- the rest ----

def misc():
    # the Wandering Trader: now and then one offer of a plant of ours, one of eight (Nookworks' pick_one), priced as
    # his saplings and seeds are, among his uncommon offers so it is never more than one
    write(DATA / f"{NS}/villager_trade/wandering_trader/drink_plants.json", {
        "gives": {"id": f"{NS}:barley_seeds"},
        "given_item_modifier": {"type": "nookworks:pick_one", "choices": [
            {"item": f"{NS}:barley_seeds", "count": 3, "extra_cost": 0},
            {"item": f"{NS}:hop_rhizome", "count": 1, "extra_cost": 2},
            *({"item": f"{NS}:{v}_cutting", "count": 1, "extra_cost": 2} for v in VARIETIES),
            {"item": f"{NS}:tea_seeds", "count": 2, "extra_cost": 2},
            {"item": f"{NS}:coffee_seedling", "count": 1, "extra_cost": 3},
            {"item": f"{NS}:cork_oak_sapling", "count": 1, "extra_cost": 4}]},
        "max_uses": 6,
        "reputation_discount": 0.05,
        "wants": {"count": 1, "id": "minecraft:emerald"}})
    write(DATA / "minecraft/tags/villager_trade/wandering_trader/uncommon.json",
          {"replace": False, "values": [f"{NS}:wandering_trader/drink_plants"]})


def main():
    loot()
    sifting()
    tags()
    cork_oak()
    trellis()
    misc()
    print("wrote the plants' loot, sifting finds, tags, trees, strip, recipes and trade")


if __name__ == "__main__":
    main()
