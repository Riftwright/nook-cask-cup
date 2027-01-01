"""Every generated file of the mod made again from its script, in an order that works (as Nookworks' script of the same name).

Run from mod/ after a Gradle build:  python tools/gen_all.py
Afterwards nothing under src/ should differ from what is staged (or, with nothing staged, committed); a file that does was
edited by hand, or its script was changed and not run.

The order matters: some scripts add to a file another writes. The textures first, then the models, then the data - the kitchen's
after the crops', the machines' and the cafe's, whose tags and data maps it adds to - and the recipe book's unlocks last, as each
takes its recipe's condition (without it no world loads where that part of Nookworks is off). Then Nookworks' own script for
where a Machine Bell sits on our machines, from its checkout beside ours (it writes nothing there). Left out: sounds/picked.py (it
needs the takes it was made from, which are not in the repo) and make_logo.py.
"""
import os
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NOOKWORKS = next(p for p in ROOT.parents if (p / "mine_mod").is_dir()) / "mine_mod"
SCRIPTS = [*(f"textures/{name}" for name in ("gen_liquids", "gen_kit_textures", "gen_wood_textures", "gen_machine_textures", "gen_crop_textures",
                                             "gen_cafe_textures", "gen_bottle_textures", "gen_item_icons", "gen_effect_icons", "gen_kitchen",
                                             "gen_particle_textures")),
           *(f"models/{name}" for name in ("gen_crop_models", "gen_vessels", "gen_bottles", "gen_machines", "gen_cafe", "gen_bar", "gen_bar_more")),
           "gen_data", "gen_crop_data", "gen_machines_data", "gen_cafe_data", "gen_bottling_data", "gen_kitchen_data", "gen_world_data",
           "gen_recipe_unlocks"]


def run(command, cwd):
    ran = subprocess.run([sys.executable, *command], cwd=cwd, capture_output=True, text=True, encoding="utf-8", errors="replace",
                         env={**os.environ, "PYTHONDONTWRITEBYTECODE": "1", "PYTHONIOENCODING": "utf-8"})
    if ran.returncode != 0:
        print(ran.stdout + ran.stderr)
        print(f"{command[0]} failed; stopped there")
        sys.exit(1)


def main():
    for script in SCRIPTS:
        run([f"tools/{script}.py"], ROOT)
    bells = NOOKWORKS / "tools/textures/gen_machine_bell.py"
    if bells.exists():
        run([str(bells), "--mod", str(ROOT / "src/main/resources"), "nookcask"], NOOKWORKS)
    else:
        print("no Nookworks checkout beside this one: where its Machine Bell sits on our machines is left as it was")
    changed = subprocess.run(["git", "status", "--short", "-uall", "--", "src/main/resources"], cwd=ROOT, capture_output=True, text=True).stdout
    changed = "\n".join(line for line in changed.splitlines() if line[1] != " ")
    print(f"ran {len(SCRIPTS)} scripts")
    if changed:
        print("these differ from what is staged or committed:\n" + changed)
        return 1
    print("every generated file is as its script makes it")
    return 0


if __name__ == "__main__":
    sys.exit(main())
