"""What a pipe meets on each side of a machine (the user, 2026-12-21: 「パイプ置いた時に、綺麗に繋がるようにして」): a ring at the
pipe's mouth and, where the body stands further back, a tube slimmer than the pipe from it into the body - as a real
fitting is, so that nothing hangs in the air and the machine keeps its own outline. (Necks as broad as the pipe and of the
body's own metal made one long box of an urn and its pipes: 「さすがに壊れてる、見た目が」, the same day. So: slim, and of
another metal than the body behind.) A pipe joins a machine at any side; a side with nothing here is flush there
(check_ports.py looks).

Nookworks' Copper Pipe: a barrel eight pixels square on the block's middle line, a collar of ten, two deep, at its mouth.
Positions are the machine's own, facing north; the blockstate turns them with it. The face towards the pipe is left out:
the pipe's mouth covers it. All is a hair narrower than whole pixels and a hair longer, so that none of its faces lies in
a plane of the body.
"""
from kit import Kit

HAIR = 0.03
OUT = {"north": (2, 0), "south": (2, 1), "west": (0, 0), "east": (0, 1), "down": (1, 0), "up": (1, 1)}


def neck(side, depth, t, lo=(4, 4), hi=(12, 12), at=0, k=None):
    """
    A length of neck on {@code side}, {@code depth} deep from {@code at} pixels in; {@code lo}, {@code hi}: its corners across
    the side - (x, y) on the north and south, (z, y) on the east and west, (x, z) above and below.
    """
    if at:  # against the ring, not in it
        at, depth = at + HAIR, depth - HAIR
    axis, far = OUT[side]
    across = {0: (2, 1), 1: (0, 2), 2: (0, 1)}[axis]
    a, b = [0, 0, 0], [0, 0, 0]
    for i, o in enumerate(across):
        a[o], b[o] = lo[i] + HAIR, hi[i] - HAIR
    a[axis], b[axis] = (16 - at - depth - HAIR, 16 - at) if far else (at, at + depth + HAIR)
    return (k or Kit()).box(*a, *b, t, **{side: None})


def fit(side, t, depth=1, w=6, ring=None, off=(0, 0)):
    """The ring at the pipe's mouth, and a tube {@code w} square from it, {@code depth} in from the block's face; {@code off}:
    the tube's middle off the pipe's."""
    k = neck(side, 1, ring or t)
    if depth > 1:
        lo, hi = 8 - w / 2, 8 + w / 2
        neck(side, depth - 1, t, (lo + off[0], lo + off[1]), (hi + off[0], hi + off[1]), at=1, k=k)
    return k


def fits(t, north=1, east=1, south=1, west=1, w=6, ring=None):
    """The same on the four sides round, each to its own depth (None: another there)."""
    return {s: fit(s, t, d, w, ring) for s, d in zip(("north", "east", "south", "west"), (north, east, south, west)) if d}


def riser(side):
    """The press's: the ring, and under it an upright on the tray's rim, up which the juice is drawn."""
    return neck(side, 1.9, "jade", (5, 3 - 2 * HAIR), (11, 11), k=neck(side, 1, "iron"))


# by machine (a tall one's halves apart): the kit's materials, the depths from each body's own numbers
PORTS = {
    # its hopper is lidded where a pipe comes down on it
    "crusher_destemmer": {**fits("iron", 2, 2, 2, 2), "up": Kit().box(2, 15, 2, 14, 16, 14, "iron"), "down": fit("down", "iron", 5)},
    # over it the screw's head
    "basket_press": {**{s: riser(s) for s in ("north", "east", "south", "west")},
                     "up": neck("up", 0.75, "brass", (6, 6), (10, 10)), "down": fit("down", "iron")},
    # in front, the tap itself is what the pipe takes hold of
    "fermentation_tank_lower": {**fits("bronze", None), "north": neck("north", 2.25, "brass", (6.5, 8), (9.5, 10.5)),
                                "down": neck("down", 3, "bronze", (5, 7), (11, 13))},
    "fermentation_tank_upper": {**fits("bronze"), "up": fit("up", "bronze", 2)},
    "oak_cask": {**fits("bronze", 1.5, 2.5, 1.5, 2.5), "up": fit("up", "bronze", 2), "down": fit("down", "bronze", 2)},
    "keg": {**fits("bronze", 2, 2.5, 2, 2.5), "up": fit("up", "bronze", 2.5), "down": fit("down", "bronze", 2.5)},
    "malt_kiln": {**fits("iron"), "up": fit("up", "bronze", 5 - 2 * HAIR)},
    "brew_kettle": {**fits("brass"), "down": fit("down", "iron")},
    "pot_still_lower": fits("brass"),
    # over the pot there is but its neck: a branch out to the pipe, and on the condenser's side the ring on that
    "pot_still_upper": {**fits("copper", 6, 1, 6, 6, w=4, ring="brass"), "up": fit("up", "brass", 2)},
    "charcoal_filter": {**fits("brass", 2.5, 3, 3, 3), "up": fit("up", "brass")},
    # its cabinet stands behind the pipe's middle: the pipe's mouth is shut by a thin plate, and the neck is where the cabinet is
    "coffee_machine": {**{s: neck(s, 2, "casing", (7.5, 4), (12, 12), k=neck(s, 0.5, "steel")) for s in ("east", "west")}, "south": fit("south", "steel"),
                       "north": neck("north", 1, "silver", (6, 9), (10, 12)), "up": neck("up", 4, "bronze", (5, 5), (11, 11))},
    # the urns stand at the back of their blocks; their grips are off where a pipe is (gen_cafe)
    "samovar": {**fits("bronze", None, 4, 2, 4, w=4), "north": neck("north", 2, "bronze", (6.5, 8), (9.5, 11)),
                "up": neck("up", 1, "bronze", (5.5, 8), (10.5, 13))},
    "cocoa_pot": {**fits("brass", None, 4, 1, 4, w=4), "north": neck("north", 2, "brass", (6.5, 8), (9.5, 11)), "up": neck("up", 2, "brass", (6, 7.5), (10, 12))},
    # it hangs from the reservoir on top: a bend up to it, over the corks' trough on the west; on the east the gearbox stands behind the ring
    "bottler": {"north": neck("north", 1.9, "steel", (6, 6), (10, 11.1), at=1, k=neck("north", 1, "steel")), "south": fit("south", "steel", 1.5),
                "west": neck("west", 1.9, "steel", (6, 9.1), (10, 11.1), at=1, k=neck("west", 1, "steel")), "east": fit("east", "steel"),
                "down": neck("down", 11, "steel", (6, 11), (10, 13), k=neck("down", 0.1, "casing", (3, 3), (13, 13)))},
}
