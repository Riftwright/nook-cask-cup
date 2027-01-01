"""The plants' models, blockstates and item model definitions (dev.nookcask.registry.DrinkCrops); their textures come
from tools/textures/gen_crop_textures.py, whose notes say where each sits. Vanilla's own textures are referenced by name
(the posts' and poles' wood, the wires' iron). The shapes in the block classes follow these numbers.

- Barley: vanilla's crop model, a texture to each age.
- Hops: a pole two pixels thick (stripped spruce) through both halves; the bine on four planes round it three pixels
  out; the top wire from pole to pole for each tie of the upper half. Hops grow only on farmland, so the whole plant
  sits a pixel down, on its surface, as vanilla's crops do.
- The trellis: a post three pixels square and the wires between two of them; grapevines on it, along their wires: the
  wires themselves, a cutting and a young vine on crossed planes, the trunk and its arms in boxes of bark, the leaves on
  see-through planes each side of the row, the bunches hanging under them.
- Coffee: a seedling and a young shrub on four planes through the middle; grown, a trunk two pixels square, the branches
  on crossed planes through it and the leaves on four planes round it, turned one of four ways by where it stands (both
  halves alike: vanilla's tall plants share their seed).
- Tea: a seedling and a young bush on crossed planes; grown, a clipped mound 13 px high and 14 across at its foot,
  drawn in three tiers that step in toward its top (TEA_TIERS), an arm of each tier to the edge for each grown bush
  beside it, so a row is one rounded hedge, and the corner between two arms filled, so a field of them is one mound
  with no pit where four meet; flushing, its tops pale and shoots standing on the highest.
- Cork oak: logs and wood as vanilla's oak; the stripped log's three looks by its regrowth; leaves, sapling, potted.

Run from the mod root:  python tools/models/gen_crop_models.py
"""
import json
from pathlib import Path

MOD = Path(__file__).resolve().parents[2]
ASSETS = MOD / "src/main/resources/assets/nookcask"
NS = "nookcask"
VARIETIES = ("cabernet_sauvignon", "merlot", "chardonnay")
DIRS = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
CUTOUT = "minecraft:cutout"
WIRE = "minecraft:block/iron_block"  # its edge pixels, a galvanised grey
WIRE_UV = [0, 7, 0.5, 7.5]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((json.dumps(data, indent=2) + "\n").encode("utf-8"))


def model(name, data):
    write(ASSETS / f"models/block/{name}.json", data)
    return f"{NS}:block/{name}"


def tex(name):
    return f"{NS}:block/{name}"


def box(frm, to, faces, texture, uv=None, extra=None):
    """An element with the named faces all in one texture; uv left to the game (taken from where the face is) unless
    given as a dict of face to uv."""
    out = {"from": frm, "to": to, "faces": {}}
    for f in faces:
        face = {"texture": texture}
        if uv and f in uv:
            face["uv"] = uv[f]
        out["faces"][f] = face
    if extra:
        out.update(extra)
    return out


def plane_x(x, y0, y1, z0=0, z1=16, texture="#plant", v=None):
    """A plane square to the x axis at x, both faces, lit as a plant. Its texture rows {@code v} (from, to): by
    default those where it stands (16 - y1 to 16 - y0), as the game would take them; its columns where it spans."""
    v0, v1 = v if v else (16 - y1, 16 - y0)
    return {"from": [x, y0, z0], "to": [x, y1, z1], "shade_direction_override": "up",
            "faces": {"west": {"uv": [z0, v0, z1, v1], "texture": texture},
                      "east": {"uv": [z1, v0, z0, v1], "texture": texture}}}


def plane_z(z, y0, y1, x0=0, x1=16, texture="#plant", v=None):
    v0, v1 = v if v else (16 - y1, 16 - y0)
    return {"from": [x0, y0, z], "to": [x1, y1, z], "shade_direction_override": "up",
            "faces": {"north": {"uv": [x1, v0, x0, v1], "texture": texture},
                      "south": {"uv": [x0, v0, x1, v1], "texture": texture}}}


def cross_at(cx, cz, half_width, y0=0, y1=16, texture="#plant"):
    """Vanilla's crossed planes, but centred on (cx, cz) and {@code half_width} each way along the diagonal; the
    texture's middle columns on the centre line, a texel to a pixel."""
    u0, u1 = 8 - half_width, 8 + half_width
    v0 = 16 - (y1 - y0)
    out = []
    for frm, to in (([cx - half_width, y0, cz], [cx + half_width, y1, cz]), ([cx, y0, cz - half_width], [cx, y1, cz + half_width])):
        faces = ({"north": {"uv": [u0, v0, u1, 16], "texture": texture}, "south": {"uv": [u0, v0, u1, 16], "texture": texture}}
                 if frm[2] == to[2] else
                 {"west": {"uv": [u0, v0, u1, 16], "texture": texture}, "east": {"uv": [u0, v0, u1, 16], "texture": texture}})
        out.append({"from": frm, "to": to, "shade_direction_override": "up",
                    "rotation": {"origin": [cx, 8, cz], "axis": "y", "angle": 45, "rescale": False},
                    "faces": faces})
    return out


def plant_model(name, elements, textures):
    return model(name, {"ambientocclusion": False, "render_type": CUTOUT, "textures": textures, "elements": elements})


def variants(block, table):
    write(ASSETS / f"blockstates/{block}.json", {"variants": {k: {"model": v} if isinstance(v, str) else v for k, v in table.items()}})


def multipart(block, parts):
    write(ASSETS / f"blockstates/{block}.json", {"multipart": parts})


def part(when, model_name, y=0, uvlock=False):
    apply = {"model": model_name}
    if y:
        apply["y"] = y
    if uvlock:
        apply["uvlock"] = True
    return {"when": when, "apply": apply}


# ---- barley ----

def barley():
    table = {}
    for age in range(8):
        table[f"age={age}"] = model(f"barley_stage{age}", {"parent": "minecraft:block/crop", "render_type": CUTOUT,
                                                           "textures": {"crop": tex(f"barley_stage{age}")}})
    variants("barley", table)


# ---- hops ----

def hops():
    pole = "minecraft:block/stripped_spruce_log"
    sides = ("north", "east", "south", "west")
    lower_pole = model("hop_bine_pole", {"textures": {"particle": pole, "pole": pole}, "elements": [
        box([7, -1, 7], [9, 15, 9], sides, "#pole", uv={f: [7, 0, 9, 16] for f in sides})]})
    upper_pole = model("hop_bine_pole_top", {"textures": {"particle": pole, "pole": pole, "top": "minecraft:block/stripped_spruce_log_top"},
                                             "elements": [box([7, -1, 7], [9, 15, 9], sides, "#pole", uv={f: [7, 0, 9, 16] for f in sides}),
                                                          box([7, -1, 7], [9, 15, 9], ("up",), "#top", uv={"up": [7, 7, 9, 9]})]})
    planes = model("hop_bine_planes", {"ambientocclusion": False, "render_type": CUTOUT, "textures": {"particle": "#bine"},
                                       "elements": [plane_z(z, -1, 15, texture="#bine", v=(0, 16)) for z in (5, 11)]
                                                   + [plane_x(x, -1, 15, texture="#bine", v=(0, 16)) for x in (5, 11)]})
    wire = model("hop_bine_wire", {"textures": {"particle": WIRE, "wire": WIRE}, "elements": [
        box([7.75, 14, 0], [8.25, 14.5, 7], ("east", "west", "up", "down"), "#wire",
            uv={f: WIRE_UV for f in ("east", "west", "up", "down")})]})
    parts = [part({"half": "lower"}, lower_pole), part({"half": "upper"}, upper_pole)]
    for age in range(6):
        parts.append(part({"half": "lower", "age": str(age)}, model(f"hop_bine_lower_{age}", {"parent": planes, "textures": {"bine": tex(f"hop_bine_lower_{age}")}})))
    for age in range(2, 6):
        parts.append(part({"half": "upper", "age": str(age)}, model(f"hop_bine_upper_{age}", {"parent": planes, "textures": {"bine": tex(f"hop_bine_upper_{age}")}})))
    for d, y in DIRS:
        parts.append(part({"half": "upper", d: "true"}, wire, y))
    multipart("hop_bine", parts)
    # the pole by itself, set up before the rhizome is planted, and its wire
    multipart("hop_pole", [part({"half": "lower"}, lower_pole), part({"half": "upper"}, upper_pole)]
              + [part({"half": "upper", d: "true"}, wire, y) for d, y in DIRS])


# ---- the trellis and the grapevines on it ----

FRUIT_WIRE = 9       # up the lower half: the wire a vine's arms lie along
SHOOT_WIRES = (4, 11)  # up the upper half: the two its shoots are tied up between
ROW_TURN = {"z": 0, "x": 90}  # everything along the wires is built running north to south


def wire_box(y, z0, z1):
    return box([7.75, y - 0.25, z0], [8.25, y + 0.25, z1], ("east", "west", "up", "down"), "#wire",
               uv={f: WIRE_UV for f in ("east", "west", "up", "down")})


def trellis():
    """The post (three pixels square, two blocks tall, its cap let in a pixel) and its ties - the wires of the next
    block drawn on to it - and the wires by themselves."""
    wood, end = "minecraft:block/stripped_spruce_log", "minecraft:block/stripped_spruce_log_top"
    sides = ("north", "east", "south", "west")
    t = {"particle": wood, "post": wood, "top": end}
    lower = model("trellis_post", {"textures": t, "elements": [
        box([6.5, 0, 6.5], [9.5, 16, 9.5], sides + ("down",), "#post",
            uv={**{f: [6, 0, 9, 16] for f in sides}, "down": [6, 6, 9, 9]})]})
    upper = model("trellis_post_top", {"textures": t, "elements": [
        box([6.5, 0, 6.5], [9.5, 15, 9.5], sides, "#post", uv={f: [6, 1, 9, 16] for f in sides}),
        box([6.5, 0, 6.5], [9.5, 15, 9.5], ("up",), "#top", uv={"up": [6, 6, 9, 9]})]})
    ties = {half: model(f"trellis_post_tie_{half}", {"textures": {"particle": WIRE, "wire": WIRE},
                                                     "elements": [wire_box(h, 0, 6.5) for h in heights]})
            for half, heights in (("lower", (FRUIT_WIRE,)), ("upper", SHOOT_WIRES))}
    parts = [part({"half": "lower"}, lower), part({"half": "upper"}, upper)]
    for d, y in DIRS:
        parts += [part({"half": half, d: "true"}, ties[half], y) for half in ("lower", "upper")]
    multipart("trellis_post", parts)
    wires = {half: model(f"trellis_wires_{half}", {"textures": {"particle": WIRE, "wire": WIRE},
                                                   "elements": [wire_box(h, 0, 16) for h in heights]})
             for half, heights in (("lower", (FRUIT_WIRE,)), ("upper", SHOOT_WIRES))}
    variants("trellis_wires", {f"axis={axis},half={half}": {"model": wires[half], **({"y": y} if y else {})}
                               for axis, y in ROW_TURN.items() for half in ("lower", "upper")})
    return wires


def grapevines(wires):
    """A vine on its wires: the trunk, gnarled, in three pieces none straight over the other; its two arms along the
    fruiting wire; the leaves on planes either side of the row and one between them, so the light and the wires show
    through them as through a leaf block; the bunches hanging under them on both sides."""
    bark = tex("grapevine_bark")
    walls = ("north", "east", "south", "west")
    m = {}
    for stem, height in (("cutting", 11), ("young", 16)):
        m[stem] = plant_model(f"grapevine_{stem}", cross_at(8, 8, 6, 0, height, texture="#plant"),
                              {"particle": tex(f"grapevine_{stem}"), "plant": tex(f"grapevine_{stem}")})

    def wood(frm, to, faces=walls + ("up", "down")):
        (x0, y0, z0), (x1, y1, z1) = frm, to
        up = {f: [z0 if f in ("east", "west") else x0, 16 - y1, z1 if f in ("east", "west") else x1, 16 - y0] for f in walls}
        return box(frm, to, faces, "#bark", uv={**up, "up": [x0, z0, x1, z1], "down": [x0, z0, x1, z1]})

    # the arms' bark runs along them: its strips lie with the wood, so the uv is turned a quarter
    arm = {"from": [7, FRUIT_WIRE - 1, 0], "to": [9, FRUIT_WIRE + 1, 16], "faces": {
        "east": {"uv": [3, 0, 5, 16], "rotation": 90, "texture": "#bark"}, "west": {"uv": [3, 0, 5, 16], "rotation": 90, "texture": "#bark"},
        "up": {"uv": [6, 0, 8, 16], "texture": "#bark"}, "down": {"uv": [6, 0, 8, 16], "texture": "#bark"}}}
    m["trunk"] = model("grapevine_trunk", {"textures": {"particle": bark, "bark": bark}, "elements": [
        wood([6, 0, 7], [9, 3, 10]), wood([7, 3, 6], [10, 6, 9]), wood([6.5, 6, 6.5], [9.5, 8, 9.5], walls + ("down",)), arm]})

    def leaves(half, y0, y1, top=None, young=""):
        """Two sides of leaves in the light, one between them in the shade, and what is seen looking along the row."""
        outer, inner = tex(f"grapevine_leaves{young}_{half}"), tex(f"grapevine_inner{young}_{half}")
        t = {"particle": outer, "outer": outer, "inner": inner}
        elements = [plane_x(4, y0, y1, texture="#outer"), plane_x(12, y0, y1, texture="#outer"), plane_x(8, y0, y1, texture="#inner"),
                    plane_z(3, y0, y1, 4, 12, texture="#inner"), plane_z(13, y0, y1, 4, 12, texture="#inner")]
        if top is not None:
            t["top"] = tex("grapevine_leaves_top")
            elements.append({"from": [4, top, 0], "to": [12, top, 16], "shade_direction_override": "up",
                             "faces": {"up": {"uv": [4, 0, 12, 16], "texture": "#top"}, "down": {"uv": [4, 16, 12, 0], "texture": "#top"}}})
        return plant_model(f"grapevine_leaves{young}_{half}", elements, t)

    m["leaves_lower"] = leaves("lower", 6, 16)
    m["leaves_upper"] = leaves("upper", 0, 14, top=10.5)
    m["young_lower"] = leaves("lower", 6, 16, young="_young")
    m["young_upper"] = leaves("upper", 0, 7, top=4.5, young="_young")

    def bunches(texture, name):
        """Hanging under the leaves on both sides of the row, a little out from them."""
        faces = [{"from": [x, 2, 0], "to": [x, 11, 16], "shade_direction_override": "up",
                  "faces": {"west": {"uv": [0, 6, 16, 15], "texture": "#bunches"}, "east": {"uv": [16, 6, 0, 15], "texture": "#bunches"}}}
                 for x in (3.5, 12.5)]
        return plant_model(name, faces, {"particle": texture, "bunches": texture})

    ways = ("", "_b", "_c")
    green = [bunches(tex(f"grapevine_bunches_green{end}"), f"grapevine_bunches_green{end}") for end in ways]

    def bearing(when, models, y):
        """The bunches as one of three ways, picked by where the vine stands, as vanilla picks a block's variants."""
        return {"when": when, "apply": [{"model": m, **({"y": y} if y else {})} for m in models]}

    for v in VARIETIES:
        ripe = [bunches(tex(f"{v}_bunches{end}"), f"{v}_bunches{end}") for end in ways]
        parts = [part({"half": "lower", "age": "0"}, m["cutting"]), part({"half": "lower", "age": "1"}, m["young"])]
        for axis, y in ROW_TURN.items():
            parts += [part({"axis": axis, "half": "lower"}, wires["lower"], y), part({"axis": axis, "half": "upper"}, wires["upper"], y),
                      part({"axis": axis, "half": "lower", "age": "2|3|4|5"}, m["trunk"], y),
                      part({"axis": axis, "half": "lower", "age": "2"}, m["young_lower"], y),
                      part({"axis": axis, "half": "upper", "age": "2"}, m["young_upper"], y),
                      part({"axis": axis, "half": "lower", "age": "3|4|5"}, m["leaves_lower"], y),
                      part({"axis": axis, "half": "upper", "age": "3|4|5"}, m["leaves_upper"], y),
                      bearing({"axis": axis, "half": "lower", "age": "4"}, green, y), bearing({"axis": axis, "half": "lower", "age": "5"}, ripe, y)]
        multipart(f"{v}_vine", parts)


# ---- coffee ----

def coffee():
    star = model("coffee_shrub_star", {"ambientocclusion": False, "render_type": CUTOUT, "textures": {"particle": "#plant"},
                                       "elements": [
                                           {"from": [0.8, 0, 8], "to": [15.2, 16, 8], "shade_direction_override": "up",
                                            "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True},
                                            "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#plant"},
                                                      "south": {"uv": [0, 0, 16, 16], "texture": "#plant"}}},
                                           {"from": [8, 0, 0.8], "to": [8, 16, 15.2], "shade_direction_override": "up",
                                            "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True},
                                            "faces": {"west": {"uv": [0, 0, 16, 16], "texture": "#plant"},
                                                      "east": {"uv": [0, 0, 16, 16], "texture": "#plant"}}},
                                           plane_z(8, 0, 16, 1, 15), plane_x(8, 0, 16, 1, 15)]})
    bark, walls = "#trunk", ("north", "east", "south", "west")

    def grown(half, age):
        """A sheet each side of the trunk, the far one of a pair mirrored, so no two sides of the shrub are alike."""
        top = 16 if half == "lower" else 8
        trunk = box([7, 0, 7], [9, top, 9], (*walls, "up") if half == "upper" else walls, bark)
        near, far = 4.5, 11.5
        sheets = [plane_z(near, 0, 16, texture="#leaves"), plane_z(far, 0, 16, x0=0, x1=16, texture="#leaves"),
                  plane_x(near, 0, 16, texture="#leaves"), plane_x(far, 0, 16, texture="#leaves")]
        for sheet in (sheets[1], sheets[2]):
            for face in sheet["faces"].values():
                u0, v0, u1, v1 = face["uv"]
                face["uv"] = [u1, v0, u0, v1]
        inner = tex(f"coffee_shrub_{half}_{age}")
        return plant_model(f"coffee_shrub_{half}_{age}", [trunk, *cross_at(8, 8, 8), *sheets],
                           {"particle": tex(f"coffee_leaves_{half}_2"), "plant": inner, "trunk": tex("coffee_shrub_trunk"),
                            "leaves": tex(f"coffee_leaves_{half}_{age}")})

    def turned(name):
        return [{"model": name, **({"y": y} if y else {})} for y in (0, 90, 180, 270)]

    table = {}
    for age in (0, 1):
        table[f"age={age},half=lower"] = model(f"coffee_shrub_lower_{age}", {"parent": star, "textures": {"plant": tex(f"coffee_shrub_lower_{age}")}})
    for half in ("lower", "upper"):
        for age in range(2, 6):
            table[f"age={age},half={half}"] = turned(grown(half, age))
    for age in (0, 1):  # never placed: the shrub has no upper half before age 2
        table[f"age={age},half=upper"] = f"{NS}:block/coffee_shrub_upper_2"
    variants("coffee_shrub", table)


# ---- tea ----

# The grown bush's tiers, from the ground up: (how far it stands in from the block's edge, its foot, its top). Tea is
# clipped to a rounded mound, so each tier steps in from the one under it; the whole keeps inside the block class's
# shape, the box the first tier would be at the full height. (It was that box alone, square-edged, a jump from the
# young bush before it.)
TEA_TIERS = ((1, 0, 8), (2, 8, 11), (4, 11, 13))


def tea():
    side, top, flush_top = tex("tea_bush_side"), tex("tea_bush_top"), tex("tea_bush_top_flush")
    young = {}
    for stage in ("seedling", "young"):
        young[stage] = model(f"tea_{stage}", {"parent": "minecraft:block/cross", "render_type": CUTOUT, "textures": {"cross": tex(f"tea_{stage}")}})
    walls = ("north", "east", "south", "west")

    def bush(name, top_tex):
        t = {"particle": side, "side": side, "top": top_tex, "inner": tex("tea_bush_inner")}
        core, arm, corner = [], [], []
        for inset, foot, height in TEA_TIERS:
            faces = {**{f: {"texture": "#side"} for f in walls}, "up": {"texture": "#top"}}
            arm_faces = {"north": {"texture": "#side"}, "east": {"texture": "#side"}, "west": {"texture": "#side"},
                         "up": {"texture": "#top"}}
            corner_faces = {"north": {"texture": "#side"}, "east": {"texture": "#side"}, "up": {"texture": "#top"}}
            if foot == 0:
                faces["down"] = arm_faces["down"] = corner_faces["down"] = {"texture": "#side", "cullface": "down"}
            core.append({"from": [inset, foot, inset], "to": [16 - inset, height, 16 - inset], "faces": faces})
            arm.append({"from": [inset, foot, 0], "to": [16 - inset, height, inset], "faces": arm_faces})
            # the corner between the north arm and the east one: with tiers that step in, four bushes met round a pit
            corner.append({"from": [16 - inset, foot, 0], "to": [16, height, inset], "faces": corner_faces})
        # inside it, seen through the leaves as through a leaf block: its stems and the leaves in the shade
        core += cross_at(8, 8, 8, 0, 12.5, texture="#inner")
        return (model(f"tea_bush{name}", {"render_type": CUTOUT, "textures": t, "elements": core}),
                model(f"tea_bush{name}_arm", {"render_type": CUTOUT, "textures": t, "elements": arm}),
                model(f"tea_bush{name}_corner", {"render_type": CUTOUT, "textures": t, "elements": corner}))

    grown = bush("", top)
    flushing = bush("_flushing", flush_top)
    inset, _, crown = TEA_TIERS[-1]  # the shoots stand on the highest tier, over its width
    shoots = model("tea_bush_shoots", {"ambientocclusion": False, "render_type": CUTOUT,
                                       "textures": {"particle": tex("tea_flush"), "plant": tex("tea_flush")},
                                       "elements": [plane_z(z, crown - 1, crown + 3, inset, 16 - inset) for z in (6, 10)]
                                       + [plane_x(x, crown - 1, crown + 3, inset, 16 - inset) for x in (6, 10)]})
    parts = [part({"age": "0"}, young["seedling"]), part({"age": "1"}, young["young"]),
             part({"age": "2"}, grown[0]), part({"age": "3"}, flushing[0]), part({"age": "3"}, shoots)]
    for i, (d, y) in enumerate(DIRS):
        turned = DIRS[(i + 1) % 4][0]  # the side a quarter turn on: the corner model, turned as the arm, lies between the two
        parts += [part({"age": "2", d: "true"}, grown[1], y, uvlock=True), part({"age": "3", d: "true"}, flushing[1], y, uvlock=True),
                  part({"age": "2", d: "true", turned: "true"}, grown[2], y, uvlock=True),
                  part({"age": "3", d: "true", turned: "true"}, flushing[2], y, uvlock=True)]
    multipart("tea_bush", parts)


# ---- cork oak ----

def cork_oak():
    def log(name, side, end):
        upright = model(name, {"parent": "minecraft:block/cube_column", "textures": {"end": end, "side": side}})
        lying = model(f"{name}_horizontal", {"parent": "minecraft:block/cube_column_horizontal", "textures": {"end": end, "side": side}})
        return upright, lying

    def axes(upright, lying, suffix=""):
        return {f"axis=x{suffix}": {"model": lying, "x": 90, "y": 90}, f"axis=y{suffix}": {"model": upright},
                f"axis=z{suffix}": {"model": lying, "x": 90}}

    up, lie = log("cork_oak_log", tex("cork_oak_log"), tex("cork_oak_log_top"))
    variants("cork_oak_log", axes(up, lie))
    wood = model("cork_oak_wood", {"parent": "minecraft:block/cube_column", "textures": {"end": tex("cork_oak_log"), "side": tex("cork_oak_log")}})
    variants("cork_oak_wood", axes(wood, wood))
    table = {}
    for regrowth, side in ((0, "stripped_cork_oak_log"), (1, "stripped_cork_oak_log_1"), (2, "stripped_cork_oak_log_2")):
        name = "stripped_cork_oak_log" if regrowth == 0 else f"stripped_cork_oak_log_regrowth_{regrowth}"
        up, lie = log(name, tex(side), tex("stripped_cork_oak_log_top" + ("" if regrowth == 0 else f"_{regrowth}")))
        table.update(axes(up, lie, f",regrowth={regrowth}"))
    variants("stripped_cork_oak_log", table)
    stripped_wood = model("stripped_cork_oak_wood", {"parent": "minecraft:block/cube_column",
                                                     "textures": {"end": tex("stripped_cork_oak_log"), "side": tex("stripped_cork_oak_log")}})
    variants("stripped_cork_oak_wood", axes(stripped_wood, stripped_wood))
    variants("cork_oak_leaves", {"": model("cork_oak_leaves", {"parent": "minecraft:block/leaves", "textures": {"all": tex("cork_oak_leaves")}})})
    variants("cork_oak_sapling", {"": model("cork_oak_sapling", {"parent": "minecraft:block/cross", "render_type": CUTOUT,
                                                                 "textures": {"cross": tex("cork_oak_sapling")}})})
    variants("potted_cork_oak_sapling", {"": model("potted_cork_oak_sapling", {"parent": "minecraft:block/flower_pot_cross", "render_type": CUTOUT,
                                                                               "textures": {"plant": tex("cork_oak_sapling")}})})


# ---- items ----

FLAT = ["barley_seeds", "barley", "hop_rhizome", "hops", "tea_seeds", "tea_leaves", "coffee_seedling", "coffee_cherries",
        "cork_bark", "peat", "trellis_post", "trellis_wire", "hop_pole"] + [f"{v}_cutting" for v in VARIETIES] + [f"{v}_grapes" for v in VARIETIES]
AS_BLOCK = {"cork_oak_log": "cork_oak_log", "cork_oak_wood": "cork_oak_wood", "stripped_cork_oak_log": "stripped_cork_oak_log",
            "stripped_cork_oak_wood": "stripped_cork_oak_wood", "cork_oak_leaves": "cork_oak_leaves"}


def items():
    def definition(item, model_name):
        write(ASSETS / f"items/{item}.json", {"model": {"type": "minecraft:model", "model": model_name}})

    for item in FLAT:
        write(ASSETS / f"models/item/{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{item}"}})
        definition(item, f"{NS}:item/{item}")
    # a sapling's icon is the sapling, as vanilla's are
    write(ASSETS / "models/item/cork_oak_sapling.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/cork_oak_sapling"}})
    definition("cork_oak_sapling", f"{NS}:item/cork_oak_sapling")
    for item, block in AS_BLOCK.items():
        definition(item, f"{NS}:block/{block}")


def main():
    barley()
    hops()
    grapevines(trellis())
    coffee()
    tea()
    cork_oak()
    items()
    print("wrote the plants' models, blockstates and item models")


if __name__ == "__main__":
    main()
