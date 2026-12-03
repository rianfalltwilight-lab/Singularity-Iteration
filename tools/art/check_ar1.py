#!/usr/bin/env python3
"""Check batch AR1 (the parts of the Armory holo table), docs/art/batches/AR1.md. All sizes come from docs/art/ar1/spec.json.

Usage, from the folder that holds docs/ and tools/:
  python3 tools/art/check_ar1.py [variant ...]
Without names it checks a, b and c and every other folder of docs/art/ar1 that has models/. Prints OK, or one line per
problem and exits 1. Needs Pillow.
"""
import argparse
import json
import os
import sys

from PIL import Image

import ar1_common as m

EPS = 1e-4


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
    above, holo = m.SPEC["above"], m.SPEC["holo"]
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
        if part in above["parts"] and max(p[1] for p in pts) > above["y"] + EPS:
            if not any(all(lo[i] - EPS <= p[i] <= hi[i] + EPS for p in pts for i in range(3)) for lo, hi in above["mounts"]):
                out.append(f"{name}: above y {above['y']} only the arm mounts ({above['mounts']}) may stand")
        if part in holo["parts"] and any(m.in_holo(p) for p in m.samples(e)):
            out.append(f"{name}: in the room of the iris and the hologram (hexagon of {holo['radius']} round the middle, "
                       f"y {holo['bottom']} to {holo['top']})")
        for face, data in e.get("faces", {}).items():
            if face not in m.FACES:
                out.append(f"{name}: unknown face {face}")
                continue
            ref = m.resolve(data.get("texture", ""), textures)
            if not ref.startswith(m.SPEC["texture_prefix"]):
                out.append(f"{name} {face}: texture '{data.get('texture')}' is '{ref}', expected {m.SPEC['texture_prefix']}...")
                continue
            if not os.path.exists(m.texture_path(variant, ref)):
                out.append(f"{name} {face}: {os.path.relpath(m.texture_path(variant, ref), m.ROOT)} is missing")
                continue
            # one texture pixel for each unit
            w, h = m.image(variant, ref).size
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


def check_named(variant, part, found):
    """The screen and the status rail: the code draws on them, so they must be there and cover their spot."""
    out = []
    for name, rule in m.SPEC["named"].items():
        hits = [e for e, _ in found if e.get("name") == name]
        if len(hits) != 1:
            out.append(f"{variant}/{part}: needs exactly one element named '{name}' (has {len(hits)})")
            continue
        e = hits[0]
        (u0, v0), (u1, v1) = rule["covers"]
        lo, hi = rule["plane"]
        if (e.get("rotation") or {}).get("angle"):
            out.append(f"{variant}/{part} '{name}': must not be turned")
        elif rule["face"] not in e.get("faces", {}):
            out.append(f"{variant}/{part} '{name}': needs its {rule['face']} face")
        elif rule["face"] == "north":
            if not (e["from"][0] <= u0 + EPS and e["to"][0] >= u1 - EPS and e["from"][1] <= v0 + EPS and e["to"][1] >= v1 - EPS):
                out.append(f"{variant}/{part} '{name}': its north face must cover x {u0}..{u1}, y {v0}..{v1}")
            if not lo - EPS <= e["from"][2] <= hi + EPS:
                out.append(f"{variant}/{part} '{name}': its north face is at z {e['from'][2]}, must be {lo} to {hi}")
        else:
            if not (e["from"][0] <= u0 + EPS and e["to"][0] >= u1 - EPS and e["from"][2] <= v0 + EPS and e["to"][2] >= v1 - EPS):
                out.append(f"{variant}/{part} '{name}': its top must cover x {u0}..{u1}, z {v0}..{v1}")
            if not lo - EPS <= e["to"][1] <= hi + EPS:
                out.append(f"{variant}/{part} '{name}': its top is at y {e['to'][1]}, must be {lo} to {hi}")
    return out


def check_flush(variant, part, found):
    """Cables meet the table in the middle of its sides, so these must lie on the block's edge."""
    rule, out = m.SPEC["flush"], []
    (lo, hi), (bottom, top) = rule["span"], rule["height"]
    for face in rule["faces"]:
        axis, side = {"west": (0, 0), "east": (0, 1), "south": (2, 1)}[face]
        across = 2 - axis
        missing = 0
        for s in range(lo, hi):
            for y in range(bottom, top):
                missing += not any(face in e.get("faces", {}) and not (e.get("rotation") or {}).get("angle")
                                   and (e["to"][axis] == 16 if side else e["from"][axis] == 0)
                                   and e["from"][across] <= s and e["to"][across] >= s + 1 and e["from"][1] <= y and e["to"][1] >= y + 1
                                   for e, _ in found)
        if missing:
            out.append(f"{variant}/{part}: {face} side: {missing} of {(hi - lo) * (top - bottom)} cells of {lo}..{hi} x y {bottom}..{top} are not on the block's edge")
    return out


def check_arms(variant, models):
    """The arms, put where the code puts them (folded, half way, working), must not sink into the table. The shoulder joint
    of the upper arm sits on its mount, so the upper arm may touch the mounts."""
    if "table" not in models:
        return []
    arms, out = m.SPEC["arms"], []
    sink, mounts = arms["sink"], m.SPEC["above"]["mounts"]
    shrunk = []
    for e, _ in models["table"]:
        a, b = e["from"], e["to"]
        if all(b[i] - a[i] > 2 * sink for i in range(3)):
            mount = any(all(lo[i] - EPS <= p[i] <= hi[i] + EPS for p in m.corners(e) for i in range(3)) for lo, hi in mounts)
            shrunk.append(({**e, "from": [v + sink for v in a], "to": [v - sink for v in b]}, e.get("name", "?"), mount))
    for part, info in m.SPEC["parts"].items():
        if "arm" not in info or part not in models:
            continue
        for w in arms["poses"]:
            for side in (-1, 1):
                hit = set()
                for e, _ in models[part]:
                    for p in m.samples(e, 2):
                        q = m.arm_place(info["arm"], p, side, w)
                        hit.update(name for t, name, mount in shrunk
                                   if not (mount and info["arm"] == "upper") and m.nearest(t, (0, 0, 0), q) < EPS)
                if hit:
                    out.append(f"{variant}/{part}: the {'left' if side < 0 else 'right'} arm at work {w} sinks into the table "
                               f"({', '.join(sorted(hit))})")
    return out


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


def check_variant(variant):
    out, models, faces = [], {}, 0
    for part, info in m.SPEC["parts"].items():
        problems, found = check_part(variant, part, info)
        out += problems + check_project(variant, part)
        if found:
            models[part] = found
            if part != "table_on":
                faces += sum(len(e.get("faces", {})) for e, _ in found) * (2 if "arm" in info else 1)
    if faces > m.SPEC["max_faces"]:
        out.append(f"{variant}: {faces} faces (the table and both arms), at most {m.SPEC['max_faces']}")
    for part in ("table", "table_on"):
        if part in models:
            out += check_named(variant, part, models[part])
    for part in m.SPEC["flush"]["parts"]:
        if part in models:
            out += check_flush(variant, part, models[part])
    if "table" in models and "table_on" in models:
        shape = lambda p: sorted(str((e.get("name"), e["from"], e["to"], e.get("rotation"))) for e, _ in models[p])
        if shape("table") != shape("table_on"):
            out.append(f"{variant}: table and table_on must have the same elements (only textures and light differ)")
    out += check_arms(variant, models)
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
    print(f"{variant}: {len(models)} parts, {faces} faces, {len(out)} problem(s)")
    return out


def main():
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("variants", nargs="*")
    args = args.parse_args()
    names = args.variants or sorted({"a", "b", "c"} | set(m.variants()))
    problems = [p for v in names for p in check_variant(v)]
    print("\n".join(problems) if problems else "OK")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
