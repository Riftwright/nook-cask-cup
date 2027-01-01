"""How the world treats our blocks: what fire takes, what running water washes away and what stops it, and what is carried off whole.

- Fire (NeoForge's `flammable` map): the bar's pieces as the planks they are made of (none of crimson or warped wood), the cork oak
  as vanilla's trees, a Trellis Post and a Hop Pole as a fence. Not the Keg: its beer would go with it (vanilla's barrel and Nookworks'
  Storage Barrels do not burn either).
- Water: 26.4 goes by two tags of vanilla's, no longer by a block's shape. What is solid is in `blocks_motion` (by way of
  `blocks_motion_no_leaves`): water and rain stop at it, and no bucket takes its place. All else is in `washed_away_by_fluids`, but
  what has water of its own to stand in. gametest/NeighbourTests holds every block of ours to it.
- Opened (the user, 2026-12-29 of Nookworks' chests, 2027-01-01 of ours): a right click on an item frame or a sign that hangs on one
  of our machines opens the machine (`#nookworks:opens_behind_frames`). Nookworks knows a block that opens by its menu, and ours has
  none of the kinds it knows: every machine with a screen is named. gametest/ScreenTests holds them all to it.
- Carried (the user, 2026-12-24): Nookworks' rope and Nook Technology's Hand Truck take our machines of one block, and the Keg, with
  all that is in them (`#nookworks:carriable`; a Bar Counter goes as any cube does). The two-high ones stay, and other mods' movers, which would
  take one half of them, are asked to leave them (`#c:relocation_not_supported`). gametest/CarryTests holds every block to it.

Run from the mod root:  python tools/gen_world_data.py
"""
from gen_crop_data import VARIETIES
from gen_data import DATA, LIQUIDS, merge_tag, write

NS = "nookcask"
WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "poplar", "crimson", "warped",
         "bamboo", "dawnwood")
BAR = ("bar_counter", "bar_stool", "stemware_rack", "back_bar_shelf", "wine_rack")
MACHINES = ("crusher_destemmer", "basket_press", "oak_cask", "malt_kiln", "brew_kettle", "charcoal_filter", "bottler", "coffee_roaster",
            "coffee_machine", "samovar", "cocoa_pot", "tea_roller", "tea_tray")
ONE_BLOCK = (*MACHINES, "keg")
TWO_HIGH = ("fermentation_tank", "pot_still")


def fire():
    odds = {f"{NS}:{wood}_{piece}": (5, 20) for piece in BAR for wood in WOODS if wood not in ("crimson", "warped")}
    odds |= {f"{NS}:{log}": (5, 5) for log in ("cork_oak_log", "cork_oak_wood", "stripped_cork_oak_log", "stripped_cork_oak_wood")}
    odds |= {f"{NS}:cork_oak_leaves": (30, 60), f"{NS}:trellis_post": (5, 20), f"{NS}:hop_pole": (5, 20)}
    write(DATA / "neoforge/data_maps/block/flammable.json",
          {"values": {block: {"ignite_odds": ignite, "burn_odds": burn} for block, (ignite, burn) in odds.items()}})


def water():
    solid = [f"{NS}:{wood}_{piece}" for piece in BAR if piece != "bar_stool" for wood in WOODS]
    solid += [f"{NS}:{block}" for block in (*ONE_BLOCK, *TWO_HIGH, "beer_tap", "hop_pole", "hop_bine", "trellis_post", "tea_bush")]
    merge_tag(DATA / "minecraft/tags/block/blocks_motion_no_leaves.json", solid)
    washed = [*LIQUIDS, "barley", "coffee_shrub", *(f"{grape}_vine" for grape in VARIETIES), "trellis_wires",
              "cheese_wheel", "standing_bottles", "teapot", "beer_mug", "tea_cup", "coffee_cup", "whisky_glass", "shot_glass",
              "saucerless_tea_cup", "saucerless_coffee_cup", "saucer"]
    merge_tag(DATA / "minecraft/tags/block/washed_away_by_fluids.json", [f"{NS}:{block}" for block in washed])


def opened():
    write(DATA / "nookworks/tags/block/opens_behind_frames.json", {"values": [f"{NS}:{block}" for block in (*MACHINES, *TWO_HIGH)]})


def carried():
    write(DATA / "nookworks/tags/block/carriable.json", {"values": [f"{NS}:{block}" for block in ONE_BLOCK]})
    write(DATA / "c/tags/block/relocation_not_supported.json", {"values": [f"{NS}:{block}" for block in TWO_HIGH]})


def main():
    fire()
    water()
    opened()
    carried()
    print("wrote what fire and water do, what opens through a frame, and what is carried")


if __name__ == "__main__":
    main()
