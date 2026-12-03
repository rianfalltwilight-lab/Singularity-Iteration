#!/usr/bin/env python3
"""Check batch AR2 (the parts of the Armory hangar), docs/art/batches/AR2.md. All sizes come from docs/art/ar2/spec.json.

Usage, from the folder that holds docs/ and tools/:
  python3 tools/art/check_ar2.py [variant ...]
Without names it checks a and b and every other folder of docs/art/ar2 that has models/. Prints OK, or one line per
problem and exits 1. Needs Pillow.
"""
import argparse
import json
import math
import os
import sys

from PIL import Image

import ar2_common as m

EPS = 1e-4
SINK = 0.1
_grey = {}


def grey_problem(variant, ref):
    if ref not in _grey:
        _grey[ref] = any(c[3] and max(c[:3]) - min(c[:3]) > 24 for c in m.image(variant, ref).getdata())
    return _grey[ref]


def check_part(variant, part, info):
    where = f"{variant}/{part}"
    try:
        model = m.load(variant, part)
    except FileNotFoundError:
        return [f"{where}: missing"], None
    except ValueError as e:
        return [f"{where}: not valid JSON ({e})"], None
    out, found = [], m.elements(model)
    if not found:
        return [f"{where}: no elements"], None
    if len(found) > info["elements"]:
        out.append(f"{where}: {len(found)} elements, at most {info['elements']}")
    if "particle" not in model.get("textures", {}):
        out.append(f"{where}: no particle texture")
    for e, textures in found:
        name = f"{where} '{e.get('name', '?')}'"
        a, b = e["from"], e["to"]
        size = [b[i] - a[i] for i in range(3)]
        if any(s < 0 for s in size):
            out.append(f"{name}: from is larger than to")
            continue
        if any(v < -16 or v > 32 for v in a + b):
            out.append(f"{name}: coordinates must be -16 to 32")
        if 0 not in size and min(size) < 1:
            out.append(f"{name}: thinner than 1 unit {size}")
        rot = e.get("rotation")
        if rot and (rot.get("angle") not in (-45, -22.5, 0, 22.5, 45) or rot.get("axis") not in m.AXES):
            out.append(f"{name}: a block model turns around one axis by -45, -22.5, 0, 22.5 or 45 degrees, not {rot}")
            continue
        pts = m.corners(e)
        for p in pts:
            if any(p[i] < info["from"][i] - EPS or p[i] > info["to"][i] + EPS for i in range(3)):
                out.append(f"{name}: reaches out of {info['from']}..{info['to']}")
                break
        if part == "pad" and any(m.in_well(p) for p in m.samples(e)):
            w = m.SPEC["well"]
            out.append(f"{name}: in the room of the iris (hexagon of {w['radius']} round the middle, y {w['bottom']} to {w['top']})")
        if part == "skirt" and any(p[1] < 16 - EPS and p[2] > EPS for p in m.samples(e, 2)):
            out.append(f"{name}: below y 16 the skirt stays outside the decks (z 0 or less)")
        glows = [f for f in e.get("faces", {}).values() if "block_light" in (f.get("neoforge_data") or e.get("neoforge_data") or {})]
        if info.get("tinted") and len(glows) != len(e.get("faces", {})):
            out.append(f"{name}: every face of a rack light glows (\"neoforge_data\": {{\"block_light\": 15, \"sky_light\": 15}})")
        for face, data in e.get("faces", {}).items():
            if face not in m.FACES:
                out.append(f"{name}: unknown face {face}")
                continue
            ref = m.resolve(data.get("texture", ""), textures)
            if not ref.startswith((m.SPEC["texture_prefix"], m.SPEC["shared_prefix"])):
                out.append(f"{name} {face}: texture '{data.get('texture')}' is '{ref}', expected {m.SPEC['texture_prefix']}... "
                           f"or {m.SPEC['shared_prefix']}...")
                continue
            if not os.path.exists(m.texture_path(variant, ref)):
                out.append(f"{name} {face}: {os.path.relpath(m.texture_path(variant, ref), m.ROOT)} is missing")
                continue
            # one texture pixel for each unit
            w, h = m.image(variant, ref).size
            if info.get("tinted") and grey_problem(variant, ref):
                out.append(f"{name} {face}: {ref} is coloured; the code colours the rack lights, so draw them in greys")
            uv = data.get("uv") or m.default_uv(face, a, b)
            if any(v < -EPS or v > 16 + EPS for v in uv):
                out.append(f"{name} {face}: uv {list(uv)} leaves 0 to 16 (give the face its own uv)")
                continue
            pixels = (abs(uv[2] - uv[0]) * w / 16, abs(uv[3] - uv[1]) * h / 16)
            if data.get("rotation", 0) in (90, 270):
                pixels = pixels[::-1]
            want = m.face_size(face, a, b)
            if 0 not in want and any(abs(pixels[i] - want[i]) > 0.01 for i in (0, 1)):
                out.append(f"{name} {face}: {want[0]:g} x {want[1]:g} units show {pixels[0]:g} x {pixels[1]:g} pixels, should be the same")
    return out, found


def check_png(path):
    rel, out = os.path.relpath(path, m.ROOT), []
    im = Image.open(path)
    if im.mode != "RGBA" or im.info.get("interlace"):
        out.append(f"{rel}: must be 8-bit RGBA, not interlaced (is {im.mode})")
    if any(s % 16 or s > 64 for s in im.size):
        out.append(f"{rel}: {im.size[0]} x {im.size[1]}, sides must be 16, 32, 48 or 64")
    glass = "glass" in os.path.basename(path)
    colours = set(im.convert("RGBA").getdata())
    if not glass and any(0 < c[3] < 255 for c in colours):
        out.append(f"{rel}: half transparent pixels (only in a file with 'glass' in its name)")
    if any(c[3] and c[:3] == (0, 0, 0) for c in colours):
        out.append(f"{rel}: pure black")
    return out


def check_project(variant, part):
    path = os.path.join(m.BASE, variant, "blockbench", part + ".bbmodel")
    rel = os.path.relpath(path, m.ROOT)
    if not os.path.exists(path):
        return [f"{rel}: missing"]
    try:
        project = json.load(open(path, encoding="utf-8"))
    except ValueError as e:
        return [f"{rel}: not valid JSON ({e})"]
    out = []
    if project.get("meta", {}).get("model_format") != "java_block":
        out.append(f"{rel}: model_format must be java_block")
    if not project.get("textures") or any(not str(t.get("source", "")).startswith("data:image/png;base64,") for t in project["textures"]):
        out.append(f"{rel}: the textures must be embedded")
    try:
        boxes = sorted((e["from"], e["to"]) for e, _ in m.elements(m.load(variant, part)))
        if boxes != sorted((e["from"], e["to"]) for e in project.get("elements", [])):
            out.append(f"{rel}: its boxes differ from models/{part}.json")
    except (OSError, ValueError, KeyError):
        pass   # reported elsewhere, or an element without from / to
    return out


def check_walk(variant, part, found):
    """Players walk on the decks and the pad: every cell of the top needs a face at y 15 to 16 (on the pad, not round the iris)."""
    lo, hi = m.SPEC["walk"]["top"]
    flat = [e for e, _ in found if "up" in e.get("faces", {}) and not (e.get("rotation") or {}).get("angle")
            and lo - EPS <= e["to"][1] <= hi + EPS]
    missing = 0
    for x in range(16):
        for z in range(16):
            if part == "pad" and math.hypot(x + .5 - m.CENTRE[0], z + .5 - m.CENTRE[1]) < m.SPEC["walk"]["free"]:
                continue
            missing += not any(e["from"][0] <= x + EPS and e["to"][0] >= x + 1 - EPS and e["from"][2] <= z + EPS and e["to"][2] >= z + 1 - EPS
                               for e in flat)
    return [f"{variant}/{part}: {missing} cells of the top have no face at y {lo} to {hi} to walk on"] if missing else []


def check_post(variant, models):
    out = []
    for part, ends in (("post", (0, 16)), ("post_top", (0,))):
        if part not in models:
            continue
        for y in ends:
            if not any(abs((e["from"][1] if y == 0 else e["to"][1]) - y) < EPS for e, _ in models[part]):
                out.append(f"{variant}/{part}: nothing reaches y {y}, so the stacked posts do not join")
    return out


def box(lo, hi, name):
    return {"from": list(lo), "to": list(hi), "name": name}


def instances(models):
    """Every built part where the code puts it, and the rooms that must stay free, as (label, part, place, elements)."""
    out = []
    for part in m.SPEC["parts"]:
        if part in models and part not in ("pad", "deck"):
            out += [(p.label, part, p, [e for e, _ in models[part]]) for p in m.places(part)]
    suit = m.SPEC["racks"]["suit"]
    out += [(f"suit of {p.label}", "suit", p, [box(suit["from"], suit["to"], "suit")]) for p in m.places("rack")]
    c = m.SPEC["clear"]
    out.append(("room above the pad", "clear", m.Place("clear", (0, 0, 0)), [box(c["from"], c["to"], "room")]))
    return out


def aabb(e, place):
    pts = [place(p) for p in m.corners(e)]
    return [min(p[i] for p in pts) for i in range(3)], [max(p[i] for p in pts) for i in range(3)]


def shrunk(e):
    a, b = e["from"], e["to"]
    if any(b[i] - a[i] <= 2 * SINK for i in range(3)):
        return None
    return {**e, "from": [v + SINK for v in a], "to": [v - SINK for v in b]}


def meets(e, pe, f, pf):
    """Whether element e (placed by pe) and f (placed by pf) share room, not only a face."""
    for x, px, y, py in ((e, pe, f, pf), (f, pf, e, pe)):
        inner = shrunk(y)
        if inner is None:
            continue
        for p in m.samples(x, 4):
            if m.nearest(inner, (0, 0, 0), py.back(px(p))) < EPS:
                return True
    return False


def check_overlaps(variant, models):
    """The built hangar: racks, suits, posts, beams and skirts must not run into each other or into the room above the pad.
    A rack and its own light may touch."""
    out, seen = [], set()
    all_ = instances(models)
    boxes = [[(e, aabb(e, place)) for e in elems] for _, _, place, elems in all_]
    for i, (la, pa, pla, ea) in enumerate(all_):
        for j in range(i + 1, len(all_)):
            lb, pb, plb, eb = all_[j]
            if pa == pb and pa in ("suit", "post", "post_top"):
                continue
            if {pa, pb} <= {"post", "post_top"} or {pa, pb} == {"suit", "clear"}:
                continue
            same_rack = pla.label == plb.label or pla.label.endswith(plb.label) or plb.label.endswith(pla.label)
            if same_rack and {pa, pb} <= {"rack", "rack_light"}:
                continue
            for e, (lo, hi) in boxes[i]:
                for f, (lo2, hi2) in boxes[j]:
                    if any(lo[k] >= hi2[k] - SINK or lo2[k] >= hi[k] - SINK for k in range(3)):
                        continue
                    if meets(e, pla, f, plb):
                        key = (pa, e.get("name", "?"), pb, f.get("name", "?"))
                        if key not in seen:
                            seen.add(key)
                            out.append(f"{variant}: {pa} '{e.get('name', '?')}' ({la}) runs into {pb} '{f.get('name', '?')}' ({lb})")
    return out


def check_variant(variant):
    out, models, drawn = [], {}, 0
    for part, info in m.SPEC["parts"].items():
        problems, found = check_part(variant, part, info)
        out += problems + check_project(variant, part)
        if found:
            models[part] = found
            if not info.get("block"):
                drawn += sum(len(e.get("faces", {})) for e, _ in found) * len(m.places(part))
    if drawn > m.SPEC["drawn_faces"]:
        out.append(f"{variant}: {drawn} faces drawn by the code (4 beams, 4 skirts, 6 racks and lights), at most {m.SPEC['drawn_faces']}")
    for part in m.SPEC["walk"]["parts"]:
        if part in models:
            out += check_walk(variant, part, models[part])
    out += check_post(variant, models)
    out += check_overlaps(variant, models)
    try:
        if not json.load(open(os.path.join(m.BASE, variant, "variant.json"), encoding="utf-8")).get("name"):
            raise ValueError
    except (OSError, ValueError):
        out.append(f"{variant}/variant.json: needs a \"name\"")
    folder = os.path.join(m.BASE, variant, "textures")
    names = sorted(os.listdir(folder)) if os.path.isdir(folder) else []
    for name in names:
        if name.endswith(".png"):
            out += check_png(os.path.join(folder, name))
        if name.lower() != name or " " in name:
            out.append(f"{variant}/textures/{name}: lower case and underscores only")
    print(f"{variant}: {len(models)} parts, {drawn} faces drawn by the code, {len(out)} problem(s)")
    return out


def main():
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("variants", nargs="*")
    args = args.parse_args()
    names = args.variants or sorted({"a", "b"} | set(m.variants()))
    problems = [p for v in names for p in check_variant(v)]
    print("\n".join(problems) if problems else "OK")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
