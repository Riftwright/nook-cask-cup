"""The mod's icon and project logo: the bar by night and the cafe by morning, one picture halved down the middle - a glass
of red wine on the left, a cup of coffee on the right, the glass's foot and the saucer on one line (the user's pick,
2026-12-20, of seven drafts: the first four, each one outlined thing on a wine-red ground, were turned down).

All original pixel art, 32 x 32, drawn here and only ever enlarged by whole pixels.

Run from the mod folder:  python tools/make_logo.py   -> src/main/resources/nookcask.png (128 x 128, the mods list's
icon) and docs/listing/icon.png (512 x 512, the CurseForge logo)
"""
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[1]
MOD_ICON = MOD / "src/main/resources/nookcask.png"
LISTING = MOD / "docs/listing/icon.png"
N = 32

NIGHT, DAY = (24, 28, 60), (250, 226, 184)
STARS = ((3, 3, (250, 236, 180)), (8, 5, (126, 130, 190)), (2, 11, (126, 130, 190)), (12, 2, (90, 94, 150)),
         (4, 21, (126, 130, 190)), (8, 24, (70, 74, 130)), (2, 28, (70, 74, 130)))
# the glass: its edge, the light on it, the night through it; the wine, the light on it, its depth
EDGE, GLINT, INSIDE = (170, 194, 224), (244, 250, 255), (44, 50, 94)
WINE, WINE_LIT, WINE_DEEP = (186, 30, 64), (232, 84, 112), (126, 14, 46)
# the cup: china in the light, turning from it, in shade; the coffee, its crema; the steam
CHINA, SOFT, SHADE = (255, 255, 252), (236, 224, 212), (206, 186, 172)
COFFEE, CREMA, STEAM = (92, 48, 26), (168, 104, 58), (222, 184, 136)

BOWL = {5: 7, 6: 7, 7: 6, 8: 6, 9: 6, 10: 6, 11: 6, 12: 6, 13: 6, 14: 7, 15: 8, 16: 9, 17: 11}     # row: its left edge
CUP = {14: 26, 15: 26, 16: 26, 17: 26, 18: 26, 19: 26, 20: 25, 21: 25, 22: 24, 23: 22}             # row: its right edge
HANDLE = ((27, 15), (28, 15), (29, 16), (29, 17), (29, 18), (28, 19), (27, 20), (26, 20))
CURLS = ((18, 10), (18, 9), (19, 8), (19, 7), (18, 6), (18, 5), (23, 10), (23, 9), (24, 8), (24, 7), (23, 6))


def glass(px):
    for y, x0 in BOWL.items():
        for x in range(x0, 16):
            px[x, y] = (EDGE if x == x0 else INSIDE if y < 9 else WINE_LIT if y == 9
                        else WINE_DEEP if y > 15 or x == x0 + 1 else WINE)
    for y in (7, 8):
        px[BOWL[y] + 1, y] = GLINT
    for y in (10, 11, 12):
        px[BOWL[y] + 2, y] = WINE_LIT
    for x in range(11, 16):
        px[x, 18] = EDGE
    for y in range(19, 26):         # the stem
        px[14, y], px[15, y] = GLINT, EDGE
    for x in range(10, 15):         # the foot
        px[x, 25] = GLINT
    for x in range(8, 16):
        px[x, 26] = EDGE


def cup(px):
    for y, x1 in CUP.items():
        for x in range(16, x1 + 1):
            px[x, y] = CHINA if x < x1 - 2 else SOFT if x < x1 else SHADE
    for x in range(16, 27):         # the rim, the coffee under it
        px[x, 13] = CHINA
    for x in range(16, 26):
        px[x, 14] = CREMA if x < 22 else COFFEE
    px[26, 14] = CHINA
    for x, y in HANDLE:
        px[x, y] = SHADE
    for x in range(16, 30):         # the saucer
        px[x, 25] = SOFT
    for x in range(16, 28):
        px[x, 26] = SHADE
    for x, y in CURLS:
        px[x, y] = STEAM


def logo():
    img = Image.new("RGB", (N, N), DAY)
    img.paste(NIGHT, (0, 0, N // 2, N))
    px = img.load()
    for x, y, colour in STARS:
        px[x, y] = colour
    glass(px)
    cup(px)
    return img


def main():
    img = logo()
    for path, size in ((MOD_ICON, 128), (LISTING, 512)):
        img.resize((size, size), Image.NEAREST).save(path, optimize=True)
        print(f"wrote {path.relative_to(MOD).as_posix()}")


if __name__ == "__main__":
    main()
