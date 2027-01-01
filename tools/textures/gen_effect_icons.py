"""The add-on's effect icons (textures/mob_effect/, 18 x 18, as vanilla's): drawn flat from the maps below, then
shaded with Nookworks' texkit (ITEM), the outlines kept. In vanilla's manner: one chunky object filling the square, an
outline a darker shade of its own colour, a highlight on its lit side.

- Tipsy (ほろ酔い): a wine glass, the red wine in it sloshed up its left side.
- Warmth (ぬくもり): a warm orange mug of something hot, its handle to the right, two wisps of steam over it, half
  see-through.
- Lined Stomach (おつまみ): a wedge of ripe cheese, holes in its cut face.

Original work, deterministic. Run from the mod root: python tools/textures/gen_effect_icons.py
"""
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))

import texkit  # noqa: E402

OUT = MOD / "src/main/resources/assets/nookcask/textures/mob_effect"

TIPSY = [
    "..................",
    "..................",
    "....OhhhhhhhhO....",
    "....OgggggggwO....",
    "....ORRrggggwO....",
    "....ORrrrrrgwO....",
    "....ORrrrrrrdO....",
    "....ORrrrrrrdO....",
    ".....ORrrrrdO.....",
    "......ORrrdO......",
    ".......OggO.......",
    ".......OgwO.......",
    ".......OgwO.......",
    ".......OgwO.......",
    "......OOgwOO......",
    ".....OhhgggwO.....",
    ".....OOOOOOOO.....",
    "..................",
]
TIPSY_COLOURS = {
    "O": (66, 40, 58), "h": (238, 248, 250), "g": (190, 216, 226), "w": (140, 168, 184),
    "R": (206, 70, 86), "r": (156, 30, 52), "d": (108, 18, 38),
}

WARMTH = [
    "..................",
    ".......s....s.....",
    "......s....s......",
    "......s....s......",
    ".......s....s.....",
    ".......s....s.....",
    "..................",
    "...OOOOOOOOOO.....",
    "...OkkkkkkkkO.....",
    "...OLmmmmmmdOOO...",
    "...OLmmmmmmdO.O...",
    "...OLbbbbbbdO.O...",
    "...OLmmmmmmdO.O...",
    "...OLmmmmmmdOOO...",
    "...OLmmmmmmdO.....",
    "....OOOOOOOO......",
    "..................",
    "..................",
]
WARMTH_COLOURS = {
    "O": (84, 38, 22), "k": (98, 58, 40), "L": (244, 162, 92), "m": (214, 110, 52), "d": (160, 70, 34),
    "b": (246, 214, 150), "s": (242, 238, 230),
}

LINED_STOMACH = [
    "..................",
    "..................",
    "..............OO..",
    "...........OOOhhO.",
    "........OOOhhhhhO.",
    ".....OOOhhhhhhhhO.",
    "..OOOhhhhhhhhhhhO.",
    ".OhhhhhhhhhhhhhhO.",
    ".OOOOOOOOOOOOOOOO.",
    ".OcccccccccceccdO.",
    ".OccecccccccccddO.",
    ".OceeecccceecccdO.",
    ".OccecccceeeeccdO.",
    ".OcccccccceecccdO.",
    ".OccccecccccccddO.",
    ".OddddddddddddddO.",
    ".OOOOOOOOOOOOOOOO.",
    "..................",
]
LINED_STOMACH_COLOURS = {"O": (122, 70, 20), "h": (255, 232, 146), "c": (244, 194, 74), "d": (214, 154, 48), "e": (196, 128, 36)}


def draw(rows, colours):
    assert len(rows) == 18 and all(len(row) == 18 for row in rows), "18 x 18"
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), colours[ch] + (255,))
    return img


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    tipsy = texkit.finish(draw(TIPSY, TIPSY_COLOURS), 811, keep=(TIPSY_COLOURS["O"], TIPSY_COLOURS["h"]), **texkit.ITEM)
    tipsy.save(OUT / "tipsy.png")
    warmth = texkit.finish(draw(WARMTH, WARMTH_COLOURS), 812, keep=(WARMTH_COLOURS["O"], WARMTH_COLOURS["s"]), **texkit.ITEM)
    # the steam half see-through, after the shading (which keeps it as it is)
    steam = WARMTH_COLOURS["s"]
    for y in range(18):
        for x in range(18):
            if warmth.getpixel((x, y))[:3] == steam:
                warmth.putpixel((x, y), steam + (190,))
    warmth.save(OUT / "warmth.png")
    keep = tuple(LINED_STOMACH_COLOURS[k] for k in "Oe")
    texkit.finish(draw(LINED_STOMACH, LINED_STOMACH_COLOURS), 813, keep=keep, **texkit.ITEM).save(OUT / "lined_stomach.png")
    print("wrote tipsy.png, warmth.png and lined_stomach.png")


if __name__ == "__main__":
    main()
