"""The winery's and brewery's machines (dev.nookcask.registry.DrinkMachines): block models facing north, in whole and
half pixels, put together of kit.py's solids; blockstates turning them to face the player who set them down; item models (a tall machine's
both halves, a cranked machine with its handle on).

Textures: the kit's materials (tools/textures/gen_kit_textures.py), what is in the machines
(gen_machine_textures.py), and Nookworks' black iron by name.
The moving parts - a crank, its axle when a Nookworks Motor drives it - are models of their own, turned by the renderer
(dev.nookcask.client.MachineClient), as Nookworks' hand machines' are. Run from the mod root:
python tools/models/gen_machines.py
"""
import copy
import json
import sys
from pathlib import Path

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))

sys.path.insert(0, str(Path(__file__).resolve().parent))

import paint  # noqa: E402
from kit import Kit, heap, side_crank  # noqa: E402
from ports import PORTS  # noqa: E402


def _wrap(a, b):
    """A uv span moved by whole tiles into 0..16 (a part reaching past the block, a crank's handle, still takes its
    texture from inside its own sprite, not the next one in the atlas)."""
    lo, hi = min(a, b), max(a, b)
    shift = 0.0
    while lo + shift < 0:
        shift += 16
    while hi + shift > 16:
        shift -= 16
    return round(a + shift, 3), round(b + shift, 3)


def box(frm, to, tex, top=None, bottom=None, sides=None, cut=None, **per_face):
    """An element with every face on #tex (or #top, #bottom, #sides, #cut for east and west, or a face named), its uv
    vanilla's own for its place, written out and kept inside the sprite."""
    x0, y0, z0 = frm
    x1, y1, z1 = to
    uv = {"down": (x0, 16 - z1, x1, 16 - z0), "up": (x0, z0, x1, z1), "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0),
          "south": (x0, 16 - y1, x1, 16 - y0), "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0)}
    faces = {}
    for f, (u0, v0, u1, v1) in uv.items():
        name = per_face.get(f) or (top if f == "up" and top else bottom if f == "down" and bottom else
                                   cut if f in ("east", "west") and cut else sides if f not in ("up", "down") and sides else tex)
        u0, u1 = _wrap(u0, u1)
        v0, v1 = _wrap(v0, v1)
        faces[f] = {"uv": [u0, v0, u1, v1], "texture": "#" + name}
    return {"from": [round(v, 3) for v in frm], "to": [round(v, 3) for v in to], "faces": faces}

ASSETS = MOD / "src/main/resources/assets/nookcask"

IRON = "nookworks:block/black_iron"  # Nookworks' black iron, as its hand machines' frames and axles
COAL = "nookcask:block/charcoal_bed"  # the charcoal bed behind the filter's window


def t(name):
    return "nookcask:block/" + name





def model(textures, elements, render=None, ambient=True):
    m = {"parent": "minecraft:block/block", "textures": dict(textures, particle=list(textures.values())[0]), "elements": elements}
    if render:
        m["render_type"] = render
    if not ambient:
        m["ambientocclusion"] = False
    return m


def shifted(elements, dy):
    out = copy.deepcopy(elements)
    for e in out:
        e["from"][1] += dy
        e["to"][1] += dy
        if "rotation" in e:
            e["rotation"]["origin"][1] += dy
    return out


# ---- shapes in Nookworks' hand ----
# The user, 2026-12-09: the machines were too finely made (fifty to a hundred boxes, rounds in half-pixel steps); they
# are to be squarer and sit with Nookworks' Rice Polisher and Noodle Maker - a few chunky parts each, whole pixels, a
# round thing an octagon of three boxes, vanilla's and Nookworks' textures where they fit.

def octa(x0, y0, z0, x1, y1, z1, c, tex, **faces):
    """
    A round thing as Minecraft draws one: a square with its corners cut {@code c} pixels, of three boxes that do not
    overlap (the middle the whole depth, a cheek either side), the faces hidden inside them left out.
    """
    mid = box([x0 + c, y0, z0], [x1 - c, y1, z1], tex, **faces)
    west = box([x0, y0, z0 + c], [x0 + c, y1, z1 - c], tex, **faces)
    east = box([x1 - c, y0, z0 + c], [x1, y1, z1 - c], tex, **faces)
    del west["faces"]["east"], east["faces"]["west"]
    return [mid, west, east]




def drive_axle(inset):
    """
    Where a Nookworks Motor, a Drive Wheel's shaft or Tec's Shaft meets a machine from a side: Nookworks' own axle (its
    Rice Polisher's), three pixels square on the block's middle line as the motor's shaft is, from the block's edge to
    the machine's face {@code inset} pixels in, with a cross-shaped flange against the face - so the two shafts meet
    end to end (the user, 2026-12-09: the joints to look natural).
    """
    return [box([6.5, 6.5, 0], [9.5, 9.5, inset], "iron"), box([6.5, 5.5, inset - 0.5], [9.5, 10.5, inset], "iron"),
            box([5.5, 6.5, inset - 0.5], [6.5, 9.5, inset], "iron"), box([9.5, 6.5, inset - 0.5], [10.5, 9.5, inset], "iron")]


# ---- the winery ----
# The looks since 2026-12-21: the second set the user picked from, with their notes (DECISIONS.md), built of kit.py's solids.

def crusher():
    """
    The Crusher-Destemmer: a green enamelled casting on braced iron legs under a wide steel hopper; the two ribbed rollers in
    its throat are a part of their own, turned against each other by the handle, and the grapes over them are there
    while there are grapes. The must comes out of a chute under the front, the stems at the back. The rollers turn on a
    shaft across it (x): the handle is on the east side, and a drive meets it from the east or the west only.
    """
    sheet = "crusher_destemmer"
    k = Kit().legs(2, 2, 0, 5, "iron")
    for z in (2.5, 12.5):
        k.box(4, 1.5, z, 12, 2.5, z + 1, "iron")
    k.sq(8, 5, 8, 13, 1, "jade").sq(8, 6, 8, 12, 3, "jade").sq(8, 9, 8, 13, 1, "iron")
    k.hoop(8, 10, 8, 12, 2, "plate").hoop(8, 12, 8, 14, 3, "plate", 2).hoop(8, 15, 8, 16, 1, "iron", 2)
    k.box(5, 4, 0, 11, 7, 3, "steel").cut(6, 5, 0, 10, 8, 3).box(5, 4, 14, 11, 7, 16, "steel", south="black")
    for i in (3, 11.5):
        k.box(i, 7, 1.5, i + 1.5, 8, 2, "brass")
    k.draw("west", 5, 8, ["bbbbbb", "bkbkkb"], {"b": "brass 5", "k": "brass 1"}, 2)  # the maker's plate
    for side in ("north", "south", "east", "west"):
        k.bolts(side, 14, (2, 13), light=1)
    roller = Kit().box(3, 11, 6, 13, 13, 10, "roller").box(3.25, 10, 7, 12.75, 14, 9, "roller")
    return k.model(sheet=sheet), side_crank(14, sheet), model({"iron": IRON}, drive_axle(2)), roller.model(sheet=sheet)


def press():
    """
    The Basket Press: a square tray of green cast iron with its spout (the user, 2026-12-21: 「受け皿を普通に四角くすればいい」), a round basket of oak slats in two iron hoops
    clasped in brass, open gaps between the slats, so what is in it shows; the threaded screw up through its middle, and
    the pressing plate and its blocks on it, a part of their own that comes down on the fruit as the press is worked; the
    ratchet bar on top. The screw stands upright, so a drive meets it from above, as Nookworks' Hand Quern's spindle is
    met (the user, 2026-10-10: a drive from the side met nothing): then the bar is off and the shaft comes down onto the
    ratchet's head.
    """
    sheet = "basket_press"
    k = Kit().legs(2, 2, 0, 1, "iron", 3).sq(8, 1, 8, 16, 2, "jade")
    k.cut(1, 2, 1, 15, 3, 15)  # the tray's floor, where the juice pools
    k.box(6, 1, -1, 10, 3, 1, "jade").cut(7, 2, -1, 9, 3, 1)  # the spout, open to the tray
    for x in (3, 12):
        for z in (3, 12):
            k.box(x, 3, z, x + 1, 12, z + 1, "slat", up="end")
    for i in (4, 7, 10):  # the slats, a gap between each two
        for j in (2, 13):
            k.box(i, 3, j, i + 2, 12, j + 1, "slat", up="end").box(j, 3, i, j + 1, 12, i + 2, "slat", up="end")
    for y in (4, 9.5):
        for x0, z0, x1, z1 in ((3.5, 1.5, 12.5, 2), (3.5, 14, 12.5, 14.5), (1.5, 3.5, 2, 12.5), (14, 3.5, 14.5, 12.5)):
            k.box(x0, y, z0, x1, y + 1, z1, "iron")
        for x in (2, 12.5):
            for z in (2, 12.5):
                k.box(x, y, z, x + 1.5, y + 1, z + 1.5, "iron")
        k.box(7, y - 0.25, 1, 9, y + 1.25, 1.5, "brass")
    k.box(7, 2, 7, 9, 13, 9, "thread")
    plate = Kit().octa(8, 11, 8, 9, 1, "oak", 1.5).box(4.5, 12, 6, 11.5, 13, 10, "beam_h").box(6, 12, 5, 10, 13.25, 11, "jade").cut(7, 11, 7, 9, 14, 9)
    head = lambda: Kit().box(5.5, 13, 5.5, 10.5, 14, 10.5, "iron").box(6, 14, 6, 10, 15, 10, "brass")
    crank = head().box(2, 14, 7.25, 14, 15, 8.75, "steel").box(6, 14, 6, 10, 15.25, 10, "brass")
    crank.box(0, 13.5, 6.75, 3, 15.5, 9.25, "dark").box(13, 13.5, 6.75, 16, 15.5, 9.25, "dark")
    down = Kit().box(6.5, 15, 6.5, 9.5, 16, 9.5, IRON)  # the drive's shaft from above onto the head
    return k.model(sheet=sheet), crank.model(sheet=sheet), head().model(sheet=sheet), down.model(), plate.model(sheet=sheet)


def tank():
    """
    The Fermentation Tank, two blocks tall: a round steel tank on four legs, a sight glass up its front through both
    blocks and beside it a round gauge, its needle a part of its own, both by how much is in it; a manhole on either side; low in
    its front a bay with a tap over a drip plate, where a glass is set and poured (CupStand's place: gen_cafe's numbers), its
    lever - a part of its own - pressed down while it runs, and on its crown the airlock, whose cap - a part of its own - hops as the must works. (The user, 2026-12-21: 「ちゃんと見た目通りの機能を提供して欲しい」.)
    """
    sheet = "fermentation_tank"
    k = Kit().legs(2, 2, 0, 5, "steel").octa(8, 3, 8, 11, 2, "steel", 2).octa(8, 5, 8, 14, 23, "silver", 2, up="plate")
    for y in (5, 15, 27):
        k.octa(8, y, 8, 15, 1, "steel", 2)
    k.octa(8, 28, 8, 12, 1, "silver", 2, up="plate").octa(8, 29, 8, 8, 1, "steel").sq(8, 30, 8, 3, 1, "brass")
    for x in (14.95, 0.5):  # the manholes, their bars across
        k.box(x, 19, 6, x + 0.55, 26, 10, "steel").box(x, 20, 5, x + 0.55, 25, 11, "steel")
    k.box(15.5, 22, 5.5, 16, 23, 10.5, "iron").box(0, 22, 5.5, 0.5, 23, 10.5, "iron")
    # the bay, lined, and in it the tap: its pipe out of the back, the spout over the glass, the lever to the front
    k.box(3, 3, 0.5, 13, 11, 8, "steel").cut(4, 3, 0, 12, 10, 7)
    k.box(3, 0, 0, 13, 1, 8, "iron", up="drain")
    k.box(7, 8.5, 4, 9, 9.5, 7, "bronze").box(7, 8, 2, 9, 10, 4, "brass", down="black")
    k.window(9, 11, 13, 24, 1, "iron")
    for y in range(13, 23, 2):  # its marks
        k.box(12.25, y, -0.1, 12.75, y + 0.5, 0, "ivory")
    k.gauge(3, 17, 0, 1.5)
    needle = Kit().box(5.25, 19.25, -0.3, 5.75, 21.25, -0.1, "wax")
    cap = Kit().sq(8, 31, 8, 2, 1, "gold")
    lever = Kit().box(7.5, 9, 0, 8.5, 10, 2, "dark")
    return (*k.halves(sheet=sheet), needle.model(), cap.model(sheet=sheet), lever.model(sheet=sheet))


def cask():
    """
    The Oak Cask, lying on its cradle: staves along it swelling to its middle, its heads sunk a pixel inside their ends
    with a bar across their boards, as a wine cask has, four thin black hoops, the bung on top. It has no tap: it is filled and emptied by its
    bung and by pipes, as a cask that ages is.
    """
    k = Kit()
    for z in (3, 11):
        k.box(1, 0, z, 15, 2, z + 2, "dark").box(1, 2, z, 3, 4, z + 2, "dark").box(13, 2, z, 15, 4, z + 2, "dark")
    k.cask("cask", "head", ((0, 16, 6.5), (2, 14, 7), (5, 11, 7.5)), ((1, 6.75), (4, 7.25)))
    for z in (0.5, 15):
        k.box(3.5, 7, z, 12.5, 9, z + 0.5, "beam_h")
    k.sq(8, 15.25, 8, 2, 0.75, "cork")
    return k.model(particle="staves", sheet="oak_cask")


# ---- the brewery ----

def kiln(fire):
    """
    The Malt Kiln: a timbered kiln on an iron foot, strapped with iron, the grain spread to dry in the copper-rimmed tray on top (a part of
    its own, there while there is grain), its fire behind the door in front - burning while it works, embers when not.
    """
    k = Kit().sq(8, 0, 8, 16, 2, "iron").sq(8, 2, 8, 14, 8, "staves").sq(8, 10, 8, 16, 1, "iron")
    for x in (1, 14):
        for z in (1, 14):
            k.box(x, 2, z, x + 1, 10, z + 1, "iron")
    for x in (0.5, 15):
        k.box(x, 5.5, 1, x + 0.5, 6.5, 15, "iron")
    k.box(1, 5.5, 15, 15, 6.5, 15.5, "iron")
    for side in ("east", "west", "south"):
        k.bolts(side, 7, (3, 7, 12), light=2)
    for side in ("north", "south", "east", "west"):
        k.bolts(side, 11, (1, 5, 10, 14), light=2)
    k.hoop(8, 11, 8, 14, 3, "copper", up="lid").box(2, 10, 2, 14, 11, 14, "iron", up="mesh")
    k.box(4, 2, 0, 12, 9, 1.5, "iron").cut(5, 4, 0, 11, 8, 0.75)
    k.box(5, 4, 0.75, 11, 8, 1.5, "coal", north="fire" if fire else "embers", glow=13 if fire else 0)
    k.box(5, 2.5, -0.5, 11, 3.5, 0, "steel").box(11, 5.5, -0.5, 11.5, 7, 0, "brass")
    return k.model(sheet="malt_kiln")


# the kettle and the still are square, in whole pixels, stepped in as a block game's roofs are (the user, 2026-12-21:
# 「もう少し四角寄りのマイクラらしい見た目にした方がいいと思う」)

def kettle():
    """The Brew Kettle: a square copper kettle on four iron feet, a brass band round it, as high as a pipe's
    mouth beside it; its lid a step with the vapour stack up from it; a brass-framed sight glass in its front, an iron grip on either side."""
    k = Kit().legs(1, 1, 0, 2, "iron").sq(8, 1, 8, 12, 1, "iron").sq(8, 2, 8, 14, 10, "copper", up="lid").sq(8, 2, 8, 14, 1, "bronze")
    k.sq(8, 10, 8, 15, 1, "brass").sq(8, 12, 8, 10, 1, "copper", up="lid")
    k.sq(8, 13, 8, 4, 2, "copper").sq(8, 13, 8, 6, 1, "brass").sq(8, 15, 8, 6, 1, "copper", up="lid")
    k.window(4, 3, 12, 10, 1, "brass")
    for x in (0, 15):  # the grips
        k.box(x, 6, 5, x + 1, 7, 11, "iron")
    for side in ("east", "west", "south"):
        k.bolts(side, 9, (2, 5, 8, 11, 13), 15 if side != "west" else 1, light=1)
    return k.model(sheet="brew_kettle")


def still():
    """The Pot Still, two blocks tall: a square copper pot on an iron foot, a brass-framed glass in its front onto what it
    boils; its shoulders stepped in to a straight neck, the arm out of its head to the condenser at its side, whose worm
    runs back down into the pot."""
    k = Kit().sq(8, 0, 8, 12, 2, "iron").sq(8, 2, 8, 14, 1, "bronze").sq(8, 3, 8, 14, 9, "copper", up="lid").sq(8, 10, 8, 15, 1, "brass")
    k.sq(8, 12, 8, 10, 2, "copper", up="lid").sq(8, 14, 8, 8, 2, "copper", up="lid").sq(8, 16, 8, 6, 2, "copper", up="lid")
    k.sq(8, 18, 8, 4, 9, "copper").sq(8, 18, 8, 6, 1, "brass").sq(8, 25, 8, 6, 1, "brass").sq(8, 26, 8, 6, 4, "copper", up="lid").sq(8, 30, 8, 4, 1, "copper", up="lid")
    k.box(11, 27, 7, 15, 29, 9, "copper", up="lid").box(13, 26, 7, 15, 27, 9, "copper")  # the arm
    k.sq(14, 16, 8, 4, 10, "steel").sq(14, 15, 8, 4, 1, "bronze").sq(14, 20, 8, 4, 1, "bronze").sq(14, 25, 8, 4, 1, "bronze")
    k.box(13, 12, 7, 15, 15, 9, "copper")
    k.window(4, 3, 12, 10, 1, "brass")
    for side in ("east", "west", "south"):
        k.bolts(side, 9, (2, 5, 8, 11, 13), 15 if side != "west" else 1, light=1)
    return k.halves(sheet="pot_still")


def charcoal_filter():
    """The Charcoal Filter: a square steel column between iron posts, brass at its foot and shoulder, a deep window onto
    its bed - gauze above and below, and between them the charcoal, a part of its own, as high as there is charcoal left -
    and a funnel on top."""
    k = Kit().octa(8, 0, 8, 14, 1, "iron").sq(8, 1, 8, 12, 1, "brass").sq(8, 2, 8, 10, 11, "steel")
    for x in (2.5, 11.5):
        for z in (2.5, 11.5):
            k.box(x, 2, z, x + 2, 13, z + 2, "iron")
    k.window(4.5, 2.5, 11.5, 12.5, 3, "brass", deep=3, back="steel")
    for y in (3.5, 10.75):
        k.box(5.5, y, 3, 10.5, y + 0.75, 5, "mesh")
    k.sq(8, 13, 8, 12, 1, "brass").octa(8, 14, 8, 10, 1, "plate").octa(8, 15, 8, 6, 1, "iron").cut(6.5, 15, 6.5, 9.5, 16, 9.5)
    k.box(6.5, 14.5, 6.5, 9.5, 15, 9.5, "black")
    return k.model(sheet="charcoal_filter")


def fire_stand():
    """
    What is heated stands on over a campfire (the user, 2026-12-25): the stand Nookworks' Grill is astride one, in its own
    textures and a pixel lower - the grate the top of the campfire's block, the four legs down its corners to the ground.
    Drawn by the renderer of what stands there (client/FireStand).
    """
    sides = ("north", "east", "south", "west")
    elements = [{"from": [0, -1, 0], "to": [16, 0, 16],
                 "faces": {**{side: {"texture": "#iron", "uv": [0, 0, 16, 1]} for side in sides},
                           **{side: {"texture": "#grate", "uv": [0, 0, 16, 16]} for side in ("up", "down")}}}]
    for x in (0, 15):
        for z in (0, 15):
            elements.append({"from": [x, -16, z], "to": [x + 1, -1, z + 1],
                             "faces": {**{side: {"texture": "#iron", "uv": [0, 1, 1, 16]} for side in sides},
                                       "down": {"texture": "#iron", "uv": [0, 0, 1, 1]}}})
    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": False,
            "textures": {"particle": "nookworks:block/black_iron", "iron": "nookworks:block/black_iron",
                         "grate": "nookworks:block/grill_grate"}, "elements": elements}


# ---- writing ----

def write(path, data):
    """Written once all is painted (paint.flush, at the end of a generator's main)."""
    paint.later(path, data)


FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


HORIZONTAL = ("north", "east", "south", "west")


def turned(side, facing):
    """The world side a model's side (drawn facing north) is on when the block faces {@code facing}."""
    if side in ("up", "down"):
        return side
    return HORIZONTAL[(HORIZONTAL.index(side) + HORIZONTAL.index(facing)) % 4]


def port_models(name):
    """The necks a joined pipe meets the machine by (ports.py), each a model of its own; those of older names go."""
    made = {}
    for side, k in PORTS.get(name, {}).items():
        made[side] = f"{name}_port_{side}"
        write(ASSETS / f"models/block/{made[side]}.json", k.model(sheet=name.removesuffix("_lower").removesuffix("_upper")))
    for old in (ASSETS / "models/block").glob(f"{name}_port_*.json"):
        if old.stem not in made.values():
            old.unlink()
    return made


def blockstate(name, tall=False, lit=False, parts=()):
    """
    A machine's blockstate, as parts (multipart): its model turned to face as it was set down (by its half, a tall
    one's; lit while it works, a samovar's), its pipes' ports (ports.py, by half) on the sides a pipe is joined at, and
    {@code parts}: more, each (condition, model) turned with it; "clear" in a condition names a side (facing north) no pipe is at.
    """
    out = []
    halves = ("lower", "upper") if tall else (None,)
    ports = {half: port_models(name + (f"_{half}" if half else "")) for half in halves}
    for facing, y in FACING_Y.items():
        for half in halves:
            for running in (("false", "true") if lit else (None,)):
                when = {"facing": facing}
                if half:
                    when["half"] = half
                if running:
                    when["running"] = running
                base = f"nookcask:block/{name}" + (f"_{half}" if half else "") + ("_lit" if running == "true" else "")
                out.append({"when": when, "apply": dict({"model": base}, **({"y": y} if y else {}))})
            for side, model_name in ports[half].items():
                when = {"facing": facing, f"port_{turned(side, facing)}": "true"}
                if half:
                    when["half"] = half
                out.append({"when": when, "apply": dict({"model": f"nookcask:block/{model_name}"}, **({"y": y} if y else {}))})
        for condition, part in parts:
            when = {k: v for k, v in condition.items() if k != "clear"}
            if "clear" in condition:
                when[f"port_{turned(condition['clear'], facing)}"] = "false"
            out.append({"when": dict(when, facing=facing), "apply": dict({"model": part}, **({"y": y} if y else {}))})
    write(ASSETS / f"blockstates/{name}.json", {"multipart": out})


TALL_DISPLAY = {"gui": {"rotation": [30, 225, 0], "translation": [0, -3.6, 0], "scale": [0.45, 0.45, 0.45]},
                "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
                "fixed": {"rotation": [0, 0, 0], "translation": [0, -4, 0], "scale": [0.38, 0.38, 0.38]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.25, 0.25, 0.25]},
                "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
                "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]}}


def item(name, item_model=None):
    if item_model is not None:
        write(ASSETS / f"models/item/{name}.json", item_model)
        ref = f"nookcask:item/{name}"
    else:
        ref = f"nookcask:block/{name}"
    write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": ref}})


def joined(base, *parts):
    """One model of a block model and its moving parts (an item shows the handle on)."""
    out = copy.deepcopy(base)
    for part in parts:
        n = len(out["textures"])
        rename = {}
        for key, value in part["textures"].items():
            if key == "particle":
                continue
            new = key if out["textures"].get(key) in (None, value) else f"{key}{n}"
            out["textures"][new] = value
            rename["#" + key] = "#" + new
        for e in copy.deepcopy(part["elements"]):
            for face in e["faces"].values():
                face["texture"] = rename.get(face["texture"], face["texture"])
            out["elements"].append(e)
    return out


def main():
    models = ASSETS / "models/block"
    c, c_crank, c_axle, roller = crusher()
    write(models / "crusher_destemmer.json", c)
    write(models / "crusher_destemmer_crank.json", c_crank)
    write(models / "crusher_destemmer_axle.json", c_axle)
    # drawn for a handle where a pipe stands in its way (client/MachineRenderer): nothing
    write(models / "no_crank.json", {"textures": {"particle": "nookcask:block/kit/iron"}, "elements": []})
    write(models / "crusher_destemmer_roller.json", roller)
    for kind in ("red", "white"):  # its hopper's grapes and the press's
        write(models / f"crusher_destemmer_{kind}.json", heap(3, 12, 3, 13, 14.5, 13, t(f"grapes_{kind}"),
                                                                  ((4, 4, 8, 7, 0.75), (8, 6, 12, 11, 0.5), (4, 8, 7, 12, 0.5), (9, 3.5, 12, 6, 0.25))))
        write(models / f"basket_press_{kind}.json", heap(3.55, 3, 3.55, 12.45, 11, 12.45, t(f"grapes_{kind}")))
    write(models / "basket_press_pomace.json", heap(3.55, 3, 3.55, 12.45, 11, 12.45, t("press_cake")))
    blockstate("crusher_destemmer")
    rollers = [copy.deepcopy(roller) for _ in range(2)]
    for part, dz in zip(rollers, (-2.5, 2.5)):
        for el in part["elements"]:
            el["from"][2] += dz
            el["to"][2] += dz
    item("crusher_destemmer", joined(c, c_crank, *rollers))

    p, p_crank, p_driven, p_axle_up, plate = press()
    write(models / "basket_press.json", p)
    write(models / "basket_press_crank.json", p_crank)
    write(models / "basket_press_crank_driven.json", p_driven)
    write(models / "basket_press_axle_up.json", p_axle_up)
    write(models / "basket_press_plate.json", plate)
    (models / "basket_press_axle.json").unlink(missing_ok=True)
    blockstate("basket_press")
    item("basket_press", joined(p, plate, p_crank))

    lower, upper, needle, cap, lever = tank()
    write(models / "fermentation_tank_needle.json", needle)
    write(models / "fermentation_tank_cap.json", cap)
    write(models / "fermentation_tank_lever.json", lever)
    write(models / "fermentation_tank_lower.json", lower)
    write(models / "fermentation_tank_upper.json", upper)
    blockstate("fermentation_tank", tall=True)
    both = copy.deepcopy(lower)
    both["elements"] += shifted(upper["elements"], 16) + needle["elements"] + cap["elements"] + lever["elements"]
    both["textures"] = {**upper["textures"], **needle["textures"], **cap["textures"], **lever["textures"], **both["textures"]}
    both["display"] = TALL_DISPLAY
    item("fermentation_tank", both)

    write(models / "oak_cask.json", cask())
    blockstate("oak_cask")
    item("oak_cask")

    write(models / "malt_kiln.json", kiln(False))
    write(models / "malt_kiln_lit.json", kiln(True))
    for kind in ("barley", "malt"):  # on its floor
        write(models / f"malt_kiln_{kind}.json", heap(2, 11, 2, 14, 12.5, 14, t(f"{kind}_grain"),
                                                             ((3, 3, 9, 7, 0.5), (8, 7, 13, 13, 0.5), (3, 9, 7, 12, 0.25), (9.5, 8.5, 12, 11.5, 0.75))))
    blockstate("malt_kiln", lit=True)
    item("malt_kiln")

    write(models / "brew_kettle.json", kettle())
    blockstate("brew_kettle")
    item("brew_kettle")

    s_lower, s_upper = still()
    write(models / "pot_still_lower.json", s_lower)
    write(models / "pot_still_upper.json", s_upper)
    blockstate("pot_still", tall=True)
    both = copy.deepcopy(s_lower)
    both["elements"] += shifted(s_upper["elements"], 16)
    both["textures"] = {**s_upper["textures"], **both["textures"]}
    both["display"] = TALL_DISPLAY
    item("pot_still", both)

    write(models / "charcoal_filter.json", charcoal_filter())
    bed = heap(5.5, 4.25, 2.9, 10.5, 10.75, 4.9, COAL)
    for side in ("north", "south"):  # its window stands half a pixel off the grid: the lumps whole all the same
        bed["elements"][0]["faces"][side]["uv"] = [5, 5, 10, 11.5]
    write(models / "charcoal_filter_bed.json", bed)
    blockstate("charcoal_filter")
    item("charcoal_filter")

    write(models / "fire_stand.json", fire_stand())

    # what the machines leave: flat items
    for name in ("malt", "malt_grist", "fermented_pomace", "pomace"):
        write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"nookcask:item/{name}"}})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:item/{name}"}})
    paint.flush()
    print("wrote the machines' models")


if __name__ == "__main__":
    main()
