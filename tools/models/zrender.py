"""Block models drawn offline with a depth buffer, for looking at a machine before (or without) the game client: an
orthographic view of the model's elements, each face textured from its uv (vanilla's default uv when it gives none, its
rotation applied), element rotations applied, cut out where its texture is clear, and shaded as the game shades a block
(top 1.0, north and south 0.8, east and west 0.6, bottom 0.5). Every pixel keeps the nearest face, so a model's boxes
cross and hide one another as they do in the game; ambient occlusion, tints and light from emissive faces are left out.
A sketch to check shapes and proportions with, not the game: the real look is the client's.

Our textures and models come from src/main/resources; Nookworks' from its published jar in libs/; vanilla's out of the
patched game jar of the Nookworks checkout beside this one (read, never copied out).

    python tools/models/zrender.py OUT.png MODEL[@x,y,z[,yrot]] ... [--from AZIMUTH ELEVATION] [--scale PX] [--grey]

A model is a model id (nookcask:block/samovar); @x,y,z sets it that many blocks off, yrot turns it as a blockstate's
"y" does. --from: the side it is seen from, in degrees round from the north (0: from the north, which a machine facing
north shows its front to; 90: from the east) and above the horizon. --scale: pixels a model pixel.
"""
import argparse
import io
import json
import math
import re
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

MOD = Path(__file__).resolve().parents[2]
OURS = MOD / "src/main/resources/assets"
NOOKWORKS_JAR = MOD / "libs/nookworks-1.19.0.jar"
# vanilla's textures, read from the patched game jar of this checkout's build (else of the main checkout's or Nookworks', which a copy of this one
# stands beside), never copied out
NEO = re.search(r"^neo_version=(\S+)", (MOD / "gradle.properties").read_text(encoding="utf-8"), re.M)[1]
BESIDE = next(p for p in MOD.parents if (p / "mine_mod").is_dir())
GAME_JARS = [jar for folder in (MOD, BESIDE / "nook_drink/mod", BESIDE / "mine_mod")
             if (jar := folder / f"build/moddev/artifacts/minecraft-patched-{NEO}.jar").exists()]
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}
NORMAL = {"up": (0, 1, 0), "down": (0, -1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
_jars = {}


def _jar(path):
    if path not in _jars:
        _jars[path] = zipfile.ZipFile(path)
    return _jars[path]


def read(namespace, path):
    file = OURS / namespace / path
    if file.exists():
        return file.read_bytes()
    jars = [NOOKWORKS_JAR] if namespace == "nookworks" else GAME_JARS[:1]
    for jar in jars:
        try:
            return _jar(jar).read(f"assets/{namespace}/{path}")
        except KeyError:
            pass
    raise FileNotFoundError(f"{namespace}:{path}")


def split(ref):
    if ":" in ref:
        ns, path = ref.split(":", 1)
        return ns, path
    return "minecraft", ref


def load_model(ref):
    """The model's elements and textures, its parents followed."""
    ns, path = split(ref)
    data = json.loads(read(ns, f"models/{path}.json"))
    textures, elements = {}, None
    if "parent" in data:
        textures, elements = load_model(data["parent"])
        textures = dict(textures)
    textures.update(data.get("textures", {}))
    if "elements" in data:
        elements = data["elements"]
    return textures, elements or []


def resolve(textures, name):
    for _ in range(10):
        if not name.startswith("#"):
            return name
        name = textures.get(name[1:], "")
    return ""


_tex_cache = {}


def texture(ref):
    if ref not in _tex_cache:
        ns, path = split(ref)
        img = Image.open(io.BytesIO(read(ns, f"textures/{path}.png"))).convert("RGBA")
        img = img.crop((0, 0, img.width, min(img.width, img.height)))  # an animated strip: its first frame
        _tex_cache[ref] = np.asarray(img).astype(np.float32)
    return _tex_cache[ref]


def default_uv(frm, to, face):
    x1, y1, z1 = frm
    x2, y2, z2 = to
    return {"down": [x1, 16 - z2, x2, 16 - z1], "up": [x1, z1, x2, z2], "north": [16 - x2, 16 - y2, 16 - x1, 16 - y1],
            "south": [x1, 16 - y2, x2, 16 - y1], "west": [z1, 16 - y2, z2, 16 - y1], "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1]}[face]


def corners(frm, to, face):
    """The face's corner at its texture's top left, and its steps along u and along v, in model space."""
    x1, y1, z1 = frm
    x2, y2, z2 = to
    return {
        "north": ((x2, y2, z1), (x1 - x2, 0, 0), (0, y1 - y2, 0)),
        "south": ((x1, y2, z2), (x2 - x1, 0, 0), (0, y1 - y2, 0)),
        "west": ((x1, y2, z1), (0, 0, z2 - z1), (0, y1 - y2, 0)),
        "east": ((x2, y2, z2), (0, 0, z1 - z2), (0, y1 - y2, 0)),
        "up": ((x1, y2, z1), (x2 - x1, 0, 0), (0, 0, z2 - z1)),
        "down": ((x1, y1, z2), (x2 - x1, 0, 0), (0, 0, z1 - z2)),
    }[face]


def rot_matrix(axis, degrees):
    a = math.radians(degrees)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == "y":
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def faces_of(ref, offset=(0, 0, 0), yrot=0):
    """Every face of the model as (points origin, u-step end, v-step end in world pixels, normal, texture, uv, rotation)."""
    textures, elements = load_model(ref)
    out = []
    turn = rot_matrix("y", -yrot)  # a blockstate's y turns clockwise seen from above
    centre = np.array([8.0, 8.0, 8.0])
    base = np.array(offset, dtype=float) * 16
    for e in elements:
        frm, to = e["from"], e["to"]
        rot = e.get("rotation")
        if rot:
            m = rot_matrix(rot["axis"], rot["angle"])
            origin = np.array(rot["origin"], dtype=float)
        for name, spec in e.get("faces", {}).items():
            o, du, dv = corners(frm, to, name)
            pts = [np.array(o, float), np.array(o, float) + du, np.array(o, float) + dv]
            n = np.array(NORMAL[name], float)
            if rot:
                pts = [m @ (p - origin) + origin for p in pts]
                n = m @ n
            pts = [turn @ (p - centre) + centre + base for p in pts]
            n = turn @ n
            ref_t = resolve(textures, spec.get("texture", ""))
            if not ref_t:
                continue
            uv = spec.get("uv") or default_uv(frm, to, name)
            out.append((pts, n, ref_t, uv, spec.get("rotation", 0) % 360))
    return out


def render(scene, azimuth=30.0, elevation=30.0, scale=12, size=None, centre=None):
    """{@code scene}: (model id, offset in blocks, y turn) each; seen from {@code azimuth} degrees round from the north
    towards the east and {@code elevation} above."""
    faces = []
    for ref, offset, yrot in scene:
        faces += faces_of(ref, offset, yrot)
    az, el = math.radians(azimuth), math.radians(elevation)
    d = np.array([math.sin(az) * math.cos(el), math.sin(el), -math.cos(az) * math.cos(el)])  # towards the camera
    right = np.array([-math.cos(az), 0.0, -math.sin(az)])  # the viewer's right, looking towards -d
    up = np.cross(d, right)
    up = -up if up[1] < 0 else up
    pts_all = np.array([p for f in faces for p in f[0]])
    if centre is None:
        centre = (pts_all.min(axis=0) + pts_all.max(axis=0)) / 2
    sx = (pts_all - centre) @ right
    sy = (pts_all - centre) @ up
    if size is None:
        w = int((sx.max() - sx.min()) * scale) + 2 * scale
        h = int((sy.max() - sy.min()) * scale) + 2 * scale
    else:
        w, h = size
    cx, cy = w / 2 - (sx.max() + sx.min()) / 2 * scale, h / 2 + (sy.max() + sy.min()) / 2 * scale
    colour = np.zeros((h, w, 4), np.float32)
    depth = np.full((h, w), -1e9, np.float32)
    ys, xs = np.mgrid[0:h, 0:w]
    px = xs + 0.5
    py = ys + 0.5
    for pts, n, ref_t, uv, rotation in faces:
        if n @ d <= 1e-6:
            continue
        tex = texture(ref_t)
        ky, kx = tex.shape[0] / 16, tex.shape[1] / 16
        scr = [(cx + (p - centre) @ right * scale, cy - (p - centre) @ up * scale, (p - centre) @ d) for p in pts]
        (ox, oy, oz), (ux, uy, uz), (vx, vy, vz) = scr
        ax, ay, az_ = ux - ox, uy - oy, uz - oz
        bx, by, bz = vx - ox, vy - oy, vz - oz
        det = ax * by - ay * bx
        if abs(det) < 1e-9:
            continue
        x0 = int(max(0, math.floor(min(ox, ux, vx, ux + bx))))
        x1 = int(min(w, math.ceil(max(ox, ux, vx, ux + bx)) + 1))
        y0 = int(max(0, math.floor(min(oy, uy, vy, uy + by))))
        y1 = int(min(h, math.ceil(max(oy, uy, vy, uy + by)) + 1))
        if x0 >= x1 or y0 >= y1:
            continue
        qx = px[y0:y1, x0:x1] - ox
        qy = py[y0:y1, x0:x1] - oy
        s = (qx * by - qy * bx) / det
        t = (ax * qy - ay * qx) / det
        inside = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        if not inside.any():
            continue
        z = oz + s * az_ + t * bz
        if rotation == 90:
            s, t = t, 1 - s
        elif rotation == 180:
            s, t = 1 - s, 1 - t
        elif rotation == 270:
            s, t = 1 - t, s
        u = uv[0] + np.clip(s, 0, 0.9999) * (uv[2] - uv[0])
        v = uv[1] + np.clip(t, 0, 0.9999) * (uv[3] - uv[1])
        tu = np.clip(np.floor(u * kx - (1e-4 if uv[2] < uv[0] else 0)), 0, tex.shape[1] - 1).astype(int)
        tv = np.clip(np.floor(v * ky - (1e-4 if uv[3] < uv[1] else 0)), 0, tex.shape[0] - 1).astype(int)
        texel = tex[tv, tu]
        keep = inside & (texel[..., 3] >= 128) & (z > depth[y0:y1, x0:x1])
        if not keep.any():
            continue
        shade = min(1.0, n[0] ** 2 * 0.6 + n[1] ** 2 * (1.0 if n[1] > 0 else 0.5) + n[2] ** 2 * 0.8)
        rgb = texel[..., :3] * shade
        region = colour[y0:y1, x0:x1]
        region[keep, :3] = rgb[keep]
        region[keep, 3] = 255
        depth[y0:y1, x0:x1][keep] = z[keep]
    return Image.fromarray(colour.astype(np.uint8), "RGBA")


def parse(spec):
    if "@" not in spec:
        return spec, (0, 0, 0), 0
    ref, where = spec.split("@", 1)
    parts = [float(v) for v in where.split(",")]
    return ref, tuple(parts[:3]), int(parts[3]) if len(parts) > 3 else 0


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("out")
    parser.add_argument("models", nargs="+")
    parser.add_argument("--from", dest="view", nargs=2, type=float, default=(30, 30))
    parser.add_argument("--scale", type=int, default=12)
    parser.add_argument("--grey", action="store_true")
    args = parser.parse_args()
    img = render([parse(m) for m in args.models], args.view[0], args.view[1], args.scale)
    if args.grey:
        bg = Image.new("RGBA", img.size, (139, 139, 139, 255))
        bg.alpha_composite(img)
        img = bg
    img.save(args.out)


if __name__ == "__main__":
    main()
