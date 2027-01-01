"""Textures of bottling (tools/models/gen_bottles.py uses them): the corks and the crown caps in the Bottler's magazine, seen from above in
their trough - corks lying side by side, two pixels each, and caps standing on edge one behind the other. The bottles are painted
(tools/models/paint.py), their labels gen_kit_textures.py's, their icons gen_item_icons.py's.
Run from the mod root:  python tools/textures/gen_bottle_textures.py
"""
from pathlib import Path

from PIL import Image

BLOCK = Path(__file__).resolve().parents[2] / "src/main/resources/assets/nookcask/textures/block"
CORK = dict(zip("0123", ("8f6135", "b98a57", "d3a672", "ebca9c")))
CAP = dict(zip("0123r", ("6d4c18", "a87f2f", "cca548", "f0d78c", "a53038")))


def tiled(rows, palette):
    """A small picture over and over."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        row = rows[y % len(rows)]
        for x in range(16):
            c = palette[row[x % len(row)]]
            img.putpixel((x, y), (int(c[:2], 16), int(c[2:4], 16), int(c[4:], 16), 255))
    return img


TEXTURES = {
    "cork": (["3323", "1011", "3233", "0110", "2333", "1101", "3332", "1010"], CORK),
    "crown_cap": (["2322", "0r00", "3222", "00r0", "2232", "r000", "2223", "000r"], CAP),
}


def main():
    for name, (rows, palette) in TEXTURES.items():
        tiled(rows, palette).save(BLOCK / f"{name}.png")
    print(f"wrote {len(TEXTURES)} bottling textures")


if __name__ == "__main__":
    main()
