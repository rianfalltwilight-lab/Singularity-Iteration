#!/usr/bin/env python3
"""Puts the parts of a batch AR2 variant together where the game puts them (docs/art/ar2/spec.json) and draws the hangar:
as loose blocks (pad, decks and posts, before it is built) and built (beams, skirts, the six racks with suits on them and
their lights, the pad's iris and ring), each from five sides, to one scale, with the outline of the 3 x 3 x 3 for
comparison. The suits, the iris and the ring are simple stand-ins for what the code draws; the rack lights show the colours
the code gives them (cyan in the Armory, amber out as a Wingman, green under repair, dark for an empty rack). Only to judge
shapes and textures; the game lights the hangar differently.

Usage, from the folder that holds docs/ and tools/:  python3 tools/art/preview_ar2.py [variant ...]
Writes docs/art/previews/AR2-<variant>.png. Needs Pillow.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

import ar2_common as m

STATES = ("loose", "built")
# name, turn around y, tilt down (degrees)
VIEWS = (("front 3/4", 35, 28), ("front", 0, 8), ("side", 90, 8), ("back 3/4", 215, 28), ("top", 0, 89))
SCALE, CELL_W, CELL_H = 4.7, 340, 400
SHADE = {"up": 1.0, "north": 0.82, "south": 0.82, "west": 0.66, "east": 0.66, "down": 0.5}
SUIT = [(214, 222, 230, 255), (60, 66, 74, 255), (214, 222, 230, 255), (90, 210, 255, 255), (0, 0, 0, 0), (60, 66, 74, 255)]


def part_quads(variant, name, place, turn_normal, tint=None):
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
                    rgb = [c * k for c in colour[:3]]
                    if tint:
                        rgb = [rgb[n] * tint[n] / 255 for n in range(3)]
                    out.append(([point(x / cols, y / rows) for x, y in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))],
                                tuple(int(c) for c in rgb) + (colour[3],), normal))
    return out


def box(lo, hi, colour):
    """A plain box as six quads (stand-ins)."""
    out = []
    for face, corners in m.FACES.items():
        ends = (lo, hi)
        out.append(([[ends[k][i] for i, k in enumerate(c)] for c in corners], colour, m.NORMALS[face]))
    return out


def box(lo, hi, colour):
    out = []
    for face, corners in m.FACES.items():
        ends = (lo, hi)
        out.append(([[ends[k][i] for i, k in enumerate(c)] for c in corners], colour, m.NORMALS[face]))
    return out


def flat_ring(cx, cz, y, r0, r1, colour, n=32):
    out = []
    for s in range(n):
        a0, a1 = s * 2 * math.pi / n, (s + 1) * 2 * math.pi / n
        out.append(([[cx + r1 * math.cos(a0), y, cz + r1 * math.sin(a0)], [cx + r1 * math.cos(a1), y, cz + r1 * math.sin(a1)],
                     [cx + r0 * math.cos(a1), y, cz + r0 * math.sin(a1)], [cx + r0 * math.cos(a0), y, cz + r0 * math.sin(a0)]],
                    colour, (0, 1, 0)))
    return out


def suit(place, colour):
    """An armour stand in full armour at 0.55 size, as the code puts it on a rack (its feet at the stand point, facing the pad)."""
    k, out = 0.55, []
    cx, base, cz = m.SPEC["racks"]["suit"]["stand"]
    u = lambda v: v * k
    for lo, hi in (((-4.4, 0, -2.4), (0, 12.6, 2.4)), ((0, 0, -2.4), (4.4, 12.6, 2.4)), ((-4.6, 12, -2.6), (4.6, 24.6, 2.6)),
                   ((-4.6, 24, -4.6), (4.6, 33, 4.6)), ((-8.8, 12.6, -2.4), (-4.4, 24.4, 2.4)), ((4.4, 12.6, -2.4), (8.8, 24.4, 2.4))):
        a = [cx + u(lo[0]), base + u(lo[1]), cz + u(lo[2])]
        b = [cx + u(hi[0]), base + u(hi[1]), cz + u(hi[2])]
        for pts, c, n in box(a, b, colour):
            out.append(([place(p) for p in pts], c, place.normal(n)))
    return out


def quads(variant, state):
    out = []
    have = lambda part: os.path.exists(m.part_path(variant, part))
    for part, info in m.SPEC["parts"].items():
        if not have(part) or (state == "loose" and not info.get("block")):
            continue
        for k, place in enumerate(m.places(part)):
            tint = m.SPEC["racks"]["colours"][k] if info.get("tinted") else None
            out += part_quads(variant, part, place, place.normal, tint)
    w = m.SPEC["well"]
    cx, cz = w["center"]
    # the iris, shut: six blades of a hexagon (corners east and west)
    for i in range(6):
        a0, a1 = i * math.pi / 3, (i + 1) * math.pi / 3
        r, y = w["iris"], w["top"] + 0.03
        pts = [[cx, y, cz], [cx + r * math.cos(a0), y, cz + r * math.sin(a0)], [cx + r * math.cos(a1), y, cz + r * math.sin(a1)]]
        out.append((pts + pts[2:], (112, 122, 134, 255) if i % 2 else (92, 101, 112, 255), (0, 1, 0)))
    if state == "built":
        out += flat_ring(cx, cz, w["top"] + 0.05, w["ring"][0], w["ring"][1], (84, 216, 255, 255))
        for k, place in enumerate(m.places("rack")):
            if SUIT[k][3]:
                out += suit(place, SUIT[k])
    return out


def view(p, yaw, pitch):
    """Screen x, screen y and depth (larger is farther) of a point; yaw 0 looks at the north side."""
    x, y, z = p[0] - 8, p[1] - 20, p[2] - 8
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
            cx, mid = CELL_W // 2, CELL_H // 2 + 10
            screen = lambda p: (cx + p[0] * SCALE, mid - p[1] * SCALE)
            frame = ImageDraw.Draw(big)
            cube = [(x, y, z) for x in (-16, 32) for y in (0, 48) for z in (-16, 32)]
            for i, p in enumerate(cube):
                for q in cube[i + 1:]:
                    if sum(u != v for u, v in zip(p, q)) == 1:
                        frame.line([screen(view(p, yaw, pitch)), screen(view(q, yaw, pitch))], fill=(130, 142, 150, 255))
            shown = []
            for pts, colour, normal in faces:
                n = view([normal[0] + 8, normal[1] + 20, normal[2] + 8], yaw, pitch)
                if n[2] > -1e-6 and colour[3] == 255:
                    continue   # faces away
                seen = [view(p, yaw, pitch) for p in pts]
                shown.append((sum(p[2] for p in seen) / len(seen), seen, colour))
            draw_ = ImageDraw.Draw(big)
            for _, seen, colour in sorted(shown, key=lambda f: -f[0]):
                if colour[3] == 255:
                    draw_.polygon([screen(p) for p in seen], fill=colour)
                else:
                    layer = Image.new("RGBA", big.size, (0, 0, 0, 0))
                    ImageDraw.Draw(layer).polygon([screen(p) for p in seen], fill=colour)
                    big.alpha_composite(layer)
                    draw_ = ImageDraw.Draw(big)
            draw_.text((8, 8), f"{variant.upper()}  {state}  {label}", fill=(240, 244, 246, 255))
            sheet.paste(big.convert("RGB"), (col * CELL_W, row * CELL_H))
    folder = os.path.join(m.ROOT, "docs/art/previews")
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, f"AR2-{variant}.png")
    sheet.save(path)
    print(os.path.relpath(path, m.ROOT))


if __name__ == "__main__":
    names = sys.argv[1:] or m.variants()
    if not names:
        sys.exit("nothing to draw: no folder of docs/art/ar2 has models/")
    for name in names:
        draw(name)
