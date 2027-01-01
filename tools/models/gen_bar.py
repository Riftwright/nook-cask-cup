"""The bar's furniture (dev.nookcask.registry.DrinkBar): models, blockstates, item definitions, loot tables, recipes
and tags, for every wood in WOODS. Each piece is a template model drawn once with texture variables - #planks (the
wood's planks), #top (its stripped log, a long plain grain: a counter's polished top), #brass (Nookworks' polished
brass), #iron (its black iron), #front (the counter's panelled front, the one texture drawn for each wood) - and each wood a child naming them. Boxes in
whole or half pixels, merged so no two faces lie on one another. Planks have a dark joint every fourth row (3, 7, 11, 15): an edge a pixel
high that fell on one was a black line, so every edge takes a board's light row (edge), and a board that stands upright has its grain
upright.

- Bar Counter (facing north = its customers to the north): a top two pixels thick over a moulding and a front two
  pixels back, two sunk panels painted on each (tools/textures/gen_wood_textures.py), and under it a toe space four pixels high and three deep, a
  thin brass foot rail in its mouth, flush with the front (the user, 2026-12-20, of a brass rail out in front: 「かっこ悪い。とって
  つけたみたい。つけるにしても、もう少し自然になじむ感じで」). Shapes as BarCounterBlock's: straight, outer corners (the front
  round two sides, the rail round the corner), inner corners (a notch two pixels square at the front corner).
- Bar Stool: a round seat on four legs, wooden rungs between them, one pair higher than the other, as chairs have.
- Stemware Rack (axis z): a board from y 15 to the ceiling, four black iron T-hangers under it at x 2, 6, 10 and 14, their
  lips at y 12 to 13, slots at x 4 and 12 for the glasses' stems; the lips turned down where a row ends.
- Back Bar Shelf (facing north, its back to the south): a back of upright boards in each tier (a smoked mirror up to
  2026-12-20: the user, 「背面に張ってあるガラスみたいなテクスチャがださい」), a floor, a middle shelf and a crown, side panels
  where it is not joined.
- Wine Rack (facing north): boards a pixel thick at 0, 5, 10 and 15 each way, the whole depth, open behind.

Run from the mod root:  python tools/models/gen_bar.py
"""
import json
import sys
from pathlib import Path

MOD = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "tools" / "textures"))

from gen_tableware import blob, disc  # noqa: E402  Nookworks' tableware geometry (round in half pixels)

ASSETS = MOD / "src/main/resources/assets/nookcask"
DATA = MOD / "src/main/resources/data"
# every wood of vanilla's and Nookworks' Dawnwood (DrinkBar.WOODS)
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "poplar", "crimson", "warped",
         "bamboo", "dawnwood"]
BRASS = "nookworks:block/trading_counter_brass"
FACINGS = {"north": 0, "east": 90, "south": 180, "west": 270}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((json.dumps(data, indent=2) + "\n").encode("utf-8"))


def merge_tag(path, values):
    """A tag file holding {@code values} and whatever it already held (as gen_data.merge_tag): vanilla's tags are shared
    with the other parts' generators, and none takes another's entries out."""
    old = json.loads(path.read_text(encoding="utf-8")).get("values", []) if path.exists() else []
    write(path, {"values": list(dict.fromkeys(old + list(values)))})


def r(v):
    return round(v, 4)


def uv_of(frm, to, face):
    """Vanilla's default uv for a face of a box, as the game works it out when a model gives none."""
    x1, y1, z1 = frm
    x2, y2, z2 = to
    return {"down": [x1, 16 - z2, x2, 16 - z1], "up": [x1, z1, x2, z2], "north": [16 - x2, 16 - y2, 16 - x1, 16 - y1],
            "south": [x1, 16 - y2, x2, 16 - y1], "west": [z1, 16 - y2, z2, 16 - y1], "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1]}[face]


def box(frm, to, tex, faces=None, grain=None, skip=()):
    """A box with every face on #tex (faces: a dict of face -> texture to differ), none of skip. grain: faces whose
    texture is turned a quarter, so a stripped log's grain runs along x (a counter's top, its front edge)."""
    out = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        if f in skip:
            continue
        t = (faces or {}).get(f, tex)
        face = {"texture": "#" + t}
        if grain and f in grain:
            u1, v1, u2, v2 = uv_of(frm, to, f)
            # the texture's own up and down (the grain) laid across the face
            face["uv"] = [r(v1), r(u1), r(v2), r(u2)]
            face["rotation"] = 90
        # a face on the block's edge is not drawn against a whole block beside it
        axis, edge = {"north": (2, 0), "south": (2, 16), "west": (0, 0), "east": (0, 16), "down": (1, 0), "up": (1, 16)}[f]
        if (frm if edge == 0 else to)[axis] == edge:
            face["cullface"] = f
        out[f] = face
    return {"from": [r(v) for v in frm], "to": [r(v) for v in to], "faces": out}


def model(textures, elements, parent="minecraft:block/block", translucent=False, extra=None):
    m = {"parent": parent, "textures": textures, "elements": elements}
    if translucent:
        m["render_type"] = "minecraft:translucent"
    if extra:
        m.update(extra)
    return m


def flip_x(elements):
    """The same boxes mirrored east to west (x to 16 - x): a right-hand shape from a left-hand one."""
    out = []
    for e in elements:
        frm, to = e["from"], e["to"]
        faces = {}
        for f, spec in e["faces"].items():
            g = {"east": "west", "west": "east"}.get(f, f)
            spec = dict(spec)
            if "cullface" in spec:
                spec["cullface"] = {"east": "west", "west": "east"}.get(spec["cullface"], spec["cullface"])
            if "uv" in spec and spec.get("rotation") == 90 and f in ("up", "down"):
                u1, v1, u2, v2 = spec["uv"]
                spec["uv"] = [u1, r(16 - v2), u2, r(16 - v1)]
            elif "uv" in spec and f in ("north", "south"):
                pass
            faces[g] = spec
        out.append({"from": [r(16 - to[0]), frm[1], frm[2]], "to": [r(16 - frm[0]), to[1], to[2]], "faces": faces})
    return out


# ---------------------------------------------------------------------------------------------------- the counter
TOP = 14            # the top's underside; the top is two pixels thick
FRONT = 2.0         # the painted front, set back under the top
KICK = 5.0          # the kick plate's front, at the back of the toe space, four pixels high
RAIL = (1.5, 2.5)   # the foot rail's bottom and top, in the mouth of the toe space
RAIL_IN = (2.0, 3.0)  # and how far in it lies: its face flush with the front's
# a front 14 pixels broad (an end, a corner): the picture less one column out of each panel, so its stiles stay whole
SPANS = {16: ((0, 16),), 14: ((0, 4), (5, 12), (13, 16)), 2: ((7, 9),)}
ACROSS = ("north", "south", "up", "down")  # a rail's faces whose grain is laid along it


# the rows of the brass's picture its faces show: it is a polished counter's top from its first row down, and a rail in the
# shade of a counter, lit as brightly as that, was a glowing line
BRASS_ROWS = {"up": 5, "down": 13, "north": 8, "south": 8, "east": 8, "west": 8}


def brass(frm, to, skip=()):
    """A rail, or what holds one: the brass's grain along it whichever way it runs."""
    e = box(frm, to, "brass", skip=skip)
    for name, face in e["faces"].items():
        u1, v1, u2, v2 = uv_of(frm, to, name)
        row = BRASS_ROWS[name]
        if name in ("up", "down") and to[2] - frm[2] > to[0] - frm[0]:
            face.update({"uv": [r(v1), row, r(v2), r(row + u2 - u1)], "rotation": 90})
        else:
            face["uv"] = [r(u1), row, r(u2), r(row + v2 - v1)]
    return e


def counter_top():
    return [box([0, TOP, 0], [16, 16, 16], "top", faces={"down": "planks"}, grain=("up", "north", "south", "east", "west"))]


def rail_x(x0, x1):
    return brass([x0, RAIL[0], RAIL_IN[0]], [x1, RAIL[1], RAIL_IN[1]])


def rail_z(z0, z1):
    return brass([16 - RAIL_IN[1], RAIL[0], z0], [16 - RAIL_IN[0], RAIL[1], z1])


def stay_north(x):
    """What holds the foot rail: a stay from it back to the kick plate, at x."""
    return brass([x - 0.5, RAIL[0], RAIL_IN[1]], [x + 0.5, RAIL[1], KICK], skip=("north", "south"))


def stay_east(z):
    return brass([16 - KICK, RAIL[0], z - 0.5], [16 - RAIL_IN[1], RAIL[1], z + 0.5], skip=("east", "west"))


def front(face, at, a, b, y0=4, y1=13):
    """The painted front (tools/textures/gen_wood_textures.py) on a plane: {@code at} its place, from a to b along it, the picture laid left
    to right as one before it sees it - never mirrored, or its light would turn."""
    out, left = [], 0
    for u0, u1 in SPANS[round(b - a)]:
        w = u1 - u0
        # seen from the north left is east, from the east left is south; from the west left is north
        lo, hi = (a + left, a + left + w) if face in ("west", "south") else (b - left - w, b - left)
        spec = {"texture": "#front", "uv": [u0, 16 - y1, u1, 16 - y0]}
        if face in ("west", "east") and at in (0, 16):
            spec["cullface"] = face
        frm, to = ([lo, y0, at], [hi, y1, at]) if face in ("north", "south") else ([at, y0, lo], [at, y1, hi])
        out.append({"from": [r(v) for v in frm], "to": [r(v) for v in to], "faces": {face: spec}})
        left += w
    return out


def strip(frm, to, faces, row):
    """A thin box whose named faces take one row of the front's picture, along it."""
    e = only(box(frm, to, "front"), faces)
    for f, spec in e["faces"].items():
        n = (to[0] - frm[0]) if f in ("north", "south", "up", "down") else (to[2] - frm[2])
        spec["uv"] = [0, row, r(n), row + r(to[1] - frm[1] if f not in ("up", "down") else 1)]
        if f in ("up", "down") and (to[2] - frm[2]) > (to[0] - frm[0]):
            spec["rotation"] = 90
    return e


def only(e, faces):
    e["faces"] = {f: spec for f, spec in e["faces"].items() if f in faces}
    return e


def counter_end(face):
    """A run's end: the panels on its side, one plank as its plinth, and the foot that closes the toe space."""
    at = 0 if face == "west" else 16
    e = front(face, at, FRONT, 16)
    x0, x1 = (0, 1) if face == "west" else (15, 16)
    e.append(box([x0, 0, FRONT], [x1, 4, KICK], "planks", skip=("south", "up")))
    e.append(strip([at, 13, FRONT], [at, 14, 16], (face,), 2))  # the end grain between the panels and the top, behind the moulding
    e.append({"from": [at, 0, KICK], "to": [at, 4, 16],
              "faces": {face: {"texture": "#planks", "uv": [KICK, 12, 16, 16] if face == "west" else [0, 12, 16 - KICK, 16], "cullface": face}}})
    return e


def body(x0, x1, z0, faces):
    """What stands behind the painted fronts: only the faces that are not painted (its back, its underside)."""
    return only(box([x0, 4, z0], [x1, 14, 16], "planks"), faces)


def kick(x0, x1, z0, faces):
    b = only(box([x0, 0, z0], [x1, 4, 16], "front"), faces)
    for f in ("south", "down"):
        if f in b["faces"]:
            b["faces"][f]["texture"] = "#planks"
    return b


def straight(end_left, end_right):
    """Facing north: its left is east (x 16), its right west (x 0). At a run's end the toe space is closed by a foot, the rail
    running into it."""
    e = counter_top() + front("north", FRONT, 0, 16) + [strip([0, 13, 1], [16, 14, 2], ("north", "down"), 2)]
    joined = [f for f, ended in (("west", end_right), ("east", end_left)) if not ended]
    e += [body(0, 16, FRONT, ("south", "down", *joined)), kick(0, 16, KICK, ("north", "south", "down", *joined))]
    e += [rail_x(1 if end_right else 0, 15 if end_left else 16), stay_north(8)]
    if end_right:
        e += counter_end("west") + [strip([0, 13, 1], [0, 14, 2], ("west",), 2)]
    if end_left:
        e += counter_end("east") + [strip([16, 13, 1], [16, 14, 2], ("east",), 2)]
    return e


def outer(side, free_end):
    """Its front round its front corner onto its {@code side} (left is east), to the counter behind it, the toe space and the
    foot rail round the corner."""
    left = side == "left"
    out, back = ("east", "west") if left else ("west", "east")
    x0, x1 = (0, 14) if left else (2, 16)
    e = counter_top() + front("north", FRONT, x0, x1) + front(out, 14 if left else 2, FRONT, 16)
    e.append(strip([0 if left else 1, 13, 1], [15 if left else 16, 14, 2], ("north", "down", out), 2))
    e.append(strip([14, 13, 2] if left else [1, 13, 2], [15, 14, 16] if left else [2, 14, 16], (out, "south", "down"), 2))
    joined = [] if free_end else [back]
    e.append(body(x0, x1, FRONT, ("south", "down", *joined)))
    e.append(kick(*((0, 11) if left else (5, 16)), KICK, ("north", "south", "down", out, *joined)))
    rail = [rail_x(1 if free_end else 0, 14), rail_z(3, 16), stay_north(7), stay_east(9)]
    e += rail if left else flip_x(rail)
    if free_end:
        a = 0 if left else 16
        e += counter_end(back) + [strip([a, 13, 1], [a, 14, 2], (back,), 2)]
    return e


def inner(side):
    """Where its front meets the front of the counter ahead of it: a notch two pixels square at its {@code side} front corner, a
    stile on either side of it; the two toe spaces and foot rails meet in it."""
    left = side == "left"
    out, back = ("east", "west") if left else ("west", "east")
    e = counter_top() + front(out, 14 if left else 2, 0, 2) + front("north", 2, 14 if left else 0, 16 if left else 2)
    if left:
        e += [strip([14, 13, 0], [15, 14, 2], ("east", "down"), 2), strip([15, 13, 1], [16, 14, 2], ("north", "down"), 2)]
    else:
        e += [strip([1, 13, 0], [2, 14, 2], ("west", "down"), 2), strip([0, 13, 1], [1, 14, 2], ("north", "down"), 2)]
    x0, x1, n0, n1 = (0, 14, 14, 16) if left else (2, 16, 0, 2)
    e.append(only(box([x0, 4, 0], [x1, 14, 16], "planks"), ("north", "south", back, "down")))
    e.append(only(box([n0, 4, FRONT], [n1, 14, 16], "planks"), ("south", out, "down")))
    foot = [box([0, 0, 0], [16 - KICK, 4, 16], "planks", faces={"east": "front"}, skip=("up",)),
            box([16 - KICK, 0, KICK], [16, 4, 16], "planks", faces={"north": "front"}, skip=("up", "west")),
            brass([16 - RAIL_IN[1], RAIL[0], 0], [16 - RAIL_IN[0], RAIL[1], RAIL_IN[0]]),
            brass([16 - RAIL_IN[1], RAIL[0], RAIL_IN[0]], [16, RAIL[1], RAIL_IN[1]])]
    return e + (foot if left else flip_x(foot))


def counter_templates():
    out = {f"straight{'_l' if left else ''}{'_r' if right else ''}": straight(left, right) for left in (False, True) for right in (False, True)}
    for free in (False, True):
        out[f"outer_left{'_r' if free else ''}"] = outer("left", free)
        out[f"outer_right{'_l' if free else ''}"] = outer("right", free)
    return out | {"inner_left": inner("left"), "inner_right": inner("right")}


def counter_model_for(shape, end_left, end_right):
    if shape == "straight":
        return f"straight{'_l' if end_left else ''}{'_r' if end_right else ''}"
    if shape == "outer_left":
        return f"outer_left{'_r' if end_right else ''}"
    if shape == "outer_right":
        return f"outer_right{'_l' if end_left else ''}"
    return shape


def edge(e, face, row=0):
    """A long thin face takes one light row of the planks, along its length whichever way it runs."""
    (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
    w, h = {"north": (x2 - x1, y2 - y1), "south": (x2 - x1, y2 - y1), "east": (z2 - z1, y2 - y1), "west": (z2 - z1, y2 - y1)}[face]
    spec = e["faces"][face]
    spec["uv"] = [0, row, r(max(w, h)), r(row + min(w, h))]
    if w < h:
        spec["rotation"] = 90
    return e


def upright(frm, to):
    """A board standing on end: its grain up it on both sides, its front edge one light row."""
    return edge(box(frm, to, "planks", grain=("east", "west")), "north")


# ------------------------------------------------------------------------------------------------------- the stool
SEAT_TOP = 12


def stool():
    # the seat round in whole pixels, as vanilla's are: half-pixel steps on a round this size read as finer than the
    # pixels round it (the CLI team's review, V14, 2026-12-08)
    e = blob(disc(8, 8, 5.0), 10.5, SEAT_TOP, "planks", step=1, area=(3, 13, 3, 13))
    for b in e:  # of the counter top's own plain wood, its grain one way; the rim a board's light row over its darker ones
        for f, spec in b["faces"].items():
            if f == "up":
                b["faces"][f] = {"texture": "#post", "uv": [b["from"][0], b["from"][2], b["to"][0], b["to"][2]]}
            elif f != "down":
                w = b["to"][0] - b["from"][0] if f in ("north", "south") else b["to"][2] - b["from"][2]
                spec["uv"] = [3, 4, r(3 + w), 5.5]
    for x in (4, 10.5):
        for z in (4, 10.5):
            e.append(box([x, 0, z], [x + 1.5, 10.5, z + 1.5], "post", skip=("up",)))
    # rungs of the same wood let into the legs, front and back low, the sides higher: as chairs are braced, the joints in
    # one leg never at one height
    for z in (4.25, 10.75):
        e.append(box([5.5, 3, z], [10.5, 4, z + 1], "post", grain=ACROSS, skip=("east", "west")))
    for x in (4.25, 10.75):
        e.append(box([x, 5, 5.5], [x + 1, 6, 10.5], "post", grain=("east", "west"), skip=("north", "south")))
    # a rail under the seat between the legs' tops, holding them square
    e.append(box([5.5, 9.5, 4.5], [10.5, 10.5, 5], "planks"))
    e.append(box([5.5, 9.5, 11], [10.5, 10.5, 11.5], "planks"))
    return e


# ------------------------------------------------------------------------------------------------ the stemware rack
def stemware_rack(cap_min, cap_max):
    """
    The Stemware Rack (the user, 2026-12-09, with a photograph: black iron glass hangers under a shelf): a board of its
    wood a pixel thick against the ceiling, and under it four thin black iron hangers along the axis, evenly four pixels
    apart (at x 2, 6, 10 and 14, so racks side by side keep the spacing), each a T - a web a pixel wide down from the
    board, a lip half a pixel thick at its foot reaching a pixel either side. A glass hangs between two of them (x 4 and
    x 12), its foot resting on their lips and its stem down through the gap; the board shows between. Where the row ends
    ({@code cap_min}, {@code cap_max}) the lips turn down at their tips, so a glass slid in stops. (The first hangers,
    two-pixel webs with lips six wide, read from below as a black slab.)
    """
    e = [box([0, 15, 0], [16, 16, 16], "planks")]
    for c in (2, 6, 10, 14):
        e.append(box([c - 0.5, 12.5, 0], [c + 0.5, 15, 16], "iron"))
        e.append(box([c - 1, 12, 0], [c + 1, 12.5, 16], "iron"))
        if cap_min:
            e.append(box([c - 1, 11.5, 0], [c + 1, 12, 0.5], "iron"))
        if cap_max:
            e.append(box([c - 1, 11.5, 15.5], [c + 1, 12, 16], "iron"))
    return e


NW_MODELS = next(p for p in MOD.parents if (p / "mine_mod").is_dir()) / "mine_mod" / "src/main/resources/assets/nookworks/models/block"
GLASS_TEXTURE = "nookworks:block/wine_glass"


def hung_glass(x, z):
    """Nookworks' Wine Glass (its model of one alone, read from its checkout) turned upside down and hung by its foot
    on the rack's lips at x, z, as StemwareRackRenderer draws one - for the item's picture."""
    glass = json.loads((NW_MODELS / "wine_glass_1.json").read_text(encoding="utf-8"))
    out = []
    for e in glass["elements"]:
        (x1, y1, z1), (x2, y2, z2) = e["from"], e["to"]
        faces = {}
        for f, spec in e["faces"].items():
            faces[{"up": "down", "down": "up", "east": "west", "west": "east"}.get(f, f)] = {"texture": "#glass"}
        # turned about the z axis: x to 16 - x, y to 13 - y (its foot on the lips); then moved from the glass's middle (8, 8) to x, z
        out.append({"from": [r(16 - x2 + x - 8), r(13 - y2), r(z1 + z - 8)], "to": [r(16 - x1 + x - 8), r(13 - y1), r(z2 + z - 8)],
                    "faces": faces})
    return out


def rack_item():
    """
    The rack's item: a rack with its ends boarded and two glasses hung in it, so it reads as what it is - seen from
    below, as a rack overhead is. Four glasses seen from above read as the legs of a low stool (the CLI team's review,
    V9, 2026-12-08).
    """
    e = stemware_rack(True, True)
    for x, z in ((4, 6), (12, 10)):
        e += hung_glass(x, z)
    return e


# ---------------------------------------------------------------------------------------------- the back bar shelf
def back_bar(left, right):
    """Facing north, its back to the south. left/right: joined on that side (left is east)."""
    x0 = 0 if right else 1
    x1 = 16 if left else 15
    e = [box([0, 0, 15], [16, 16, 16], "planks")]
    # the back of each tier: upright boards of the plain wood, four pixels wide, every other one half a pixel proud, so the
    # seams are shadows and the grain stands quiet behind the bottles
    for y0, y1 in ((1, 8), (9, 15)):
        e.append(box([x0, y0, 14.5], [x1, y1, 15], "post", skip=("south", "up", "down")))
        for x in (2, 10):
            e.append(box([x, y0, 14], [x + 4, y1, 14.5], "post", skip=("south", "up", "down")))
    e.append(edge(box([x0, 0, 8], [x1, 1, 15], "planks"), "north", 12))
    e.append(edge(box([x0, 8, 8], [x1, 9, 15], "planks"), "north", 4))
    e.append(edge(box([0, 15, 7], [16, 16, 15], "planks"), "north", 0))
    if not right:
        e.append(upright([0, 0, 8], [1, 15, 15]))
    if not left:
        e.append(upright([15, 0, 8], [16, 15, 15]))
    # a brass rail along the front of each tier, as a back bar's keeps its bottles, on the side panels or running on
    for y in (3.5, 11.5):
        e.append(brass([x0, y, 8], [x1, y + 0.5, 8.5]))
    return e


# --------------------------------------------------------------------------------------------------- the wine rack
def wine_rack(left, right):
    """
    The Wine Rack (the user, 2026-12-09, with a photograph of a stacking wooden rack): two tiers a block, each a front
    rail and a back rail across it, the bottles lying on them front to back with their necks out over the front - three
    a tier, at x 3, 8 and 13, their bodies' middles 4 px over the tier's foot - the back rail scalloped where they lie;
    an end board up each side where the row ends ({@code left}, {@code right}: joined to a rack beside it on that side,
    as one in front sees it - left is east), so racks side by side are one long rack and racks stacked one tall one. The
    rails run from end board to end board: one's end in the same plane as a board's side would flicker.
    """
    e = []
    x0, x1 = 0 if right else 1, 16 if left else 15
    for t in (0, 8):
        front_rail = box([x0, t, 2], [x1, t + 3, 4], "planks", skip=("east", "west"))  # under the necks
        e.append(edge(edge(front_rail, "north", 4 if t else 12), "south", 4 if t else 12))
        e.append(box([x0, t, 9], [x1, t + 2, 11], "planks", skip=("east", "west")))  # the back rail, under the bodies
        for a, b in ((0, 1), (5, 6), (10, 11), (15, 16)):  # the back rail's tops between the scallops
            if a >= x0 and b <= x1:
                e.append(box([a, t + 2, 9], [b, t + 3, 11], "planks", skip=("down",)))
    if not right:
        e.append(upright([0, 0, 1], [1, 16, 12]))
    if not left:
        e.append(upright([15, 0, 1], [16, 16, 12]))
    return e


# -------------------------------------------------------------------------------------------------------- writing
def mod_of(wood):
    return "nookworks" if wood == "dawnwood" else "minecraft"


def stripped(wood):
    """The wood's stripped log, by the name its kind goes by: a Nether wood's is a stem, bamboo's a block."""
    return f"stripped_{wood}_" + {"crimson": "stem", "warped": "stem", "bamboo": "block"}.get(wood, "log")


def wood_textures(wood, *names):
    log = f"{mod_of(wood)}:block/{stripped(wood)}"
    all_ = {"planks": f"{mod_of(wood)}:block/{wood}_planks", "top": log, "post": log, "brass": BRASS, "iron": "nookworks:block/black_iron",
            "front": f"nookcask:block/bar/{wood}_front"}
    t = {n: all_[n] for n in names}
    t["particle"] = all_["planks"]
    return t


def loot(name):
    return {"type": "minecraft:block", "random_sequence": f"nookcask:blocks/{name}",
            "pools": [{"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": f"nookcask:{name}"}],
                       "condition": {"type": "minecraft:survives_explosion"}}]}


def shaped_recipe(key, pattern, result, count, group):
    return {"type": "minecraft:crafting_shaped", "category": "building", "group": f"nookcask:{group}", "key": key,
            "pattern": pattern, "result": {"id": f"nookcask:{result}", "count": count}}


def main():
    names = []
    # templates
    for name, elements in counter_templates().items():
        write(ASSETS / f"models/block/template_bar_counter_{name}.json",
              model({"particle": "#planks"}, elements))
    write(ASSETS / "models/block/template_bar_stool.json", model({"particle": "#planks"}, stool()))
    for cmin in (False, True):
        for cmax in (False, True):
            write(ASSETS / f"models/block/template_stemware_rack{'_min' if cmin else ''}{'_max' if cmax else ''}.json",
                  model({"particle": "#planks", "iron": "nookworks:block/black_iron"}, stemware_rack(cmin, cmax)))
    for left in (False, True):
        for right in (False, True):
            write(ASSETS / f"models/block/template_back_bar_shelf{'_l' if left else ''}{'_r' if right else ''}.json",
                  model({"particle": "#planks"}, back_bar(left, right)))
    for left in (False, True):
        for right in (False, True):
            write(ASSETS / f"models/block/template_wine_rack{'_l' if left else ''}{'_r' if right else ''}.json",
                  model({"particle": "#planks"}, wine_rack(left, right)))

    for wood in WOODS:
        # the counter
        name = f"{wood}_bar_counter"
        names.append(name)
        tex = wood_textures(wood, "planks", "top", "front", "brass")
        variants = {}
        for template in counter_templates():
            write(ASSETS / f"models/block/{name}_{template}.json",
                  {"parent": f"nookcask:block/template_bar_counter_{template}", "textures": tex})
        for facing, y in FACINGS.items():
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                for el in ("false", "true"):
                    for er in ("false", "true"):
                        m = {"model": f"nookcask:block/{name}_{counter_model_for(shape, el == 'true', er == 'true')}"}
                        if y:
                            m["y"] = y
                        variants[f"end_left={el},end_right={er},facing={facing},shape={shape}"] = m
        write(ASSETS / f"blockstates/{name}.json", {"variants": variants})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:block/{name}_straight_l_r"}})
        # the stool: round, the same every way it faces
        name = f"{wood}_bar_stool"
        names.append(name)
        write(ASSETS / f"models/block/{name}.json",
              {"parent": "nookcask:block/template_bar_stool", "textures": wood_textures(wood, "planks", "post")})
        write(ASSETS / f"blockstates/{name}.json", {"variants": {"": {"model": f"nookcask:block/{name}"}}})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:block/{name}"}})
        # the stemware rack
        name = f"{wood}_stemware_rack"
        names.append(name)
        variants = {}
        for cmin in (False, True):
            for cmax in (False, True):
                suffix = f"{'_min' if cmin else ''}{'_max' if cmax else ''}"
                write(ASSETS / f"models/block/{name}{suffix}.json",
                      {"parent": f"nookcask:block/template_stemware_rack{suffix}", "textures": wood_textures(wood, "planks")})
                for axis, y in (("z", 0), ("x", 90)):
                    # turned to run along x, its low end (north) comes round to the east, the high end: the ends change over
                    model_suffix = suffix if axis == "z" else f"{'_min' if cmax else ''}{'_max' if cmin else ''}"
                    m = {"model": f"nookcask:block/{name}{model_suffix}"}
                    if y:
                        m["y"] = y
                    variants[f"axis={axis},cap_max={str(cmax).lower()},cap_min={str(cmin).lower()}"] = m
        write(ASSETS / f"blockstates/{name}.json", {"variants": variants})
        write(ASSETS / f"models/item/{name}.json", model(dict(wood_textures(wood, "planks"), glass=GLASS_TEXTURE, iron="nookworks:block/black_iron"),
                                                         rack_item(), translucent=True, extra={"display": RACK_DISPLAY}))
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:item/{name}"}})
        # the back bar shelf
        name = f"{wood}_back_bar_shelf"
        names.append(name)
        variants = {}
        for left in (False, True):
            for right in (False, True):
                suffix = f"{'_l' if left else ''}{'_r' if right else ''}"
                write(ASSETS / f"models/block/{name}{suffix}.json",
                      {"parent": f"nookcask:block/template_back_bar_shelf{suffix}", "textures": wood_textures(wood, "planks", "post", "brass")})
                for facing, y in FACINGS.items():
                    m = {"model": f"nookcask:block/{name}{suffix}"}
                    if y:
                        m["y"] = y
                    variants[f"facing={facing},left={str(left).lower()},right={str(right).lower()}"] = m
        write(ASSETS / f"blockstates/{name}.json", {"variants": variants})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:block/{name}"}})
        # the wine rack
        name = f"{wood}_wine_rack"
        names.append(name)
        variants = {}
        (ASSETS / f"models/block/{name}.json").unlink(missing_ok=True)
        for left in (False, True):
            for right in (False, True):
                suffix = f"{'_l' if left else ''}{'_r' if right else ''}"
                write(ASSETS / f"models/block/{name}{suffix}.json",
                      {"parent": f"nookcask:block/template_wine_rack{suffix}", "textures": wood_textures(wood, "planks")})
                for facing, y in FACINGS.items():
                    m = {"model": f"nookcask:block/{name}{suffix}"}
                    if y:
                        m["y"] = y
                    variants[f"facing={facing},left={str(left).lower()},right={str(right).lower()}"] = m
        write(ASSETS / f"blockstates/{name}.json", {"variants": variants})
        write(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"nookcask:block/{name}"}})

        # recipes: the wood's planks and slabs, sticks, and nuggets of iron for a rail
        planks, slab = f"{mod_of(wood)}:{wood}_planks", f"{mod_of(wood)}:{wood}_slab"

        def shaped(*args):
            recipe = shaped_recipe(*args)
            if mod_of(wood) == "nookworks":  # no recipe of it where a pack has taken the wood out of Nookworks
                recipe = {"neoforge:conditions": [{"type": "nookworks:available", "items": [planks]}], **recipe}
            return recipe

        write(DATA / f"nookcask/recipe/{wood}_bar_counter.json",
              shaped({"S": slab, "P": planks, "N": "#c:nuggets/iron"}, ["SSS", "PPP", "PNP"], f"{wood}_bar_counter", 3, "bar_counter"))
        write(DATA / f"nookcask/recipe/{wood}_bar_stool.json",
              shaped({"S": slab, "L": "#c:rods/wooden"}, [" S ", "LLL", "L L"], f"{wood}_bar_stool", 2, "bar_stool"))
        # the board over a row of iron nuggets, its hangers: a grid of its own (RecipeTests)
        write(DATA / f"nookcask/recipe/{wood}_stemware_rack.json",
              shaped({"S": slab, "N": "#c:nuggets/iron"}, ["SSS", "NNN"], f"{wood}_stemware_rack", 2, "stemware_rack"))
        write(DATA / f"nookcask/recipe/{wood}_back_bar_shelf.json",
              shaped({"S": slab, "P": planks, "N": "#c:nuggets/iron"}, ["SSS", "PPP", "SNS"],
                     f"{wood}_back_bar_shelf", 2, "back_bar_shelf"))
        write(DATA / f"nookcask/recipe/{wood}_wine_rack.json",
              shaped({"P": planks, "L": "#c:rods/wooden"}, ["PLP", "LPL", "PLP"], f"{wood}_wine_rack", 2, "wine_rack"))
    for name in names:
        write(DATA / f"nookcask/loot_table/blocks/{name}.json", loot(name))
    # tags: each piece in all its woods, a group to sort by and to name in a recipe or a claim; and all of it is furniture, a tag of
    # Nookworks' for its Precision Sorter
    groups = {"bar_counter": "bar_counters", "back_bar_shelf": "back_bar_shelves", "bar_stool": "bar_stools",
              "stemware_rack": "stemware_racks", "wine_rack": "wine_racks"}
    for piece, group in groups.items():
        for kind in ("item", "block"):
            write(DATA / f"nookcask/tags/{kind}/{group}.json", {"values": [f"nookcask:{wood}_{piece}" for wood in WOODS]})
    write(DATA / "nookworks/tags/item/furniture.json", {"values": [f"#nookcask:{group}" for group in groups.values()]})
    # what slides into a stemware rack; the bar's wood mined with an axe (merged with what else is there)
    write(DATA / "nookcask/tags/item/stemware.json", {"values": ["nookworks:wine_glass"]})
    merge_tag(DATA / "minecraft/tags/block/mineable/axe.json", [f"nookcask:{n}" for n in names])
    print(f"wrote {len(names)} bar blocks in {len(WOODS)} woods")


# the rack is only three pixels at the top of its block: its item shown lower and larger, so it reads in a slot
RACK_DISPLAY = {
    "gui": {"rotation": [-20, 225, 0], "translation": [0, -2.5, 0], "scale": [0.8, 0.8, 0.8]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, -1, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, -4, 0], "scale": [0.6, 0.6, 0.6]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, -0.5, 2.5], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -2, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -2, 0], "scale": [0.4, 0.4, 0.4]},
}

if __name__ == "__main__":
    main()
