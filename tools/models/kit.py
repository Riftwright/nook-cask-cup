"""Block models put together out of solids in the kit's materials (tools/textures/gen_kit_textures.py). A later solid
carves its place out of the ones before it, so nothing overlaps or flickers; faces no one can see are left out. After the
second set of looks the user picked from (2026-12-21, DECISIONS.md), whose way of building this is.

    k = Kit()
    k.legs(2, 2, 0, 5, "iron")
    k.octa(8, 5, 8, 14, 11, "copper", 2)
    model = k.model()

Positions are pixels, facing north; a machine two blocks tall is built from 0 to 32 and parted by {@code k.halves()}.
A material is one of the kit's names, or any texture's id. With {@code model(sheet="name")} its faces are painted one by one into a
picture of the machine's own (paint.py), and {@code k.draw} puts drawings by hand on them.
"""
import paint

TRANSPARENT = {"clear", "glass_edge", "glass_spirits", "rosebud"}
# the small pictures: how many of their texture's pixels they are, from its top left corner
DECALS = {"fire": (6, 4), "embers": (6, 4), "rosebud": (6, 5),
          **{f"label_{n}": (7, 7) for n in ("red_wine", "white_wine", "beer")}, "label_whisky": (9, 7), "label_vodka": (9, 7), "cap_top": (5, 5)}
SIDES = ("west", "east", "down", "up", "north", "south")
AXIS = {"west": (0, 0), "east": (0, 1), "down": (1, 0), "up": (1, 1), "north": (2, 0), "south": (2, 1)}


def ref(name):
    return name if ":" in name else f"nookcask:block/kit/{name}"


def _uv(a, b, side):
    """Vanilla's own uv for the face's place, moved by whole tiles into the picture."""
    x, y, z = a
    X, Y, Z = b
    p = {"west": [z, 16 - Y, Z, 16 - y], "east": [16 - Z, 16 - Y, 16 - z, 16 - y], "down": [x, 16 - Z, X, 16 - z],
         "up": [x, z, X, Z], "north": [16 - X, 16 - Y, 16 - x, 16 - y], "south": [x, 16 - Y, X, 16 - y]}[side]
    for i in (0, 1):
        d = p[i + 2] - p[i]
        p[i] = min(p[i] % 16, 16 - d)
        p[i + 2] = p[i] + d
    return [round(v, 3) for v in p]


class Kit:
    def __init__(self):
        self.solids, self.drawn = [], []

    # ---- solids ----

    def box(self, x, y, z, X, Y, Z, t, glow=0, **faces):
        """A solid; {@code faces}: another material for a side (None: that side not drawn). {@code glow}: its own light."""
        assert x < X and y < Y and z < Z, (x, y, z, X, Y, Z, t)
        self._carve((x, y, z), (X, Y, Z))
        self.solids.append(((x, y, z), (X, Y, Z), t, faces, glow))
        return self

    def decal(self, x, y, z, X, Y, Z, side, t):
        """A small picture painted on: one face, nothing round it."""
        return self.box(x, y, z, X, Y, Z, t, **{s: None for s in SIDES if s != side})

    def cut(self, x, y, z, X, Y, Z):
        """An empty place in what is there."""
        self._carve((x, y, z), (X, Y, Z))
        return self

    def _carve(self, u, v):
        out = []
        for a, b, *rest in self.solids:
            if any(a[i] >= v[i] or b[i] <= u[i] for i in range(3)):
                out.append((a, b, *rest))
                continue
            a, b = list(a), list(b)
            for i in (1, 2, 0):
                if a[i] < u[i]:
                    j = list(b)
                    j[i] = u[i]
                    out.append((tuple(a), tuple(j), *rest))
                    a[i] = u[i]
                if b[i] > v[i]:
                    j = list(a)
                    j[i] = v[i]
                    out.append((tuple(j), tuple(b), *rest))
                    b[i] = v[i]
        self.solids = out

    def sq(self, x, y, z, w, h, t, **f):
        """A square block {@code w} across standing on y, its middle at x, z."""
        return self.box(x - w / 2, y, z - w / 2, x + w / 2, y + h, z + w / 2, t, **f)

    def octa(self, x, y, z, w, h, t, c=1, **f):
        """The same with its corners cut {@code c}."""
        a = w / 2
        self.box(x - a, y, z - a + c, x + a, y + h, z + a - c, t, **f)
        for j in (z - a, z + a - c):
            self.box(x - a + c, y, j, x + a - c, y + h, j + c, t, **f)
        return self

    def hoop(self, x, y, z, w, h, t, b=1, **f):
        """A square ring {@code b} thick."""
        a = w / 2
        for j in (z - a, z + a - b):
            self.box(x - a, y, j, x + a, y + h, j + b, t, **f)
        for i in (x - a, x + a - b):
            self.box(i, y, z - a + b, i + b, y + h, z + a - b, t, **f)
        return self

    def legs(self, x, z, y, h, t, w=2, **f):
        for i in (x, 16 - x - w):
            for j in (z, 16 - z - w):
                self.box(i, y, j, i + w, y + h, j + w, t, **f)
        return self

    def lying(self, z, Z, r, t, side=None, cy=8, **f):
        """A round along z about x 8: a cask's length. {@code side}: the material of its east and west faces, whose
        boards lie the other way in the picture."""
        p, q = r * 0.46, r * 0.8
        p, q = round(p * 2) / 2, round(q * 2) / 2
        f = dict({"east": side, "west": side} if side else {}, **f)
        for hw, y0, y1 in ((r, cy - p, cy + p), (q, cy - q, cy - p), (q, cy + p, cy + q), (p, cy - r, cy - q), (p, cy + q, cy + r)):
            self.box(8 - hw, y0, z, 8 + hw, y1, Z, t, **f)
        return self

    def hollow(self, z, Z, r, cy=8):
        """The round's place, cut."""
        p, q = round(r * 0.46 * 2) / 2, round(r * 0.8 * 2) / 2
        for hw, y0, y1 in ((r, cy - p, cy + p), (q, cy - q, cy + q), (p, cy - r, cy + r)):
            self.cut(8 - hw, y0, z, 8 + hw, y1, Z)
        return self

    def cask(self, wood, head, lengths, hoops, rim="beam"):
        """A cask along z: {@code lengths} (from, to, radius), the widest last; {@code hoops} (z, radius) and their
        mirrors; its heads a pixel in from its ends. {@code wood}: with _up and _side, its staves seen from above and from a side."""
        bands = [(z, z + 1, r) for z, r in hoops] + [(15 - z, 16 - z, r) for z, r in hoops]
        ends = sorted({z for a, b, _ in [*lengths, *bands] for z in (a, b)})
        runs = []  # end to end along it, a stretch of one round each: a cellar of casks is drawn in as few boxes as may be
        for a, b in zip(ends, ends[1:]):
            hoop = next((r for u, v, r in bands if u <= a and b <= v), None)
            what = (hoop, "hoop") if hoop else (max(r for u, v, r in lengths if u <= a and b <= v), wood)
            if runs and runs[-1][2] == what:
                runs[-1] = (runs[-1][0], b, what)
            else:
                runs.append((a, b, what))
        for a, b, (r, t) in runs:
            if t == wood:
                self.lying(a, b, r, t + "_up", t + "_side", north=rim, south=rim)
            else:
                self.lying(a, b, r, t)
        z0, z1, r = lengths[0]
        self.hollow(z0, z0 + 1, r - 1).hollow(z1 - 1, z1, r - 1)
        return self.lying(z0 + 1, z0 + 1.5, r - 1, head).lying(z1 - 1.5, z1 - 1, r - 1, head)

    def window(self, x0, y0, x1, y1, z, frame, deep=1, back="black", side=None):
        """
        A sight glass in a body whose front is at z: a frame a pixel deep, its pane, and the dark behind it; the renderer
        draws the liquid between the two (client/MachineClient's glass).
        """
        self.box(x0, y0, z - 1, x1, y1, z + 0.1, frame, **(side or {}))
        self.cut(x0 + 1, y0 + 1, z - 1, x1 - 1, y1 - 1, z - 1 + deep)
        self.box(x0 + 1, y0 + 1, z - 1 + deep, x1 - 1, y1 - 1, z + deep, back)
        self.solids.append(((x0 + 1, y0 + 1, z - 0.8), (x1 - 1, y1 - 1, z - 0.7), "nookcask:block/window_glass",
                            {s: None for s in SIDES if s != "north"}, 0))
        return self

    def draw(self, side, u, v, rows, legend, at=None):
        """A drawing on a painted side (paint.Picture): its upper left corner {@code u} from the left and {@code v} up from the ground, as one
        stands before that side; on a top, {@code v} from the back. {@code at}: only on the plane there."""
        ox = -16 if side in ("north", "east") else 0
        self.drawn.append(paint.Picture(side, u + ox, v if side == "up" else -v if side != "down" else v - 16, rows, legend, at))
        return self

    def bolts(self, side, v, us, at=None, light=2):
        """A row of bolt heads: a lit pixel, and its shadow under it."""
        for u in us:
            self.draw(side, u, v, ["o", "x"], {"o": light, "x": -1}, at)
        return self

    def gauge(self, x, y, z, deep, body="brass", marks=("www", "wkw", "wwr")):
        """A round gauge five pixels across, its front at z: a brass ring round a pale face, its needle the renderer's."""
        self.box(x, y + 1, z, x + 5, y + 4, z + deep, body).box(x + 1, y, z, x + 4, y + 5, z + deep, body)
        self.draw("north", 16 - x - 4, y + 4, marks, {"w": "f3ead6", "k": "8a7a66", "r": "c0453a", "g": "4e8a5c"}, z)
        return self

    # ---- the model ----

    def _hidden(self, i, side):
        """Whether other solids stand against the whole of the face: one of them, or several side by side."""
        a, b, own = self.solids[i][:3]
        ax, end = AXIS[side]
        at = b[ax] if end else a[ax]
        p, q = (o for o in range(3) if o != ax)
        against = [(c[p], c[q], d[p], d[q]) for j, (c, d, t, *_) in enumerate(self.solids)
                   if j != i and (t not in TRANSPARENT or own in TRANSPARENT) and "window_glass" not in t and (c[ax] if end else d[ax]) == at
                   and c[p] < b[p] and d[p] > a[p] and c[q] < b[q] and d[q] > a[q]]
        # the face parted at their edges: each piece of it lies behind one of them, or is seen
        ps, qs = (sorted({a[o], b[o], *(v for c in against for v in (c[k], c[k + 2]) if a[o] < v < b[o])}) for k, o in enumerate((p, q)))
        return all(any(c[0] <= p0 and c[2] >= p1 and c[1] <= q0 and c[3] >= q1 for c in against)
                   for p0, p1 in zip(ps, ps[1:]) for q0, q1 in zip(qs, qs[1:]))

    def _wide(self, side, m, a, b):
        """From where to where a material reaches on a side, at the height of the face a..b: what its sheen runs across."""
        right, down, _ = paint.SIDES[side]
        v0, v1 = paint.span(a, b, down)
        on = [paint.span(c, d, right) for c, d, t, faces, _ in self.solids
              if faces.get(side, t) == m and paint.span(c, d, down)[0] < v1 - 0.01 and paint.span(c, d, down)[1] > v0 + 0.01]
        return min(u for u, _ in on), max(u for _, u in on)

    def elements(self, y0=0, y1=32, sheet=None):
        out = []
        solids = paint.Solids([s[:2] for s in self.solids if s[2] not in TRANSPARENT and "window_glass" not in s[2]]) if sheet else None
        for i, (a, b, t, faces, glow) in enumerate(self.solids):
            lo, hi = max(a[1], y0), min(b[1], y1)
            if lo >= hi:
                continue
            a2, b2 = (a[0], lo - y0, a[2]), (b[0], hi - y0, b[2])
            made = {}
            for side in SIDES:
                m = faces.get(side, t)
                if m is None or side == "up" and hi < b[1] or side == "down" and lo > a[1] or self._hidden(i, side):
                    continue
                if sheet and m in paint.M:
                    u, v = (a[0], lo, a[2]), (b[0], hi, b[2])
                    px, (ua, va) = paint.face(side, u, v, m, solids, self._wide(side, m, u, v), self.drawn)
                    piece = paint.sheet(sheet).add(px)
                    (r0, r1), (d0, d1) = (paint.span(u, v, way) for way in paint.SIDES[side][:2])
                    made[side] = {"uv": ("painted", sheet, piece, r0 - ua, d0 - va, r1 - ua, d1 - va), "texture": "#" + sheet}
                    if m in paint.TINTED:
                        made[side]["tintindex"] = paint.TINTED[m]
                    self._used[sheet] = paint.texture(sheet)
                    continue
                made[side] = {"uv": [0, 0, *DECALS[m]] if m in DECALS else _uv(a2, b2, side), "texture": "#" + m.split("/")[-1].split(":")[-1]}
                self._used[m.split("/")[-1].split(":")[-1]] = ref(m)
            if made:
                e = {"from": [round(v, 3) for v in a2], "to": [round(v, 3) for v in b2], "faces": made}
                if glow:
                    e["light_emission"] = glow
                out.append(e)
        return out

    def model(self, render=None, ambient=True, y0=0, y1=32, particle=None, sheet=None, **extra):
        self._used = {}
        elements = self.elements(y0, y1, sheet)
        textures = dict(self._used)
        textures["particle"] = ref(particle) if particle else ref(next(s[2] for s in self.solids if s[2] not in TRANSPARENT or len(self.solids) == 1))
        if render is None and any("window_glass" in t for t in textures.values()):
            render = "minecraft:cutout"
        m = {"parent": "minecraft:block/block", "textures": textures, "elements": elements}
        if render:
            m["render_type"] = render
        if not ambient:
            m["ambientocclusion"] = False
        m.update(extra)
        return m

    def halves(self, **kw):
        """The two blocks of a tall machine."""
        return self.model(y0=0, y1=16, **kw), self.model(y0=16, y1=32, **kw)


def side_crank(face_x, sheet, reach=6):
    """A handle on the east side, turning on the block's middle line (y 8, z 8) as a motor's shaft would: a hub on the
    machine's face at {@code face_x}, a brass arm up, the grip out to the side; painted on its machine's picture."""
    k = Kit()
    k.box(face_x, 7.05, 7.05, face_x + 1, 8.95, 8.95, "iron")  # (a hair in: the Tea Roller's table ends at y 9 too)
    k.box(face_x + 1, 7, 7.5, face_x + 2, 8 + reach, 8.5, "brass").box(face_x + 1, 7, 7, face_x + 2, 9, 9, "brass")
    k.box(face_x + 2, 6 + reach, 7, face_x + 3, 8 + reach, 9, "dark")
    return k.model(sheet=sheet)


def heap(x0, y0, z0, x1, y1, z1, texture, bumps=()):
    """What is in a machine, as a part of its own, drawn only while it is there; {@code bumps}: where it stands higher, each (x, z, X, Z, by
    how much) - a heap is not a slab."""
    k = Kit().box(x0, y0, z0, x1, y1, z1, texture, down=None)
    for x, z, X, Z, more in bumps:
        k.box(x, y1, z, X, y1 + more, Z, texture, down=None)
    return k.model()
