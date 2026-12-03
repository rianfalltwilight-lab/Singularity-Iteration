#!/usr/bin/env python3
"""Puts the parts of a batch AR1 variant together (docs/art/ar1/spec.json) and draws them: idle (no power), lit (a suit's
hologram on the shut iris) and working (the arms over the hologram), each from four sides, to one scale, with a block's
outline for comparison. The arms are placed exactly as the game's code places them; the iris, the hologram, the six
status lights and the screen's rows are simple stand-ins for what the code draws. Only to judge shapes and textures; the
game lights the table differently.

Usage, from the folder that holds docs/ and tools/:  python3 tools/art/preview_ar1.py [variant ...]
Writes docs/art/previews/AR1-<variant>.png. Needs Pillow.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

import ar1_common as m

STATES = ("idle", "lit", "working")
# name, turn around y, tilt down (degrees)
VIEWS = (("front 3/4", 35, 25), ("front", 0, 0), ("side", 90, 0), ("back 3/4", 215, 25))
SCALE, CELL_W, CELL_H = 9, 300, 380
SHADE = {"up": 1.0, "north": 0.82, "south": 0.82, "west": 0.66, "east": 0.66, "down": 0.5}
HOLO = (76, 224, 255, 110)
STATUS = [(64, 219, 255), (64, 219, 255), (255, 179, 71), (122, 255, 179), (56, 69, 82), (64, 219, 255)]
SHOWN = 1


def part_quads(variant, name, place, turn_normal):
    """Each texture pixel of each face as (four corners, colour, normal); place moves a point of the part's file."""
    out = []
    for e, textures in m.elements(m.load(variant, name)):
        a, b, ends = e["from"], e["to"], (e["from"], e["to"])
        for face, data in e.get("faces", {}).items():
            ref = m.resolve(data.get("texture", ""), textures)
            try:
                im = m.image(variant, ref)
            except (OSError, IndexError):
                continue
            uv = data.get("uv") or m.default_uv(face, a, b)
            tl, tr, br, bl = [[ends[k][i] for i, k in enumerate(c)] for c in m.FACES[face]]
            turn = data.get("rotation", 0) // 90 % 4
            size = m.face_size(face, a, b)
            if 0 in size:
                continue
            cols, rows = max(1, round(size[0])), max(1, round(size[1]))
            glow = "block_light" in (data.get("neoforge_data") or {}) or "block_light" in (e.get("neoforge_data") or {})
            normal = turn_normal(m.rotate(m.NORMALS[face], {**(e.get("rotation") or {}), "origin": [0, 0, 0], "rescale": False}))

            def point(s, t):
                p = [(tl[i] * (1 - s) + tr[i] * s) * (1 - t) + (bl[i] * (1 - s) + br[i] * s) * t for i in range(3)]
                return place(m.rotate(p, e.get("rotation")))

            for j in range(rows):
                for i in range(cols):
                    s, t = (i + .5) / cols, (j + .5) / rows
                    for _ in range(turn):
                        s, t = t, 1 - s
                    px = min(im.width - 1, max(0, int((uv[0] + (uv[2] - uv[0]) * s) * im.width / 16)))
                    py = min(im.height - 1, max(0, int((uv[1] + (uv[3] - uv[1]) * t) * im.height / 16)))
                    colour = im.getpixel((px, py))
                    if colour[3] == 0:
                        continue
                    k = 1.0 if glow else SHADE[face]
                    out.append(([point(x / cols, y / rows) for x, y in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))],
                                tuple(int(c * k) for c in colour[:3]) + (colour[3],), normal))
    return out


def box(lo, hi, colour):
    """A plain box as six quads (stand-ins)."""
    out = []
    for face, corners in m.FACES.items():
        ends = (lo, hi)
        out.append(([[ends[k][i] for i, k in enumerate(c)] for c in corners], colour, m.NORMALS[face]))
    return out


def flat(x0, z0, x1, z1, y, colour):
    return [([[x0, y, z0], [x1, y, z0], [x1, y, z1], [x0, y, z1]], colour, (0, 1, 0))]


def named(variant, part, name):
    for e, _ in m.elements(m.load(variant, part)):
        if e.get("name") == name:
            return e
    return None


def stand_ins(variant, part, state):
    out = []
    holo = m.SPEC["holo"]
    cx, cz, y = holo["center"][0], holo["center"][1], holo["bottom"] + 0.01
    # the iris hatch, shut: six blades of a hexagon (corners east and west)
    r = 5.44
    for i in range(6):
        a0, a1 = i * math.pi / 3, (i + 1) * math.pi / 3
        pts = [[cx, y, cz], [cx + r * math.cos(a0), y, cz + r * math.sin(a0)], [cx + r * math.cos(a1), y, cz + r * math.sin(a1)]]
        out.append((pts + pts[2:], (112, 122, 134, 255) if i % 2 else (92, 101, 112, 255), (0, 1, 0)))
    if state != "idle":
        # the hologram of a suit (an armour stand at 0.42 size), and the scan ring
        k, base = 0.42 * 1, holo["bottom"] + 0.01
        u = lambda v: v * k
        for lo, hi in (((-4, 0, -2), (0, 12, 2)), ((0, 0, -2), (4, 12, 2)), ((-4, 12, -2), (4, 24, 2)), ((-4, 24, -4), (4, 32, 4)),
                       ((-8, 12, -2), (-4, 24, 2)), ((4, 12, -2), (8, 24, 2))):
            out += box([cx + u(lo[0]), base + u(lo[1]), cz + u(lo[2])], [cx + u(hi[0]), base + u(hi[1]), cz + u(hi[2])], HOLO)
    rail = named(variant, part, "status_rail")
    if rail:
        top = rail["to"][1] + 0.02
        for k in range(6):
            c = STATUS[k] if state != "idle" else (40, 48, 56)
            half = 0.62 if k == SHOWN else 0.42
            x = 4.25 + k * 1.5
            out += flat(x - half, 2.5 - half, x + half, 2.5 + half, top, c + (255,))
    screen = named(variant, part, "screen")
    if screen and state != "idle":
        z = screen["from"][2] - 0.02
        x0, top, row = 4.9, 11.2, 0.88
        for k in range(6):
            y1 = top - k * row
            y0 = y1 - row * 0.62
            quads = [(x0, x0 + 0.6, STATUS[k])] + [(x0 + 1.1 + c * 0.85, x0 + 1.75 + c * 0.85, (89, 204, 242)) for c in range(4) if k != 4]
            for a, b, c in quads:
                out.append(([[b, y1, z], [a, y1, z], [a, y0, z], [b, y0, z]], c + (255,), (0, 0, -1)))
    return out


def quads(variant, state):
    part = "table_on" if state != "idle" and os.path.exists(m.part_path(variant, "table_on")) else "table"
    out = part_quads(variant, part, lambda p: p, lambda n: n) if os.path.exists(m.part_path(variant, part)) else []
    w = 1.0 if state == "working" else 0.0
    for name, info in m.SPEC["parts"].items():
        if "arm" not in info or not os.path.exists(m.part_path(variant, name)):
            continue
        for side in (-1, 1):
            out += part_quads(variant, name, lambda p, k=info["arm"], s=side: m.arm_place(k, p, s, w),
                              lambda n, k=info["arm"], s=side: m.arm_normal(k, n, s, w))
    if state == "working":
        for side in (-1, 1):
            tip = m.arm_place("tool", m.SPEC["arms"]["tip"], side, w)
            out += box([tip[0] - .5, tip[1] - .5, tip[2] - .5], [tip[0] + .5, tip[1] + .5, tip[2] + .5], (190, 245, 255, 255))
    if os.path.exists(m.part_path(variant, part)):
        out += stand_ins(variant, part, state)
    return out


def view(p, yaw, pitch):
    """Screen x, screen y and depth (larger is farther) of a point; yaw 0 looks at the north side."""
    x, y, z = p[0] - 8, p[1], p[2] - 8
    a, b = math.radians(yaw), math.radians(pitch)
    right = -x * math.cos(a) + z * math.sin(a)
    depth = x * math.sin(a) + z * math.cos(a)
    return right, y * math.cos(b) + depth * math.sin(b), depth * math.cos(b) - y * math.sin(b)


def draw(variant):
    sheet = Image.new("RGB", (CELL_W * len(VIEWS), CELL_H * len(STATES)), (94, 104, 112))
    for row, state in enumerate(STATES):
        faces = quads(variant, state)
        for col, (label, yaw, pitch) in enumerate(VIEWS):
            big = Image.new("RGBA", (CELL_W, CELL_H), (94, 104, 112, 255))
            cx, base = CELL_W // 2, CELL_H - 70
            screen = lambda p: (cx + p[0] * SCALE, base - p[1] * SCALE)
            frame = ImageDraw.Draw(big)
            cube = [(x, y, z) for x in (0, 16) for y in (0, 16) for z in (0, 16)]
            for i, p in enumerate(cube):
                for q in cube[i + 1:]:
                    if sum(u != v for u, v in zip(p, q)) == 1:
                        frame.line([screen(view(p, yaw, pitch)), screen(view(q, yaw, pitch))], fill=(130, 142, 150, 255))
            shown = []
            for pts, colour, normal in faces:
                n = view([normal[0] + 8, normal[1], normal[2] + 8], yaw, pitch)
                if n[2] > -1e-6 and colour[3] == 255:
                    continue   # faces away (the see-through stand-ins show both sides)
                seen = [view(p, yaw, pitch) for p in pts]
                shown.append((sum(p[2] for p in seen) / len(seen), seen, colour))
            for _, seen, colour in sorted(shown, key=lambda f: -f[0]):
                if colour[3] == 255:
                    ImageDraw.Draw(big).polygon([screen(p) for p in seen], fill=colour)
                else:
                    layer = Image.new("RGBA", big.size, (0, 0, 0, 0))
                    ImageDraw.Draw(layer).polygon([screen(p) for p in seen], fill=colour)
                    big.alpha_composite(layer)
            ImageDraw.Draw(big).text((8, 8), f"{variant.upper()}  {state}  {label}", fill=(240, 244, 246, 255))
            sheet.paste(big.convert("RGB"), (col * CELL_W, row * CELL_H))
    folder = os.path.join(m.ROOT, "docs/art/previews")
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, f"AR1-{variant}.png")
    sheet.save(path)
    print(os.path.relpath(path, m.ROOT))


if __name__ == "__main__":
    names = sys.argv[1:] or m.variants()
    if not names:
        sys.exit("nothing to draw: no folder of docs/art/ar1 has models/")
    for name in names:
        draw(name)
