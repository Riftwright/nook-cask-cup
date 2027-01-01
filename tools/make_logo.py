"""The mod's icon and project logo: the bar by night and the cafe by morning, one picture halved down the middle - a glass
of red wine on the left, a cup of coffee on the right (the user's pick, 2026-12-20, of seven drafts: the first four, each
one outlined thing on a wine-red ground, were turned down). The picture is the one the user sent on 2027-01-01, in place of
those drawn here: tools/logo.png, 32 x 32, only ever enlarged by whole pixels.

Run from the mod folder:  python tools/make_logo.py   -> src/main/resources/nookcask.png (128 x 128, the mods list's
icon) and docs/listing/icon.png (512 x 512, the CurseForge logo)
"""
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[1]
DRAWING = MOD / "tools/logo.png"
MOD_ICON = MOD / "src/main/resources/nookcask.png"
LISTING = MOD / "docs/listing/icon.png"


def main():
    img = Image.open(DRAWING).convert("RGB")
    for path, size in ((MOD_ICON, 128), (LISTING, 512)):
        path.parent.mkdir(parents=True, exist_ok=True)      # docs/ is not in the published source
        img.resize((size, size), Image.NEAREST).save(path, optimize=True)
        print(f"wrote {path.relative_to(MOD).as_posix()}")


if __name__ == "__main__":
    main()
