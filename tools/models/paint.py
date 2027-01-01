"""The machines' surfaces, painted face by face at a texel a pixel, as vanilla's furnace and Nookworks' machines are drawn:
an edge that looks up or to the left catches the light, one below or to the right is a shade darker, a ledge throws its
shadow on what is under it, metal carries a sheen, boards have their joints. (Until 2026-12-24 every part took its place out
of a plain picture of its material, and the machines looked like bare cardboard beside Nookworks'.)

A material is a ramp of eight colours, dark to light, its hue shifting on the way, and never more than those: a texel is a
step on it, chosen by where it lies on the solids of tools/models/kit.py (Kit.model(sheet="name") paints with this).
All the faces of a machine, its moving parts and its pipes' necks lie together in one picture,
textures/block/machine/<name>.png; {@code flush()} packs and writes them, with the models that use them. Original work,
the same every run.
"""
import json
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image

MOD = Path(__file__).resolve().parents[2]
ASSETS = MOD / "src/main/resources/assets/nookcask"
OUT = ASSETS / "textures/block/machine"


def ramp(colours):
    return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) for c in colours.split()]  # noqa: E203


class Mat:
    """{@code colours}: eight, dark to light; {@code at}: the step a plain face has; {@code grain}: what runs through it; {@code hard}: how
    much its edges catch (2: metal, 1: wood and enamel, 0: a round of steps, whose edges are none)."""

    def __init__(self, colours, at=4, grain=None, hard=2, sheen=0):
        self.colours, self.at, self.grain, self.hard, self.sheen = ramp(colours), at, grain, hard, sheen


# ---- what runs through a material: a step up or down by where the texel lies, on tiles of sixteen ----

def strokes(seed, dark, light, along="x", length=(2, 4)):
    """Short strokes one way, {@code dark} of them a step down and {@code light} a step up, none touching another."""
    rng, t = random.Random(seed), np.zeros((16, 16), int)
    todo = [-1] * dark + [1] * light
    tries = 0
    while todo and tries < 4000:
        tries += 1
        n, a, b = rng.randint(*length), rng.randrange(16), rng.randrange(16)
        cells = [((b, (a + k) % 16) if along == "x" else ((a + k) % 16, b)) for k in range(n)]
        round_ = {((r + i) % 16, (c + j) % 16) for r, c in cells for i in (-1, 0, 1) for j in (-1, 0, 1)}
        if any(t[p] for p in round_):
            continue
        for p in cells:
            t[p] = todo[-1]
        todo.pop()
    return lambda u, v, face: t[v % 16, u % 16]


def boards(seed, wide, upright=True, tones=(0, 1, 0, -1), joint=-3, knots=5):
    """Boards {@code wide} across, a dark joint at the start of each, each a tone of its own, long grain in it. {@code upright}: as they
    lie on a side; on a top they run along z."""
    rng = random.Random(seed)
    tone = [tones[i % len(tones)] for i in range(16)]
    rng.shuffle(tone)
    fibre = np.zeros((64, 64), int)
    for line in range(64):
        at = rng.randrange(3)
        while at < 64:
            run = rng.randint(3, 7)
            fibre[line, at:at + run] = rng.choices((-1, 0, 0, 0, 1), (2, 3, 3, 3, 1))[0]
            at += run + rng.randint(1, 3)

    def grain(u, v, face):
        across, along = (u, v) if upright else (v, u)
        i, k = divmod(across, wide)
        if k == 0:
            return joint
        return tone[i % 16] + fibre[across % 64, along % 64]
    return grain


def plain(u, v, face):
    return 0


def round_staves(seed, upright):
    """The staves of a round built of steps (Kit.lying): each step is one, the broad ones on the middle line two; long grain in them."""
    base = boards(seed, 16, upright, (0,), 0)

    def grain(u, v, face):
        across = u if upright or face in ("up", "down") else v
        return -2 if across % 8 == 0 else base(u, v, face)
    return grain


def lines(every, upright, dark=-2, light=1, base=plain):
    """A groove and the lit edge beside it, over and over: a ribbed roller, louvres, a screw's thread."""
    def grain(u, v, face):
        k = (u if upright else v) % every
        return dark if k == 0 else light if k == 1 else base(u, v, face)
    return grain


def holes(base=plain):
    """A plate the drips run through: small holes, well apart (the user, 2026-12-21, of the Samovar's: no stripes)."""
    def grain(u, v, face):
        if face != "up":
            return base(u, v, face)
        row, k = divmod(v, 3)
        k = (u + (row % 2) * 2) % 4
        return -4 if v % 3 == 1 and k == 1 else 1 if v % 3 == 2 and k == 1 else base(u, v, face)
    return grain


def mesh(u, v, face):
    """A perforated floor."""
    return -3 if u % 2 and v % 2 else 0


M = {
    # Nookworks' own metals are the measure: its Copper Tank's copper, its brass, its black iron with bright corners
    "copper": Mat("4d2115 6c301c 8a4327 a65636 bd6b46 cd7f57 dd966c edb087", 4, strokes(1, 5, 4, "y"), sheen=2),
    "lid": Mat("4d2115 6c301c 8a4327 a65636 bd6b46 cd7f57 dd966c edb087", 4, strokes(2, 5, 5, "x")),
    "bronze": Mat("33190f 4b2616 65361f 80482b 9a5c39 b1734b c78d63 dcab82", 3, strokes(3, 4, 3, "x")),
    "brass": Mat("4a3012 6a4719 8b6124 ab7d33 c59740 d9ae52 e8c469 f4d987", 4, strokes(4, 3, 4, "y"), sheen=1),
    "gold": Mat("6a4315 8d601d b07f2a cd9c3a e2b74e f1cf69 fae38f fff5c4", 4, strokes(5, 3, 3, "x")),
    "steel": Mat("2b323a 3d464f 525d67 68747e 7f8b94 98a3ab b4bdc3 d6dcdf", 3, strokes(6, 5, 4, "x")),
    "silver": Mat("48515a 636d76 7f8a92 99a3aa b0b9bf c6cdd2 dbe0e3 f3f5f6", 4, strokes(7, 4, 4, "y"), sheen=1),
    "plate": Mat("48515a 636d76 7f8a92 99a3aa b0b9bf c6cdd2 dbe0e3 f3f5f6", 4, strokes(8, 5, 4, "x")),
    "iron": Mat("15151b 202027 2c2c35 3a3a45 494956 5c5c6a 777786 9d9dab", 3, strokes(9, 5, 5, "x")),
    "casing": Mat("08090b 101215 191b1f 23262b 2f333a 40454d 5a6069 888f98", 3, strokes(10, 4, 3, "x")),
    "corner": Mat("3b4046 565c63 737a81 90979e abb1b7 c5cace dde1e3 f6f7f8", 4, plain),
    "jade": Mat("0f2a24 173c33 204f43 2c6455 3a7a68 51937f 74b09c a5d2c1", 3, strokes(11, 3, 3, "x"), hard=2),
    "red": Mat("35100f 4e1817 6b2220 882e2b a33e38 bb564c d07a6c e7a897", 3, strokes(12, 3, 3, "x"), hard=2),
    "blue": Mat("141f33 1e2f4b 2b4366 3a5882 4d709c 688cb5 8eadcd bdd2e5", 3, plain, hard=2),
    "cream": Mat("7d6a55 a08c73 bfae93 d6c8ae e7dcc6 f2ead8 faf5e9 ffffff", 4, plain, hard=1),
    "ivory": Mat("7a6345 9c835f bba27c d3bd97 e5d3b0 f0e3c8 f8f0de ffffff", 4, plain, hard=1),
    "oak": Mat("3d2a14 553c1e 6f5129 886636 a17c45 b99257 cda86d e2c38c", 5, strokes(13, 7, 5, "x", (3, 6)), hard=1),
    "slat": Mat("3d2a14 553c1e 6f5129 886636 a17c45 b99257 cda86d e2c38c", 4, strokes(25, 7, 5, "y", (3, 6)), hard=1),
    "beam": Mat("2a1a0c 3f2913 55391c 6b4a27 815c33 977042 ae8757 c7a374", 4, strokes(14, 7, 5, "y", (3, 6)), hard=1),
    "beam_h": Mat("2a1a0c 3f2913 55391c 6b4a27 815c33 977042 ae8757 c7a374", 4, strokes(15, 7, 5, "x", (3, 6)), hard=1),
    "end": Mat("3d2a14 553c1e 6f5129 886636 a17c45 b99257 cda86d e2c38c", 4, strokes(16, 5, 5, "x"), hard=1),
    "dark": Mat("190e09 27170f 372217 482f20 5a3d2b 6e4d38 866249 a37e63", 3, strokes(17, 5, 4, "x", (2, 5)), hard=1),
    # a cask's, near vanilla's barrel's browns, and its hoops' neutral black
    "staves": Mat("39210d 4e3018 644428 7a512c 8e6237 9f7042 b28252 cc9f70", 4, boards(18, 4), hard=0),
    "cask_up": Mat("39210d 4e3018 644428 7a512c 8e6237 9f7042 b28252 cc9f70", 4, round_staves(26, True), hard=0),
    "cask_side": Mat("39210d 4e3018 644428 7a512c 8e6237 9f7042 b28252 cc9f70", 4, round_staves(26, False), hard=0),
    "keg_up": Mat("25160b 372314 4a311d 5c4028 6f4f33 806040 967552 b08f6b", 4, round_staves(27, True), hard=0),
    "keg_side": Mat("25160b 372314 4a311d 5c4028 6f4f33 806040 967552 b08f6b", 4, round_staves(27, False), hard=0),
    "staves_h": Mat("39210d 4e3018 644428 7a512c 8e6237 9f7042 b28252 cc9f70", 4, boards(18, 4, False), hard=0),
    "hoop": Mat("0f0d0c 191614 242120 312d2b 3f3a38 504b48 67615e 878079", 3, strokes(23, 4, 4, "x"), hard=1),
    "dark_oak": Mat("1c1207 291b0c 362411 443018 523b20 61482a 745a38 957752", 4, strokes(28, 6, 5, "x", (3, 6)), hard=1),
    # a pump clip: white, to be tinted
    "clip": Mat("8a8a8a a2a2a2 b9b9b9 cecece e0e0e0 eeeeee f8f8f8 ffffff", 4, plain, hard=1),
    "wax": Mat("4a1013 661619 842023 a02d2f b8413f cc5f58 e08a80 f3bbb1", 3, plain, hard=1),
    "wax_gold": Mat("4f360f 6f4e16 8f6d28 b08a34 cda545 e0be5e edd487 f8eab8", 3, plain, hard=1),
    "wax_black": Mat("0d0a0d 171318 241f24 312a31 453b42 5c5058 7a6c74 a2949b", 2, plain, hard=1),
    # bottles: glass with one light up the left of each side
    "glass_green": Mat("0f2616 1b3f24 25512d 336840 498450 6ba064 96c085 c8e2b0", 3, plain, hard=1, sheen=3),
    "glass_pale": Mat("2a3a12 435a1e 566f29 6d8836 8ba546 a9bf5c c8d684 e6eeb4", 3, plain, hard=1, sheen=3),
    "glass_brown": Mat("241006 3a1a0a 4f260f 653414 804619 9c5c22 bd7c39 e8b56c", 3, plain, hard=1, sheen=3),
    "glass_whisky": Mat("3a1606 5a250a 7c370d a04c12 bd661a d4822a eca23c f9d588", 3, plain, hard=1, sheen=3),
    "glass_vodka": Mat("5f7486 7d94a5 9bb2bf b3c7d0 c9dae0 dae7ea eaf3f5 ffffff", 3, plain, hard=1, sheen=3),
    "black": Mat("0b0a0f 100f15 16141c 1d1a24 252230 302c3c 3f3a4c 554f63", 2, plain, hard=1),
    "coal": Mat("0c0b0e 151418 1f1d22 2a282e 37353b 47444a 5d5a60 7c797f", 2, strokes(19, 8, 8, "x", (1, 2)), hard=1),
}
# the same in other shapes
for name, of, grain in (("roller", "steel", lines(3, True)), ("thread", "steel", lines(2, False, -2, 2)), ("vent", "iron", lines(3, True, -3, 1)),
                        ("drain", "iron", holes(M["iron"].grain)), ("drain_bronze", "bronze", holes(M["bronze"].grain)), ("sieve", "steel", holes(M["steel"].grain)),
                        ("casing_panel", "casing", lines(3, False, -2, 2)), ("mesh", "iron", mesh)):
    M[name] = Mat("", M[of].at, grain, M[of].hard)
    M[name].colours = M[of].colours
M["glaze"] = Mat("0f2a24 173c33 204f43 2c6455 3a7a68 51937f 74b09c a5d2c1", 3, plain, hard=1)  # jade on something small
M["head"] = Mat("39210d 4e3018 644428 7a512c 8e6237 9f7042 b28252 cc9f70", 5, boards(21, 3, True, (0, 0, 1, 0), -1), hard=1)
M["keg_head_boards"] = Mat("25160b 372314 4a311d 5c4028 6f4f33 806040 967552 b08f6b", 5, boards(22, 3, True, (0, 0, 1, 0), -1), hard=1)
M["drum"] = Mat("4d2115 6c301c 8a4327 a65636 bd6b46 cd7f57 dd966c edb087", 4, strokes(29, 3, 3, "x", (3, 5)), hard=0)
M["cork"] = Mat("6b4a2c 85603b 9c764b b18a5b c39d6d d3b083 e2c59d f0dabb", 4, strokes(24, 9, 4, "x", (1, 2)), hard=1)
# another name of the same
M["keg_staves"], M["keg_staves_h"] = (Mat("25160b 372314 4a311d 5c4028 6f4f33 806040 967552 b08f6b", 4, boards(20, 4, up), hard=0) for up in (True, False))

TINTED = {"clip": 0}  # a material whose faces take a tint of the block's: its index

SIDES = {  # as one stands before it: the way right, the way down, and out of it
    "north": ((-1, 0, 0), (0, -1, 0), (0, 0, -1)), "south": ((1, 0, 0), (0, -1, 0), (0, 0, 1)),
    "west": ((0, 0, 1), (0, -1, 0), (-1, 0, 0)), "east": ((0, 0, -1), (0, -1, 0), (1, 0, 0)),
    "up": ((1, 0, 0), (0, 0, 1), (0, 1, 0)), "down": ((1, 0, 0), (0, 0, -1), (0, -1, 0)),
}
SHEEN = {1: (0, 1, 1, 0, 0, 0, 0, -1), 2: (0, 1, 1, 1, 0, 0, 0, 0, 0, -1, -1, -1), 3: (0, 2, 0, -1)}


def span(a, b, axis):
    """A box's extent along a way of a side: from, to."""
    i = next(k for k in range(3) if axis[k])
    return (a[i], b[i]) if axis[i] > 0 else (-b[i], -a[i])


def at_point(side, u, v, out):
    """The point {@code u} right, {@code v} down of the side's own axes, {@code out} along its normal's axis."""
    right, down, _ = SIDES[side]
    p = np.zeros(np.broadcast(u, v).shape + (3,))
    for way, w in ((right, u), (down, v)):
        i = next(k for k in range(3) if way[k])
        p[..., i] = np.asarray(w) * way[i]
    n = SIDES[side][2]
    i = next(k for k in range(3) if n[k])
    p[..., i] = out
    return p


class Solids:
    """What is solid, asked by points."""

    def __init__(self, boxes):
        self.lo = np.array([a for a, _ in boxes], float).reshape(-1, 3) + 1e-4
        self.hi = np.array([b for _, b in boxes], float).reshape(-1, 3) - 1e-4

    def at(self, p):
        q = np.asarray(p, float)[..., None, :]
        return ((q > self.lo) & (q < self.hi)).all(-1).any(-1)


def face(side, a, b, name, solids, width, drawn=()):
    """
    One face of the box {@code a} .. {@code b}, painted: rows of colours, and where in it the face begins (it may start or end within a
    pixel). {@code width}: from where to where the same material reaches on this side, for its sheen; {@code drawn}: pictures over it.
    """
    mat = M[name]
    right, down, n = SIDES[side]
    u0, u1 = span(a, b, right)
    v0, v1 = span(a, b, down)
    i = next(k for k in range(3) if n[k])
    plane = b[i] if n[i] > 0 else a[i]
    ua, ub, va, vb = math.floor(u0 + 1e-6), math.ceil(u1 - 1e-6), math.floor(v0 + 1e-6), math.ceil(v1 - 1e-6)
    us, vs = np.arange(ua, ub), np.arange(va, vb)
    cu = (np.maximum(us, u0) + np.minimum(us + 1, u1)) / 2
    cv = (np.maximum(vs, v0) + np.minimum(vs + 1, v1)) / 2
    U, V = np.meshgrid(cu, cv)
    step = np.full(U.shape, float(mat.at))
    for r, v in enumerate(vs):
        for c, u in enumerate(us):
            step[r, c] += mat.grain(int(u), int(v), side)
    if mat.sheen and side not in ("up", "down") and width[1] - width[0] >= (3.5 if mat.sheen == 3 else 5):
        p = SHEEN[mat.sheen]
        where = np.clip(((U - width[0]) / (width[1] - width[0]) * len(p)).astype(int), 0, len(p) - 1)
        step += np.array(p)[where]

    def look(du, dv, out):
        return solids.at(at_point(side, U + du, V + dv, plane + out * n[i]))

    if side == "down":
        step -= 1
    else:
        top = side == "up"
        lift, soft = mat.hard, min(mat.hard, 1)
        rim = np.zeros(step.shape)  # a top's edge is one step lighter all round, its corners no more than that
        for name_, du, dv in (("t", 0, -1), ("b", 0, 1), ("l", -1, 0), ("r", 1, 0)):
            wall = look(du, dv, 0.25)
            edge = ~look(du, dv, -0.12) & ~wall
            deep = look(du, dv, 0.8)
            if top:
                rim = np.maximum(rim, edge * soft)
                step -= wall * 1
            elif name_ == "t":
                step += edge * lift - wall * 1 - deep * 1 - (look(0, -2, 0.8) & ~wall) * 1
            elif name_ == "b":
                step -= edge * soft + wall * 1
            elif name_ == "l":
                step += edge * soft - wall * 1
            else:
                step -= edge * soft + wall * 1
        step += rim
    step = np.clip(np.rint(step), 0, 7).astype(int)
    px = np.array(mat.colours)[step]
    for picture in drawn:
        picture.over(px, side, plane, us, vs, step, mat)
    return px.astype(np.uint8), (ua, va)


class Picture:
    """
    Something drawn by hand on a side, over what is painted there: {@code rows} of letters from its upper left corner, the corner being
    {@code u} right and {@code v} down in the side's own axes (as one stands before it), on the plane {@code at} or on any. A letter is in
    {@code legend}: a colour, or a step up or down (+2, -1) of what is under it; a dot leaves it.
    """

    def __init__(self, side, u, v, rows, legend, at=None):
        self.side, self.u, self.v, self.rows, self.legend, self.at = side, u, v, rows, legend, at

    def over(self, px, side, plane, us, vs, step, mat):
        if side != self.side or self.at is not None and abs(plane - self.at) > 0.01:
            return
        for r, v in enumerate(vs):
            for c, u in enumerate(us):
                i, k = int(v) - self.v, int(u) - self.u
                if 0 <= i < len(self.rows) and 0 <= k < len(self.rows[i]) and self.rows[i][k] != ".":
                    what = self.legend[self.rows[i][k]]
                    if isinstance(what, int):
                        px[r, c] = mat.colours[max(0, min(7, step[r, c] + what))]
                    elif " " in what:  # a material and a step on it
                        name, s = what.split()
                        px[r, c] = M[name].colours[int(s)]
                    else:
                        px[r, c] = [int(what[k2:k2 + 2], 16) for k2 in (0, 2, 4)]


# ---- the sheets ----

class Sheet:
    """All the painted faces of one machine."""

    def __init__(self, name):
        self.name, self.pieces, self.keys = name, [], {}

    def add(self, px):
        key = (px.shape, px.tobytes())
        if key not in self.keys:
            self.keys[key] = len(self.pieces)
            self.pieces.append(px)
        return self.keys[key]

    def pack(self):
        """Shelves, the tall ones first, every piece on even pixels with its last row and column drawn out to an even size (what
        is far off is drawn from halves of the picture)."""
        order = sorted(range(len(self.pieces)), key=lambda i: (-self.pieces[i].shape[0], -self.pieces[i].shape[1]))
        for w, h in ((16, 16), (32, 16), (32, 32), (64, 32), (64, 64), (128, 64), (128, 128), (256, 128)):
            spots, x, y, tall = {}, 0, 0, 0
            shelves = []  # (y, height, used)
            ok = True
            for i in order:
                ph, pw = (s + s % 2 for s in self.pieces[i].shape[:2])
                if pw > w:
                    ok = False
                    break
                for shelf in shelves:
                    if ph <= shelf[1] and shelf[2] + pw <= w:
                        spots[i] = (shelf[2], shelf[0])
                        shelf[2] += pw
                        break
                else:
                    y = sum(s[1] for s in shelves)
                    if y + ph > h:
                        ok = False
                        break
                    shelves.append([y, ph, pw])
                    spots[i] = (0, y)
            if ok:
                self.size, self.spots = (w, h), spots
                return
        raise ValueError(f"{self.name}: too much to paint for one picture")

    def image(self):
        w, h = self.size
        mean = np.mean([p.reshape(-1, 3).mean(0) for p in self.pieces], axis=0).astype(np.uint8)
        img = np.zeros((h, w, 3), np.uint8)
        img[:] = mean
        for i, (x, y) in self.spots.items():
            p = self.pieces[i]
            ph, pw = p.shape[:2]
            p = np.pad(p, ((0, ph % 2), (0, pw % 2), (0, 0)), mode="edge")
            img[y:y + p.shape[0], x:x + p.shape[1]] = p
        return Image.fromarray(img, "RGB").convert("RGBA")

    def uv(self, i, u0, v0, u1, v1):
        """A place in the piece as the game counts it: sixteenths of the picture."""
        (x, y), (w, h) = self.spots[i], self.size
        return [round((x + u0) * 16 / w, 4), round((y + v0) * 16 / h, 4), round((x + u1) * 16 / w, 4), round((y + v1) * 16 / h, 4)]


SHEETS, WRITTEN = {}, []


def sheet(name):
    return SHEETS.setdefault(name, Sheet(name))


def texture(name):
    return f"nookcask:block/machine/{name}"


def resolved(o):
    """The model with its painted faces' places in their pictures."""
    if isinstance(o, dict):
        return {k: resolved(v) for k, v in o.items()}
    if isinstance(o, (list, tuple)):
        if len(o) == 7 and o[0] == "painted":
            return SHEETS[o[1]].uv(*o[2:])
        return [resolved(v) for v in o]
    return o


def later(path, data, indent=1):
    """A model to write once its pictures are packed."""
    WRITTEN.append((path, data, indent))


def flush():
    OUT.mkdir(parents=True, exist_ok=True)
    for s in SHEETS.values():
        s.pack()
        s.image().save(OUT / f"{s.name}.png", optimize=True)
    for path, data, indent in WRITTEN:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes((json.dumps(resolved(data), indent=indent) + "\n").encode("utf-8"))
    sizes = ", ".join(f"{s.name} {s.size[0]}x{s.size[1]}" for s in SHEETS.values())
    print(f"painted {len(SHEETS)}: {sizes}")
    SHEETS.clear()
    WRITTEN.clear()
