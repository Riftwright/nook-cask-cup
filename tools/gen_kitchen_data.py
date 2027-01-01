"""The kitchen's data (dev.nookcask.registry.DrinkKitchen): cheese in Nookworks' Iron Pot, what the Basket Press shapes, how it
lies on a plate, and what is served hot.

- Served hot: rice, soups, stews and noodles steam where they stand on a table: Nookworks' own, and vanilla's.
- Cheese: a bucket of milk curdled with sour white grapes and salt - the juice of unripe grapes, verjuice, is an old way to do
  it - is pressed into a wheel, and the wheel ripens where it stands (kitchen/CheeseWheelBlock).

Run from the mod root:  python tools/gen_kitchen_data.py   (after gen_machines_data.py)
"""
import json

from gen_crop_data import block_table, item, pool, state_is
from gen_data import DATA, write

NS = "nookcask"


def merge_map(path, values):
    """A data map file holding {@code values} beside what another part's generator put there."""
    old = json.loads(path.read_text(encoding="utf-8"))["values"] if path.exists() else {}
    write(path, {"values": {**old, **values}})


def pot(name, ingredients, result, count, colour):
    write(DATA / f"{NS}/recipe/pot/{name}.json", {
        # Nookworks' kitchen switched off takes these with it
        "neoforge:conditions": [{"type": "nookworks:available", "items": ["nookworks:iron_pot"]}],
        "type": "nookworks:pot", "ingredients": [{"ingredient": i} for i in ingredients], "liquid": "water", "amount": 250, "time": 400,
        "result": {"id": f"{NS}:{result}", "count": count}, "color": colour})


def cheese():
    pot("curd", ["minecraft:milk_bucket", f"#{NS}:white_grapes", "#c:dusts/salt"], "curd", 1, "#f2eddc")
    merge_map(DATA / f"{NS}/data_maps/item/pressing.json", {f"{NS}:curd": {"turns": 8, "leftover": f"{NS}:cheese_wheel"}})
    # whole, the wheel drops itself as ripe as it is; cut into, the quarters left of it
    def ripe(yes, slices=None):
        terms = [state_is("cheese_wheel", age=3)] if yes else [{"type": "minecraft:inverted", "term": state_is("cheese_wheel", age=3)}]
        return {"type": "minecraft:all_of", "terms": terms + ([state_is("cheese_wheel", slices=slices)] if slices else [])}
    whole = item(f"{NS}:cheese_wheel", condition=state_is("cheese_wheel", slices=4))
    whole["modifier"] = {"type": "minecraft:copy_state", "block": f"{NS}:cheese_wheel", "properties": ["age"],
                         # a white one as it came from the press, to stack with those
                         "condition": {"type": "minecraft:inverted", "term": state_is("cheese_wheel", age=0)}}
    cut = [item(f"{NS}:{name}", count=n, condition=ripe(yes, n)) for yes, name in ((False, "cheese"), (True, "aged_cheese")) for n in (1, 2, 3)]
    block_table("cheese_wheel", [pool({"type": "minecraft:alternatives", "children": [whole, *cut]},
                                      condition={"type": "minecraft:survives_explosion"})], explosion=False)
    write(DATA / "c/tags/item/foods/cheese.json", {"values": [f"{NS}:cheese", f"{NS}:aged_cheese"]})
    write(DATA / "c/tags/item/foods.json", {"values": ["#c:foods/cheese"]})


def servings():
    """How they lie on Nookworks' Plate and Wooden Tray: heights in pixels as their models stand (gen_kitchen.py)."""
    write(DATA / "nookworks/data_maps/item/serving.json", {"values": {
        f"{NS}:cheese": {"plate": 2, "height": 3.0}, f"{NS}:aged_cheese": {"plate": 2, "height": 3.0}}})


def steaming():
    """What is served hot, and steams where it stands (dev.nookcask.drink.Steaming; the user, 2026-12-24): Nookworks' rice, soups,
    stew and noodles, on the table and on a plate, and vanilla's stews. An entry whose item is gone takes no other with it."""
    bowls = ("cooked_rice", "fried_rice", "stir_fried_vegetables", "vegetable_soup", "cream_stew", "corn_potage", "udon")
    dishes = [*(f"nookworks:{dish}" for dish in (*bowls, "plated_fried_rice", "plated_stir_fried_vegetables")),
              *(f"minecraft:{stew}" for stew in ("mushroom_stew", "beetroot_soup", "rabbit_stew", "suspicious_stew"))]
    write(DATA / f"{NS}/tags/item/steaming.json", {"values": [{"id": dish, "required": False} for dish in dishes]})


def main():
    cheese()
    servings()
    steaming()
    print("wrote the kitchen's recipes, tables, drops and tags")


if __name__ == "__main__":
    main()
