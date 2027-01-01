"""Textures of the add-on's own for the café's machines (tools/models/gen_cafe.py uses them beside vanilla's oak and
iron and the winery's brushed steel, referenced by name), and the icons of the two powders. Drawn
flat - a few colours, clear shapes - then shaded by Nookworks' texkit by material, as its own are; the icons placed
pixel by pixel and ringed in two fixed colours, a dark shade of the thing's own colour and a step lighter (the rings
were near black at first, value 3 to 30; vanilla edges cocoa beans, wheat and sweet berries at about 40 to 70).
Original work, deterministic. Run from the mod root:  python tools/textures/gen_cafe_textures.py [--sheet OUT.png]

Blocks:
- cast_iron: the axles' iron; machine_lamp, machine_lamp_lit: the espresso machine's lamp.
  The machines themselves are painted (tools/models/paint.py), what is heaped in them is gen_machine_textures.py's.
Items: ground_coffee and cocoa_powder; the others, gen_item_icons.py.
"""
import random
import re
import sys
from pathlib import Path

from PIL import Image

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))

import texkit  # noqa: E402

BLOCK = MOD / "src/main/resources/assets/nookcask/textures/block"
ITEM = MOD / "src/main/resources/assets/nookcask/textures/item"


def canvas(colour=(0, 0, 0)):
    return Image.new("RGBA", (16, 16), tuple(colour) + (255,))


def put(img, x, y, colour):
    if 0 <= x < 16 and 0 <= y < 16:
        img.putpixel((x, y), tuple(colour[:3]) + (255,))


# ---- metals ----


def cast_iron():
    """Cast iron, blacked: a dark grey with the soft mottle of a casting."""
    rng = random.Random(86)
    img = canvas()
    for y in range(16):
        for x in range(16):
            r = rng.random()
            img.putpixel((x, y), ((62, 62, 66) if r < 0.55 else (54, 54, 59) if r < 0.85 else (72, 71, 74)) + (255,))
    return texkit.shade(img, 86, material="stone", tile=True, strength=0.5)


def machine_lamp(colour, glow):
    """A pilot lamp: a round of coloured glass, its light upper left."""
    img = canvas(colour)
    for y in range(16):
        for x in range(16):
            if x % 2 == 0 and y % 2 == 0:
                put(img, x, y, glow)
    return img




# ---- the icons ----

def ring2(img, lit, dark):
    """A ring of two fixed colours round the shape: {@code dark}, a dark shade of the thing's own colour, below and
    right of it, {@code lit}, a step lighter, above and left."""
    src = img.load()
    out = img.copy()
    o = out.load()

    def solid(x, y):
        return 0 <= x < 16 and 0 <= y < 16 and src[x, y][3] == 255

    for y in range(16):
        for x in range(16):
            if src[x, y][3]:
                continue
            after = solid(x, y + 1) or solid(x + 1, y)
            before = solid(x, y - 1) or solid(x - 1, y)
            if after or before:
                o[x, y] = tuple(lit if after and not before else dark) + (255,)
    return out


def from_rows(rows, pal):
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    img = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch not in ". ":
                img.putpixel((x, y), tuple(pal[ch]) + (255,))
    return img



# a heap of powder: a cone on the ground, lit from the upper left, three grains rolled off it
HEAP = ["................",
        "................",
        "................",
        "................",
        ".......H4.......",
        "......5H43......",
        ".....455432.....",
        "....45H45332....",
        "....54534231....",
        "...4535432321...",
        "...3443242211...",
        "...2323321211...",
        "....12212111....",
        "................",
        "................",
        "................"]


def powder(pal, lit, dark, flecks=()):
    img = from_rows(HEAP, pal)
    for x, y, c in flecks:
        put(img, x, y, c)
    img = ring2(img, lit, dark)
    for x, y, k in ((14, 11, "2"), (14, 13, "1"), (1, 12, "2")):
        put(img, x, y, pal[k])
    return img


def ground_coffee():
    pal = {"1": (40, 22, 12), "2": (62, 36, 20), "3": (86, 52, 30), "4": (110, 70, 42), "5": (136, 92, 58), "H": (176, 130, 90)}
    return powder(pal, (56, 31, 17), (36, 19, 10), ((8, 9, (30, 16, 8)), (5, 10, (154, 108, 70)), (10, 8, (30, 16, 8))))


def cocoa_powder():
    pal = {"1": (70, 34, 24), "2": (98, 52, 36), "3": (124, 70, 50), "4": (150, 92, 66), "5": (174, 116, 86), "H": (210, 160, 126)}
    return powder(pal, (78, 40, 28), (48, 23, 16), ((8, 9, (86, 44, 30)), (6, 11, (86, 44, 30)), (10, 10, (192, 138, 104))))


def all_textures():
    return {
        ("block", "cast_iron"): cast_iron(),
        ("block", "machine_lamp"): machine_lamp((84, 52, 24), (112, 74, 38)),
        ("block", "machine_lamp_lit"): machine_lamp((255, 176, 64), (255, 226, 150)),
        ("item", "ground_coffee"): ground_coffee(),
        ("item", "cocoa_powder"): cocoa_powder(),
    }


def sheet(textures, out, vanilla=()):
    """Every texture at 8x, then the icons in slots at 1-3x beside {@code vanilla} ones (16x16 images) for size."""
    items = list(textures.items())
    w = 16 * 8 + 8
    blocks = [(k, t) for k, t in items if k[0] == "block"]
    icons = [(k, t) for k, t in items if k[0] == "item"]
    cols = max(len(blocks), len(icons))
    rows_h = 136 * 2 + 3 * 16 * 4 + 40
    img = Image.new("RGBA", (w * min(cols, 11), rows_h + 136 * ((len(blocks) - 1) // 11)), (139, 139, 139, 255))
    for i, (_, tex) in enumerate(blocks):
        big = tex.resize((128, 128), Image.NEAREST)
        img.paste(big, ((i % 11) * w, (i // 11) * 136), big)
    top = 136 * ((len(blocks) + 10) // 11)
    for i, (_, tex) in enumerate(icons):
        big = tex.resize((128, 128), Image.NEAREST)
        img.paste(big, (i * w, top), big)
    # slots: ours and vanilla's at 1x, 2x, 3x
    y = top + 136
    row = [t for _, t in icons] + list(vanilla)
    for s in (1, 2, 3):
        x = 4
        for tex in row:
            slot = Image.new("RGBA", (18 * s, 18 * s), (139, 139, 139, 255))
            for px in range(18 * s):
                for py in range(18 * s):
                    if px < s or py < s:
                        slot.putpixel((px, py), (55, 55, 55, 255))
                    elif px >= 17 * s or py >= 17 * s:
                        slot.putpixel((px, py), (255, 255, 255, 255))
            small = tex.resize((16 * s, 16 * s), Image.NEAREST)
            slot.paste(small, (s, s), small)
            if x + 18 * s < img.width:
                img.paste(slot, (x, y))
            x += 18 * s + 2
        y += 18 * s + 6
    img.save(out)


def main():
    BLOCK.mkdir(parents=True, exist_ok=True)
    ITEM.mkdir(parents=True, exist_ok=True)
    textures = all_textures()
    for (kind, name), tex in textures.items():
        tex.save((BLOCK if kind == "block" else ITEM) / f"{name}.png")
    if "--sheet" in sys.argv:
        vanilla = []
        neo = re.search(r"^neo_version=(\S+)", (MOD / "gradle.properties").read_text(encoding="utf-8"), re.M)[1]
        jar = MOD / f"build/moddev/artifacts/minecraft-patched-{neo}.jar"
        if jar.exists():  # read for the sheet only, never written out
            import io
            import zipfile
            with zipfile.ZipFile(jar) as z:
                for name in ("cocoa_beans", "wheat_seeds", "sugar", "gunpowder", "glowstone_dust", "redstone", "melon_seeds",
                             "nether_wart", "dried_kelp"):
                    try:
                        vanilla.append(Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/item/{name}.png"))).convert("RGBA"))
                    except KeyError:
                        pass
        sheet(textures, sys.argv[sys.argv.index("--sheet") + 1], vanilla)
    print(f"wrote {len(textures)} cafe textures")


if __name__ == "__main__":
    main()
