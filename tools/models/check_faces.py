"""Finds faces that flicker: two of one model lying in one plane, looking the same way and overlapping, with different
pixels there - the graphics card draws now the one, now the other (the user, 2026-12-20, of the Samovar and the
roaster: 「上の方がなんかチカチカしてる」). Two faces showing the same pixel where they overlap do no harm and are not told.

Run from the mod root:  python tools/models/check_faces.py [name ...]   (exit code 1 when one is found)
"""
import itertools
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import zrender as z  # noqa: E402

MODELS = z.MOD / "src/main/resources/assets/nookcask/models/block" if hasattr(z, "MOD") else \
    Path(__file__).resolve().parents[2] / "src/main/resources/assets/nookcask/models/block"
NEAR = 0.02  # planes nearer than this, in pixels, fight as one does with itself


def default_uv(face, a, b):
    """The game's own uv for a face without one (from where it is)."""
    return {"down": [a[0], 16 - b[2], b[0], 16 - a[2]], "up": [a[0], a[2], b[0], b[2]],
            "north": [16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]], "south": [a[0], 16 - b[1], b[0], 16 - a[1]],
            "west": [a[2], 16 - b[1], b[2], 16 - a[1]], "east": [16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]]}[face]


def across(face, a, b, p):
    """How far along the face's own u and v the point p lies, 0 to 1 each."""
    x, y, zz = p
    def f(v, lo, hi):
        return (v - lo) / (hi - lo) if hi > lo else 0
    return {"down": (f(x, a[0], b[0]), 1 - f(zz, a[2], b[2])), "up": (f(x, a[0], b[0]), f(zz, a[2], b[2])),
            "north": (1 - f(x, a[0], b[0]), 1 - f(y, a[1], b[1])), "south": (f(x, a[0], b[0]), 1 - f(y, a[1], b[1])),
            "west": (f(zz, a[2], b[2]), 1 - f(y, a[1], b[1])), "east": (1 - f(zz, a[2], b[2]), 1 - f(y, a[1], b[1]))}[face]


def texel(tex, spec, face, a, b, p):
    uv = spec.get("uv") or default_uv(face, a, b)
    u, v = across(face, a, b, p)
    turn = spec.get("rotation", 0)
    for _ in range(turn // 90):
        u, v = v, 1 - u
    return (z.resolve(tex, spec["texture"]), round(uv[0] + (uv[2] - uv[0]) * u, 2), round(uv[1] + (uv[3] - uv[1]) * v, 2))


def fights(ref):
    tex, elements = z.load_model(ref)
    by_plane = {}
    for i, e in enumerate(elements):
        a, b = e["from"], e["to"]
        turned = repr(e["rotation"]) if "rotation" in e else ""
        for face, spec in e["faces"].items():
            n = z.NORMAL[face]
            axis = [k for k in range(3) if n[k]][0]
            by_plane.setdefault((face, turned), []).append((b[axis] if n[axis] > 0 else a[axis], axis, a, b, spec, i))
    found = []
    for (face, _), faces in by_plane.items():
        for (c1, axis, a1, b1, s1, i1), (c2, _, a2, b2, s2, i2) in itertools.combinations(faces, 2):
            if i1 == i2 or abs(c1 - c2) >= NEAR:
                continue
            lo = [max(p, q) for p, q in zip(a1, a2)]
            hi = [min(p, q) for p, q in zip(b1, b2)]
            o = [k for k in range(3) if k != axis]
            if any(hi[k] - lo[k] < 0.02 for k in o):
                continue
            def at(f):
                p = [l + (h - l) * f for l, h in zip(lo, hi)]
                p[axis] = c1
                return p
            if all(texel(tex, s1, face, a1, b1, at(f)) == texel(tex, s2, face, a2, b2, at(f)) for f in (0.21, 0.77)):
                continue
            found.append((face, round(c1, 2), [round(v, 2) for v in lo], [round(v, 2) for v in hi], z.resolve(tex, s1["texture"]).split("/")[-1],
                          z.resolve(tex, s2["texture"]).split("/")[-1]))
    return found


def main():
    names = sys.argv[1:] or sorted(p.stem for p in MODELS.glob("*.json"))
    bad = 0
    for name in names:
        try:
            found = fights(f"nookcask:block/{name}")
        except (KeyError, FileNotFoundError, TypeError):
            continue  # a template without its textures, or a parent of vanilla's that is no model of boxes
        if found:
            bad += 1
            print(f"{name}: {len(found)}")
            for f in found[:6]:
                print("   ", *f)
    print(f"{len(names)} models, {bad} with faces fighting" if bad else f"ok: no faces fight in {len(names)} models")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
