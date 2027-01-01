"""Recipe-book unlocks for every recipe of ours, the way vanilla does it.

A recipe only shows in the vanilla recipe book once it is unlocked, and vanilla unlocks a recipe with a hidden
advancement at data/<ns>/advancement/recipes/<category>/<recipe>.json: granted when you pick up one of its
ingredients (or already have the recipe). Without these, anyone playing without JEI never sees our recipes.

As Nookworks' script of the same name, for data/nookcask/recipe: one for every recipe, made again each time, and those
of recipes that are gone taken away. Run from mod/ after adding or changing recipes, last of the data's scripts (tools/gen_all.py does):
python tools/gen_recipe_unlocks.py
"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data/nookcask"
CATEGORY = {"building": "building_blocks", "redstone": "redstone", "equipment": "tools", "food": "food", "misc": "misc"}


def write_kept(path, text):
    """Written in the file's own line endings (the repo holds both; a new file gets LF): run on another OS, nothing changes."""
    newline = "\r\n" if path.exists() and b"\r\n" in path.read_bytes() else "\n"
    path.write_text(text, encoding="utf-8", newline=newline)


def ingredients(recipe):
    """Item ids and #tags a recipe takes, in order, without repeats."""
    found = []

    def add(value):
        if isinstance(value, str):
            if value not in found:
                found.append(value)
        elif isinstance(value, list):
            for v in value:
                add(v)
        elif isinstance(value, dict):
            for key in ("item", "tag", "items"):
                if key in value:
                    add(("#" + value[key]) if key == "tag" else value[key])

    for key in ("key",):
        if key in recipe:
            for v in recipe[key].values():
                add(v)
    for key in ("ingredients", "ingredient", "base", "addition", "template", "input", "material"):
        if key in recipe:
            add(recipe[key])
    return found


def main():
    written = set()
    for path in sorted((DATA / "recipe").glob("*.json")):
        name = path.stem
        recipe = json.loads(path.read_text(encoding="utf-8"))
        items = ingredients(recipe)[:4]
        if not items:
            continue
        criteria = {"has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipes": f"nookcask:{name}"}}}
        for i, item in enumerate(items):
            criteria[f"has_{i}"] = {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": item}]}}
        # held by what holds its recipe (a part of Nookworks that is off): an unlock left naming a recipe that is not there, no world loads
        held = {"neoforge:conditions": recipe["neoforge:conditions"]} if "neoforge:conditions" in recipe else {}
        advancement = {**held, "parent": "minecraft:recipes/root", "criteria": criteria,
                       "requirements": [list(criteria.keys())], "rewards": {"recipes": [f"nookcask:{name}"]}}
        category = CATEGORY.get(recipe.get("category", "misc"), "misc")
        out = DATA / "advancement/recipes" / category / f"{name}.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        write_kept(out, json.dumps(advancement, indent=2) + "\n")
        written.add(out)
    for old in (DATA / "advancement/recipes").rglob("*.json"):
        if old not in written:
            old.unlink()
    print(f"wrote {len(written)} recipe unlocks")


if __name__ == "__main__":
    main()
