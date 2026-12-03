"""Shared by check_ar1.py and preview_ar1.py: reads the parts of batch AR1 (docs/art/batches/AR1.md)."""
import json
import math
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BASE = os.path.join(ROOT, "docs/art/ar1")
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


# ------------------------------------------------------------------ arms (ArmoryTableRules.armPose and ArmoryRenderer.arms)

def arm_pose(w, t, side):
    """{shoulder yaw, shoulder pitch, elbow pitch} in radians at work blend w (0 folded, 1 working); side -1 left, +1 right."""
    e = w * w * (3 - 2 * w)
    wob = e * math.sin(t * 0.45 + side * 1.7)
    yaw = side * (0.45 * e + 0.1 * e * math.sin(t * 0.27 + side))
    pitch = 0.30 + (-0.55 - 0.30) * e + 0.05 * wob
    elbow = -2.60 + (-1.55 + 2.60) * e + 0.14 * wob
    return yaw, pitch, elbow


def _turn(p, axis, radians):
    return m_rotate(p, {"axis": axis, "angle": math.degrees(radians), "origin": [0, 0, 0]})


m_rotate = rotate


def arm_place(kind, p, side, w, t=0.0):
    """A point of arm part kind ('upper', 'fore' or 'tool'), in its own file, where it is on the table (units)."""
    arms = SPEC["arms"]
    yaw, pitch, elbow = arm_pose(w, t, side)
    q = [p[i] - arms["pivot"][i] for i in range(3)]
    if kind == "tool":
        q[1] += arms["fore"]
    if kind in ("fore", "tool"):
        q = list(_turn(q, "x", elbow))
        q[1] += arms["upper"]
    q = _turn(_turn(q, "x", pitch), "y", yaw)
    s = arms["shoulders"][0 if side < 0 else 1]
    return tuple(s[i] + q[i] for i in range(3))


def arm_normal(kind, n, side, w, t=0.0):
    """A direction of arm part kind turned as the part is."""
    yaw, pitch, elbow = arm_pose(w, t, side)
    q = list(n)
    if kind in ("fore", "tool"):
        q = list(_turn(q, "x", elbow))
    return _turn(_turn(q, "x", pitch), "y", yaw)


def in_holo(p):
    """Whether a point lies in the room kept for the iris and the hologram: a hexagon prism (corners east and west)."""
    h = SPEC["holo"]
    x, z = abs(p[0] - h["center"][0]), abs(p[2] - h["center"][1])
    return h["bottom"] < p[1] < h["top"] and z < h["flat"] and x + z / math.sqrt(3) < h["radius"]


def samples(e, n=6):
    """Points spread through an element (its corners, edges and inside), turned as it is."""
    a, b = e["from"], e["to"]
    steps = [k / n for k in range(n + 1)]
    return [rotate([a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * v, a[2] + (b[2] - a[2]) * s], e.get("rotation"))
            for u in steps for v in steps for s in steps]
