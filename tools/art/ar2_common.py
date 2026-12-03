"""Shared by check_ar2.py and preview_ar2.py: reads the parts of batch AR2 (docs/art/batches/AR2.md)."""
import json
import math
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BASE = os.path.join(ROOT, "docs/art/ar2")
SPEC = json.load(open(os.path.join(BASE, "spec.json"), encoding="utf-8"))
AXES = {"x": 0, "y": 1, "z": 2}
# corners of each face as (x, y, z) picks of from (0) / to (1): top left, top right, bottom right, bottom left,
# as the texture's own corners lie on the face in Minecraft
FACES = {
    "north": ((1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)), "south": ((0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)),
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)), "east": ((1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)),
    "up": ((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)), "down": ((0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)),
}
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def part_path(variant, part):
    return os.path.join(BASE, variant, "models", part + ".json")


def texture_path(variant, ref):
    """Own textures lie in the variant's folder; the Armory table's (batch AR1) may be shared and lie in the mod."""
    if ref.startswith(SPEC["shared_prefix"]):
        return os.path.join(ROOT, SPEC["shared_folder"], ref[len(SPEC["shared_prefix"]):] + ".png")
    return os.path.join(BASE, variant, "textures", ref[len(SPEC["texture_prefix"]):] + ".png")


def load(variant, part):
    with open(part_path(variant, part), encoding="utf-8") as f:
        return json.load(f)


def elements(model):
    """A plain model, or all children of a neoforge:composite one, with the textures each of them sees."""
    out = [(e, model.get("textures", {})) for e in model.get("elements", [])]
    for child in model.get("children", {}).values():
        seen = {**model.get("textures", {}), **child.get("textures", {})}
        out += [(e, seen) for e in child.get("elements", [])]
    return out


def resolve(ref, textures):
    for _ in range(8):
        if not ref.startswith("#"):
            return ref
        ref = textures.get(ref[1:], "")
    return ""


def rotate(p, rot):
    """A point turned by an element's rotation."""
    if not rot or not rot.get("angle"):
        return tuple(p)
    a, axis = math.radians(rot["angle"]), AXES[rot["axis"]]
    o = rot.get("origin", [8, 8, 8])
    q = [p[i] - o[i] for i in range(3)]
    i, j = (axis + 1) % 3, (axis + 2) % 3
    u, v = q[i], q[j]
    q[i], q[j] = u * math.cos(a) - v * math.sin(a), u * math.sin(a) + v * math.cos(a)
    if rot.get("rescale"):
        k = 1 / math.cos(a)
        q[i] *= k
        q[j] *= k
    return tuple(q[n] + o[n] for n in range(3))


def corners(e):
    ends = (e["from"], e["to"])
    return [rotate((ends[a][0], ends[b][1], ends[c][2]), e.get("rotation")) for a in (0, 1) for b in (0, 1) for c in (0, 1)]


def nearest(e, at, center):
    """The distance from a point to an element, moved by at."""
    p = [center[i] - at[i] for i in range(3)]
    rot = e.get("rotation")
    if rot and rot.get("angle"):
        # into the element's own directions; rescale makes it larger, so it counts as that large
        p = rotate(p, {**rot, "angle": -rot["angle"], "rescale": False})
        if rot.get("rescale"):
            k, o, axis = 1 / math.cos(math.radians(rot["angle"])), rot.get("origin", [8, 8, 8]), AXES[rot["axis"]]
            lo = [e["from"][i] if i == axis else o[i] + (e["from"][i] - o[i]) * k for i in range(3)]
            hi = [e["to"][i] if i == axis else o[i] + (e["to"][i] - o[i]) * k for i in range(3)]
            return math.sqrt(sum(max(lo[i] - p[i], 0, p[i] - hi[i]) ** 2 for i in range(3)))
    return math.sqrt(sum(max(e["from"][i] - p[i], 0, p[i] - e["to"][i]) ** 2 for i in range(3)))


def default_uv(face, a, b):
    return {"north": (16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]), "south": (a[0], 16 - b[1], b[0], 16 - a[1]),
            "west": (a[2], 16 - b[1], b[2], 16 - a[1]), "east": (16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]),
            "up": (a[0], a[2], b[0], b[2]), "down": (a[0], 16 - b[2], b[0], 16 - a[2])}[face]


def face_size(face, a, b):
    d = [b[i] - a[i] for i in range(3)]
    return {"north": (d[0], d[1]), "south": (d[0], d[1]), "west": (d[2], d[1]), "east": (d[2], d[1]),
            "up": (d[0], d[2]), "down": (d[0], d[2])}[face]


_images = {}


def image(variant, ref):
    path = texture_path(variant, ref)
    if path not in _images:
        _images[path] = Image.open(path).convert("RGBA")
    return _images[path]


def variants():
    if not os.path.isdir(BASE):
        return []
    return sorted(n for n in os.listdir(BASE) if os.path.isdir(os.path.join(BASE, n, "models")))


# ------------------------------------------------------------------ where the code puts the parts (hangar space)

CENTRE = (8.0, 8.0)


def turn_y(p, a):
    """A point turned by a radians round the centre line, as the game turns a pose round +y."""
    x, z = p[0] - CENTRE[0], p[2] - CENTRE[1]
    return (CENTRE[0] + x * math.cos(a) + z * math.sin(a), p[1], CENTRE[1] - x * math.sin(a) + z * math.cos(a))


class Place:
    """Moves a point of a part's file to hangar space: first (dx, dy, dz), then turned by a round the centre line."""

    def __init__(self, label, move, a=0.0):
        self.label, self.move, self.a = label, move, a

    def __call__(self, p):
        return turn_y(tuple(p[i] + self.move[i] for i in range(3)), self.a)

    def back(self, p):
        q = turn_y(p, -self.a)
        return tuple(q[i] - self.move[i] for i in range(3))

    def normal(self, n):
        x, z = n[0], n[2]
        return (x * math.cos(self.a) + z * math.sin(self.a), n[1], -x * math.sin(self.a) + z * math.cos(self.a))


def rack_place(i):
    r = SPEC["racks"]
    a = (i - 2.5) * r["step"]
    # the rack's file centre (8, 0, 8) goes to the centre line + (sin a, cos a) * radius, then the rack turns by a
    ox, oz = math.sin(a) * r["radius"], math.cos(a) * r["radius"]
    # turning round the centre line moves the offset too, so take the turned offset back out first
    base = turn_y((CENTRE[0] + ox, 0, CENTRE[1] + oz), -a)
    return Place(f"rack {i}", (base[0] - 8, r["floor"], base[2] - 8), a)


def places(part):
    """Every place the code puts a part, as a list of Place."""
    kind = SPEC["parts"][part]["place"]
    if kind == "pad":
        return [Place("pad", (0, 0, 0))]
    if kind == "decks":
        return [Place(f"deck {dx},{dz}", (dx * 16, 0, dz * 16)) for dx in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dz]
    if kind in ("posts", "post_tops"):
        y = 16 if kind == "posts" else 32
        return [Place(f"{part} {dx},{dz}", (dx * 16, y, dz * 16)) for dx in (-1, 1) for dz in (-1, 1)]
    if kind == "beams":
        return [Place(f"beam {k}", (-8, 32, -16), k * math.pi / 2) for k in range(4)]
    if kind == "skirts":
        return [Place(f"skirt {k}", (0, 0, -16), k * math.pi / 2) for k in range(4)]
    if kind == "racks":
        return [rack_place(i) for i in range(6)]
    raise ValueError(kind)


def in_well(p):
    """Whether a point lies in the room kept for the iris and the well of the pad: a hexagon prism (corners east and west)."""
    w = SPEC["well"]
    x, z = abs(p[0] - w["center"][0]), abs(p[2] - w["center"][1])
    return w["bottom"] < p[1] < w["top"] and z < w["flat"] and x + z / math.sqrt(3) < w["radius"]


def samples(e, n=6):
    """Points spread through an element (its corners, edges and inside), turned as it is."""
    a, b = e["from"], e["to"]
    steps = [k / n for k in range(n + 1)]
    return [rotate([a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * v, a[2] + (b[2] - a[2]) * s], e.get("rotation"))
            for u in steps for v in steps for s in steps]
