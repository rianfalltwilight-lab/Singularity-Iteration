#!/usr/bin/env python3
"""
AR2 Stage-1 Generator: Singularity Iteration Armory Hangar (3x3x3 Multiblock)
Unified with AR1 Variant B ("阶梯基座" — white ceramic panels, stepped chamfers, dark gunmetal waist/recesses, subtle cyan).
Generates two distinctly silhouetted variants (8 parts each):
  - a: Open Apron (开放停机坪) — slender posts, slim white beam with bottom cyan light line,
       low stepped white safety curb, open spine suit-hanger racks with overhead shoulder cantilever.
  - b: Service Alcoves (整备舱位) — heavy base/capital posts, thick grooved box beams,
       heavy beveled apron skirt, semi-enclosed maintenance bay racks with side cowls & overhead floodlight.

Uses only Python standard library + Pillow.
Strict compliance with docs/art/ar2/spec.json and tools/art/check_ar2.py.
"""

import base64
import io
import json
import math
import os
import sys
import uuid
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
AR2_DIR = os.path.join(ROOT, "docs", "art", "ar2")
TEX_PREFIX = "mio_icif:block/armory/hangar/"

# =============================================================================
# Singularity Iteration Armory Palette (identical family to AR1 Variant B)
# =============================================================================
PAL = {
    # White ceramic (pillars, racks, beams, curbs)
    "wh1": (244, 247, 250, 255),  # #F4F7FA
    "wh2": (238, 242, 246, 255),  # #EEF2F6
    "wh3": (231, 237, 243, 255),  # #E7EDF3
    "wh4": (227, 233, 239, 255),  # #E3E9EF
    "seam": (194, 204, 216, 255), # #C2CCD8
    # Deck anti-slip grey-white (1 step darker than pure ceramic so 3x3 floor isn't glaring!)
    "dk_w1": (214, 222, 230, 255),
    "dk_w2": (198, 207, 217, 255),
    "dk_w3": (180, 190, 202, 255),
    "st_lt": (144, 156, 170, 255),
    # Gunmetal machinery & deck borders
    "gm1": (61, 70, 82, 255),     # #3D4652
    "gm2": (56, 64, 75, 255),     # #38404B
    "gm3": (47, 53, 62, 255),     # #2F353E
    "gm4": (43, 49, 58, 255),     # #2B313A
    "gm5": (39, 45, 54, 255),     # #272D36
    "gap": (27, 32, 39, 255),     # #1B2027
    # Well & dark pad ring
    "wl1": (46, 55, 68, 255),     # #2E3744
    "wl2": (34, 44, 56, 255),     # #222C38
    "wl3": (26, 32, 40, 255),     # #1A2028
    "wl4": (18, 23, 30, 255),     # #12171E
    # Cyan glow (ONLY on beam/skirt _glow elements, plus subtle unlit well ring!)
    "cy1": (152, 248, 255, 255),  # #98F8FF
    "cy2": (48, 226, 255, 255),   # #30E2FF
    "cy3": (18, 152, 196, 255),   # #1298C4
    "cy4": (45, 72, 88, 255),     # #2D4858
    # Neutral grey-white for tinted rack_light (max-min <= 8)
    "lt1": (246, 248, 250, 255),
    "lt2": (218, 220, 224, 255),
    "lt3": (184, 186, 190, 255),
}


# =============================================================================
# 2D Shelf Atlas Packer (exact 1:1 pixel density UV on 64x64 / 16x16 PNGs)
# =============================================================================
class Atlas:
    def __init__(self, name: str, size: int = 64, bg=None):
        self.name = name
        self.size = size
        self.img = Image.new("RGBA", (size, size), bg or PAL["wh3"])
        self.x = 0
        self.y = 0
        self.row_h = 0
        self.cache = {}

    def alloc(self, w: int, h: int, key=None):
        if key is not None and key in self.cache:
            return self.cache[key]
        if w > self.size or h > self.size:
            raise ValueError(f"Sprite {w}x{h} exceeds atlas {self.name} ({self.size})")
        if self.x + w > self.size:
            self.x = 0
            self.y += self.row_h
            self.row_h = 0
        if self.y + h > self.size:
            raise ValueError(f"Atlas {self.name} ({self.size}x{self.size}) overflow at {w}x{h}")
        pos = (self.x, self.y)
        self.x += w
        self.row_h = max(self.row_h, h)
        if key is not None:
            self.cache[key] = pos
        return pos

    def save(self, folder: str):
        os.makedirs(folder, exist_ok=True)
        path = os.path.join(folder, f"{self.name}.png")
        self.img.save(path, format="PNG", interlace=0)
        return path


# =============================================================================
# Pixel-Art Painters (AR1-b Stepped Ceramic + Gunmetal Aesthetic)
# =============================================================================
def paint_ceramic(w: int, h: int, rivets=True, groove_y=None, groove_x=None):
    im = Image.new("RGBA", (w, h), PAL["wh3"])
    px = im.load()
    for x in range(w):
        px[x, 0] = PAL["wh1"]
        if h > 1:
            px[x, h - 1] = PAL["seam"]
    for y in range(h):
        px[0, y] = PAL["wh1"]
        if w > 1:
            px[w - 1, y] = PAL["wh4"]
    for y in range(1, h - 1):
        c = PAL["wh2"] if y < h // 2 else PAL["wh3"]
        for x in range(1, w - 1):
            px[x, y] = c
    if groove_y is not None and 1 <= groove_y < h - 1:
        for x in range(1, w - 1):
            px[x, groove_y] = PAL["seam"]
    if groove_x is not None and 1 <= groove_x < w - 1:
        for y in range(1, h - 1):
            px[groove_x, y] = PAL["seam"]
    if rivets and w >= 5 and h >= 5:
        for rx, ry in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            px[rx, ry] = PAL["st_lt"]
    return im


def paint_gunmetal(w: int, h: int, tone="mid", louvers=False, bolts=False):
    if tone == "light":
        c_hi, c_mid, c_sh = PAL["st_lt"], PAL["gm1"], PAL["gm4"]
    elif tone == "deep":
        c_hi, c_mid, c_sh = PAL["gm3"], PAL["gm5"], PAL["gap"]
    else:
        c_hi, c_mid, c_sh = PAL["gm1"], PAL["gm3"], PAL["gap"]
    im = Image.new("RGBA", (w, h), c_mid)
    px = im.load()
    for x in range(w):
        px[x, 0] = c_hi
        if h > 1:
            px[x, h - 1] = c_sh
    for y in range(h):
        px[0, y] = c_hi
        if w > 1:
            px[w - 1, y] = c_sh
    if louvers and w >= 4 and h >= 4:
        for y in range(1, h - 1):
            for x in range(1, w - 1):
                px[x, y] = PAL["gap"] if y % 2 == 0 else PAL["gm2"]
    if bolts and w >= 4 and h >= 4:
        for rx, ry in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            px[rx, ry] = PAL["st_lt"]
    return im


def paint_deck_top(w: int, h: int, heavy=False):
    """
    4-way symmetric 16x16 walkable hangar deck top:
    Gunmetal outer border + subtle anti-slip grey-white plate (1 step darker than pure white)
    so 3x3 tiling looks crisp, non-glaring, and seamless from every direction!
    """
    im = Image.new("RGBA", (w, h), PAL["dk_w2"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            # 1px gunmetal outer border so adjacent decks form a crisp 2px industrial deck seam
            if x in (0, w - 1) or y in (0, h - 1):
                px[x, y] = PAL["gm2"] if (x == 0 or y == 0) else PAL["gm4"]
            elif x in (1, w - 2) or y in (1, h - 2):
                px[x, y] = PAL["dk_w1"] if (x == 1 or y == 1) else PAL["dk_w3"]
            else:
                # Subtle 4-way symmetric anti-slip tread & central recessed cross seam
                if heavy and (x in (7, 8) or y in (7, 8)):
                    px[x, y] = PAL["dk_w3"]
                elif (x in (4, 11) and y in (4, 11)):
                    px[x, y] = PAL["st_lt"]
                else:
                    px[x, y] = PAL["dk_w2"] if (x + y < w) else PAL["dk_w2"]
    # Corner socket tie-downs (4-way symmetric)
    for rx, ry in ((2, 2), (w - 3, 2), (2, h - 3), (w - 3, h - 3)):
        if 0 <= rx < w and 0 <= ry < h:
            px[rx, ry] = PAL["gm2"]
    return im


def paint_pad_top_strip(w: int, h: int, x0: float, z0: float):
    """
    Paints a sub-rectangle [x0..x0+w, z0..z0+h] of the 16x16 launch pad top surface!
    - Central r <= 8.0 is flat dark gunmetal (#222C38 / #1A2028) so the code's cyan light ring (r=6.4..7.5) pops!
    - Outer corners match the deck's gunmetal border + grey-white anti-slip corners.
    - North edge (z < 3, x in 6..10) has crisp north-pointing launch alignment chevrons!
    """
    im = Image.new("RGBA", (w, h), PAL["wl3"])
    px = im.load()
    for j in range(h):
        for i in range(w):
            gx = x0 + i + 0.5
            gz = z0 + j + 0.5
            r = math.hypot(gx - 8.0, gz - 8.0)
            if gx < 1.0 or gx > 15.0 or gz < 1.0 or gz > 15.0:
                # Outer block border matches deck border seamlessly!
                px[i, j] = PAL["gm2"] if (gx < 1.0 or gz < 1.0) else PAL["gm4"]
            elif r <= 8.1:
                # Flat dark gunmetal ring zone so code's cyan ring (6.4..7.5) reads with high contrast!
                if 6.1 <= r <= 7.8:
                    px[i, j] = PAL["wl4"]
                else:
                    px[i, j] = PAL["wl2"]
            else:
                px[i, j] = PAL["dk_w2"]
            # North-pointing alignment marker at north edge (z < 2.5, x around 8)
            if gz < 2.6 and 6.5 < gx < 9.5:
                px[i, j] = PAL["wh2"] if (gz < 1.6 and 7.2 < gx < 8.8) else PAL["st_lt"]
    return im


def paint_well_floor(w: int, h: int):
    """Dark launch shaft floor at y=11 with subtle unlit cyan-slate concentric ring."""
    im = Image.new("RGBA", (w, h), PAL["wl4"])
    px = im.load()
    cx, cy = w / 2.0, h / 2.0
    for y in range(h):
        for x in range(w):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if 3.2 <= d <= 4.2:
                px[x, y] = PAL["cy4"]
            elif 1.6 <= d <= 2.3:
                px[x, y] = PAL["wl1"]
            else:
                px[x, y] = PAL["wl4"]
    return im


def paint_cyan_glow(w: int, h: int):
    im = Image.new("RGBA", (w, h), PAL["cy2"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            if (w >= 3 and x in (0, w - 1)) or (h >= 3 and y in (0, h - 1)):
                px[x, y] = PAL["cy3"]
            else:
                px[x, y] = PAL["cy1"] if (x + y) % 2 == 0 else PAL["cy2"]
    return im


def paint_tinted_grey(w: int, h: int):
    """Pure neutral grey-white for rack_light (max(rgb)-min(rgb) <= 6 << 24)."""
    im = Image.new("RGBA", (w, h), PAL["lt2"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            if x == 0 or y == 0:
                px[x, y] = PAL["lt1"]
            elif x == w - 1 or y == h - 1:
                px[x, y] = PAL["lt3"]
            else:
                px[x, y] = PAL["lt1"] if (x + y) % 2 == 0 else PAL["lt2"]
    return im


# =============================================================================
# Model & Blockbench Builder
# =============================================================================
ALL_FACES = ("north", "south", "west", "east", "up", "down")


def face_dims(face, fr, to):
    dx, dy, dz = to[0] - fr[0], to[1] - fr[1], to[2] - fr[2]
    return {
        "north": (dx, dy),
        "south": (dx, dy),
        "west": (dz, dy),
        "east": (dz, dy),
        "up": (dx, dz),
        "down": (dx, dz),
    }[face]


class PartBuilder:
    def __init__(self, variant: str, part: str, atlases: dict, particle_key: str):
        self.variant = variant
        self.part = part
        self.atlases = atlases
        self.particle_key = particle_key
        self.elements = []
        self.used_atlases = {particle_key}

    def add_box(self, name: str, fr, to, face_painters: dict,
                rotation=None, glow_faces=None, skip_faces=None):
        skip = set(skip_faces or ())
        glow = set(glow_faces or ())
        faces_json = {}
        for f in ALL_FACES:
            if f in skip:
                continue
            w_u, h_u = face_dims(f, fr, to)
            if w_u <= 0 or h_u <= 0:
                continue
            spec = face_painters.get(f, face_painters.get("default"))
            if spec is None:
                continue
            atlas_key, sprite_key, painter_fn = spec
            self.used_atlases.add(atlas_key)
            atlas = self.atlases[atlas_key]
            alloc_w, alloc_h = math.ceil(w_u - 1e-6), math.ceil(h_u - 1e-6)
            full_key = (sprite_key, alloc_w, alloc_h) if sprite_key is not None else None
            if full_key is not None and full_key in atlas.cache:
                px, py = atlas.cache[full_key]
            else:
                sprite = painter_fn(alloc_w, alloc_h)
                px, py = atlas.alloc(alloc_w, alloc_h, key=full_key)
                atlas.img.paste(sprite, (px, py))
            s = 16.0 / atlas.size
            uv = [
                round(px * s, 5),
                round(py * s, 5),
                round((px + w_u) * s, 5),
                round((py + h_u) * s, 5),
            ]
            fdata = {"uv": uv, "texture": f"#{atlas_key}"}
            if f in glow:
                fdata["neoforge_data"] = {"block_light": 15, "sky_light": 15}
            faces_json[f] = fdata

        elem = {
            "name": name,
            "from": [round(v, 4) for v in fr],
            "to": [round(v, 4) for v in to],
            "faces": faces_json,
        }
        if rotation is not None:
            elem["rotation"] = dict(rotation)
        self.elements.append(elem)

    def build_model_json(self):
        textures = {"particle": f"{TEX_PREFIX}{self.atlases[self.particle_key].name}"}
        for k in sorted(self.used_atlases):
            textures[k] = f"{TEX_PREFIX}{self.atlases[k].name}"
        return {
            "credit": "Generated by tools/art/ar2_build.py for Singularity Iteration AR2",
            "texture_size": [self.atlases[self.particle_key].size, self.atlases[self.particle_key].size],
            "textures": textures,
            "elements": self.elements,
        }

    def build_bbmodel_json(self):
        tex_keys = sorted(self.used_atlases)
        key_to_idx = {k: i for i, k in enumerate(tex_keys)}
        bb_textures = []
        for idx, k in enumerate(tex_keys):
            atlas = self.atlases[k]
            buf = io.BytesIO()
            atlas.img.save(buf, format="PNG", interlace=0)
            b64 = base64.b64encode(buf.getvalue()).decode("ascii")
            bb_textures.append({
                "path": f"../textures/{atlas.name}.png",
                "name": f"{atlas.name}.png",
                "folder": "block/armory/hangar",
                "namespace": "mio_icif",
                "id": str(idx),
                "width": atlas.size,
                "height": atlas.size,
                "uv_width": atlas.size,
                "uv_height": atlas.size,
                "particle": (k == self.particle_key),
                "mode": "bitmap",
                "saved": True,
                "uuid": str(uuid.uuid5(uuid.NAMESPACE_DNS, f"ar2.{self.variant}.{self.part}.tex.{k}")),
                "source": f"data:image/png;base64,{b64}",
            })

        bb_elements = []
        outliner = []
        for idx, e in enumerate(self.elements):
            el_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"ar2.{self.variant}.{self.part}.el.{idx}.{e['name']}"))
            outliner.append(el_uuid)
            bb_faces = {}
            for f, fd in e["faces"].items():
                tk = fd["texture"].lstrip("#")
                bb_faces[f] = {"uv": list(fd["uv"]), "texture": key_to_idx[tk]}
            bb_el = {
                "name": e["name"],
                "box_uv": False,
                "rescale": False,
                "locked": False,
                "from": list(e["from"]),
                "to": list(e["to"]),
                "autouv": 0,
                "color": idx % 8,
                "origin": list(e["rotation"]["origin"]) if "rotation" in e else [8, 8, 8],
                "faces": bb_faces,
                "type": "cube",
                "uuid": el_uuid,
            }
            if "rotation" in e:
                rot = e["rotation"]
                axis_idx = {"x": 0, "y": 1, "z": 2}[rot["axis"]]
                vec = [0, 0, 0]
                vec[axis_idx] = rot["angle"]
                bb_el["rotation"] = vec
            bb_elements.append(bb_el)

        return {
            "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
            "name": f"ar2_{self.variant}_{self.part}",
            "model_identifier": f"ar2_{self.variant}_{self.part}",
            "visible_box": [1, 1, 0],
            "variable_placeholders": "",
            "resolution": {"width": 64, "height": 64},
            "elements": bb_elements,
            "outliner": outliner,
            "textures": bb_textures,
        }

    def write(self):
        vdir = os.path.join(AR2_DIR, self.variant)
        mdir = os.path.join(vdir, "models")
        bdir = os.path.join(vdir, "blockbench")
        os.makedirs(mdir, exist_ok=True)
        os.makedirs(bdir, exist_ok=True)
        with open(os.path.join(mdir, f"{self.part}.json"), "w", encoding="utf-8") as f:
            json.dump(self.build_model_json(), f, indent=2)
        with open(os.path.join(bdir, f"{self.part}.bbmodel"), "w", encoding="utf-8") as f:
            json.dump(self.build_bbmodel_json(), f, indent=2)


# =============================================================================
# Shared Pad & Deck Builders (AR1-b Stepped Plinth Architecture, NO glow!)
# =============================================================================
def build_pad_block(pb: PartBuilder, variant: str):
    """
    Launch pad block (0..16, 0..16, 0..16):
      - AR1-b stepped base (y 0..3) -> recessed dark gunmetal waist (y 3..11) -> upper deck (y 11..16)
      - Hexagonal iris well (r=5.5, flat=4.76, y 11..16) completely clear!
      - Integer-aligned deck strips (z 0..3, z 13..16, x 0..2, x 14..16) cover 100% of walkable cells!
    """
    cer = ("pad", f"{variant}_pad_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
    gm = ("pad", f"{variant}_pad_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    gm_dp = ("pad", f"{variant}_pad_gmdp", lambda w, h: paint_gunmetal(w, h, tone="deep", louvers=True))
    w_fl = ("pad", f"{variant}_pad_wfl", lambda w, h: paint_well_floor(w, h))

    def top_sp(tag, x0, z0):
        return ("pad", f"{variant}_ptop_{tag}", lambda w, h: paint_pad_top_strip(w, h, x0, z0))

    pb.add_box("pad_base_plinth", [0, 0, 0], [16, 3, 16], {"default": cer, "down": gm}, skip_faces=("up",))
    pb.add_box("pad_waist_core", [1, 3, 1], [15, 11, 15], {"default": gm_dp, "up": w_fl}, skip_faces=("down",))

    # Integer deck strips covering every 1x1 cell outside r=7.5 (all remaining inner cells have hypot <= 7.11 < 7.5!)
    pb.add_box("pad_deck_n", [0, 11, 0], [16, 16, 3], {"default": cer, "up": top_sp("n", 0, 0), "south": gm_dp})
    pb.add_box("pad_deck_s", [0, 11, 13], [16, 16, 16], {"default": cer, "up": top_sp("s", 0, 13), "north": gm_dp})
    pb.add_box("pad_deck_w", [0, 11, 3], [2, 16, 13], {"default": cer, "up": top_sp("w", 0, 3), "east": gm_dp}, skip_faces=("north", "south"))
    pb.add_box("pad_deck_e", [14, 11, 3], [16, 16, 13], {"default": cer, "up": top_sp("e", 14, 3), "west": gm_dp}, skip_faces=("north", "south"))
    # 4 corner framing blocks ([2..4, 11..16, 3..5] -> inner corner (4,y,5) has 4 + 3/1.732 = 5.73 > 5.5!)
    pb.add_box("pad_chamfer_nw", [2, 11, 3], [4, 16, 5], {"default": gm_dp, "up": top_sp("nw", 2, 3)}, skip_faces=("north", "west"))
    pb.add_box("pad_chamfer_ne", [12, 11, 3], [14, 16, 5], {"default": gm_dp, "up": top_sp("ne", 12, 3)}, skip_faces=("north", "east"))
    pb.add_box("pad_chamfer_sw", [2, 11, 11], [4, 16, 13], {"default": gm_dp, "up": top_sp("sw", 2, 11)}, skip_faces=("south", "west"))
    pb.add_box("pad_chamfer_se", [12, 11, 11], [14, 16, 13], {"default": gm_dp, "up": top_sp("se", 12, 11)}, skip_faces=("south", "east"))


def build_deck_block(pb: PartBuilder, variant: str, heavy: bool):
    cer = ("deck", f"{variant}_dk_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
    gm = ("deck", f"{variant}_dk_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    gm_dp = ("deck", f"{variant}_dk_gmdp", lambda w, h: paint_gunmetal(w, h, tone="deep", louvers=True))
    top_sp = ("deck", f"{variant}_dk_top", lambda w, h: paint_deck_top(w, h, heavy=heavy))

    pb.add_box("deck_base_step", [0, 0, 0], [16, 3, 16], {"default": cer, "down": gm}, skip_faces=("up",))
    pb.add_box("deck_waist", [1, 3, 1], [15, 13, 15], {"default": gm_dp}, skip_faces=("down", "up"))
    pb.add_box("deck_rib_n", [5, 3, 0], [11, 13, 1], {"default": gm}, skip_faces=("south", "down", "up"))
    pb.add_box("deck_rib_s", [5, 3, 15], [11, 13, 16], {"default": gm}, skip_faces=("north", "down", "up"))
    pb.add_box("deck_rib_w", [0, 3, 5], [1, 13, 11], {"default": gm}, skip_faces=("east", "down", "up"))
    pb.add_box("deck_rib_e", [15, 3, 5], [16, 13, 11], {"default": gm}, skip_faces=("west", "down", "up"))
    pb.add_box("deck_top_slab", [0, 13, 0], [16, 16, 16], {"default": cer, "up": top_sp})


# =============================================================================
# VARIANT A: Open Apron (开放停机坪 — 轻盈开阔露天停机坪)
# =============================================================================
def build_variant_a():
    atlases = {
        "pad": Atlas("pad", 64),
        "deck": Atlas("deck", 64),
        "main": Atlas("main", 64),
        "trim": Atlas("trim", 64),
        "light": Atlas("light", 16, bg=PAL["lt2"]),
    }
    builders = []

    # 1 & 2: pad & deck
    pb = PartBuilder("a", "pad", atlases, "pad")
    build_pad_block(pb, "a")
    builders.append(pb)

    pb = PartBuilder("a", "deck", atlases, "deck")
    build_deck_block(pb, "a", heavy=False)
    builders.append(pb)

    cer = ("main", "a_cer", lambda w, h: paint_ceramic(w, h, rivets=False))
    cer_rv = ("main", "a_cer_rv", lambda w, h: paint_ceramic(w, h, rivets=True))
    gm = ("main", "a_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    gm_dp = ("main", "a_gm_dp", lambda w, h: paint_gunmetal(w, h, tone="deep"))
    cy_gl = ("trim", "a_cy_gl", lambda w, h: paint_cyan_glow(w, h))
    lt_sp = ("light", "a_lt", lambda w, h: paint_tinted_grey(w, h))

    # 3 & 4: post & post_top (5.5..10.5, 0..16, 5.5..10.5 — slender, crisp 4-way symmetric ceramic shaft!)
    pb = PartBuilder("a", "post", atlases, "main")
    pb.add_box("post_foot", [5.5, 0, 5.5], [10.5, 2, 10.5], {"default": gm})
    pb.add_box("post_shaft", [6.25, 2, 6.25], [9.75, 15, 9.75], {"default": cer}, skip_faces=("down", "up"))
    pb.add_box("post_mid_collar", [6, 15, 6], [10, 16, 10], {"default": gm})
    builders.append(pb)

    pb = PartBuilder("a", "post_top", atlases, "main")
    pb.add_box("ptop_collar_lo", [6, 0, 6], [10, 1, 10], {"default": gm})
    pb.add_box("ptop_shaft", [6.25, 1, 6.25], [9.75, 12, 9.75], {"default": cer}, skip_faces=("down", "up"))
    pb.add_box("ptop_head_node", [5.5, 12, 5.5], [10.5, 16, 10.5], {"default": cer_rv, "down": gm})
    builders.append(pb)

    # 5: beam (2.5..29.5, 12..16, 4..12) — slim white beam + glowing cyan bottom strip!
    pb = PartBuilder("a", "beam", atlases, "main")
    pb.add_box("beam_spar", [2.5, 13.5, 6], [29.5, 16, 10], {"default": cer, "up": cer_rv}, skip_faces=("west", "east"))
    pb.add_box("beam_line_glow", [3, 12.5, 7], [29, 13.5, 9], {"default": cy_gl},
               glow_faces=("north", "south", "down", "west", "east"), skip_faces=("up",))
    builders.append(pb)

    # 6: skirt (-16..32, 0..18, -1..2) — clean thin outer cladding + low white stepped safety curb!
    pb = PartBuilder("a", "skirt", atlases, "trim")
    t_cer = ("trim", "a_sk_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
    t_gm = ("trim", "a_sk_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    t_dp = ("trim", "a_sk_dp", lambda w, h: paint_gunmetal(w, h, tone="deep"))

    for idx, x0 in enumerate((-16, 0, 16)):
        pb.add_box(f"skirt_fascia_top_{idx}", [x0, 13, -1], [x0 + 16, 16, 0], {"default": t_cer}, skip_faces=("south",))
        pb.add_box(f"skirt_fascia_bot_{idx}", [x0, 0, -1], [x0 + 16, 3, 0], {"default": t_gm}, skip_faces=("south",))
        pb.add_box(f"skirt_waist_trim_{idx}", [x0, 3, -1], [x0 + 16, 5, 0], {"default": t_dp}, skip_faces=("south", "up", "down"))
    # Outer curb lip (z -1..0, full -16..32) + inner curb step (z 0..1, -16..31) -> zero corner notch & zero overlap!
    pb.add_box("curb_out_w", [-16, 16, -1], [2, 17, 0], {"default": t_cer}, skip_faces=("south", "down"))
    pb.add_box("curb_out_e", [14, 16, -1], [32, 17, 0], {"default": t_cer}, skip_faces=("south", "down"))
    pb.add_box("curb_in_w", [-16, 16, 0], [2, 17, 1], {"default": t_cer}, skip_faces=("north",))
    pb.add_box("curb_in_e", [14, 16, 0], [31, 17, 1], {"default": t_cer}, skip_faces=("north",))
    # Symmetric accent light strips on both sides of the open walk-on gap (centered around x=8!)
    pb.add_box("curb_light_w_glow", [-12, 17, -1], [-4, 18, 0], {"default": cy_gl},
               glow_faces=("north", "up", "west", "east"), skip_faces=("south", "down"))
    pb.add_box("curb_light_e_glow", [20, 17, -1], [28, 18, 0], {"default": cy_gl},
               glow_faces=("north", "up", "west", "east"), skip_faces=("south", "down"))
    builders.append(pb)

    # 7: rack (3..13, 0..28, 3.5..13)
    pb = PartBuilder("a", "rack", atlases, "main")
    pb.add_box("rack_footpad", [4, 0, 5], [12, 1, 12], {"default": gm, "up": cer_rv})
    pb.add_box("rack_spine", [6.5, 1, 10.2], [9.5, 22, 12], {"default": cer, "north": gm_dp}, skip_faces=("down", "up"))
    pb.add_box("rack_fin", [7.2, 1, 12], [8.8, 14, 13], {"default": gm}, skip_faces=("north", "down"))
    pb.add_box("rack_waist_yoke", [4.5, 10, 10.1], [11.5, 13, 11.5], {"default": gm})
    pb.add_box("rack_cantilever", [6, 22, 6], [10, 24, 12], {"default": cer})
    pb.add_box("hanger_grip_w", [4.5, 20.4, 6.5], [6.5, 22, 8.5], {"default": gm})
    pb.add_box("hanger_grip_e", [9.5, 20.4, 6.5], [11.5, 22, 8.5], {"default": gm})
    builders.append(pb)

    # 8: rack_light
    pb = PartBuilder("a", "rack_light", atlases, "light")
    pb.add_box("spine_light_w_glow", [5.2, 14, 10.3], [6.2, 21, 11.5], {"default": lt_sp}, glow_faces=ALL_FACES)
    pb.add_box("spine_light_e_glow", [9.8, 14, 10.3], [10.8, 21, 11.5], {"default": lt_sp}, glow_faces=ALL_FACES)
    pb.add_box("head_light_glow", [6.5, 22.5, 4.8], [9.5, 23.5, 5.9], {"default": lt_sp}, glow_faces=ALL_FACES)
    builders.append(pb)

    tdir = os.path.join(AR2_DIR, "a", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    for pb_item in builders:
        pb_item.write()
    with open(os.path.join(AR2_DIR, "a", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "开放停机坪",
            "notes": "纤挺陶瓷立柱配下沿嵌青光线的薄横梁、低矮台阶护栏与悬臂衣架式开放挂架，整体通透轻快。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# VARIANT B: Service Alcoves (整备舱位 — 厚重室内机甲整备库)
# =============================================================================
def build_variant_b():
    atlases = {
        "pad": Atlas("pad", 64),
        "deck": Atlas("deck", 64),
        "main": Atlas("main", 64),
        "trim": Atlas("trim", 64),
        "light": Atlas("light", 16, bg=PAL["lt2"]),
    }
    builders = []

    # 1 & 2: pad & deck
    pb = PartBuilder("b", "pad", atlases, "pad")
    build_pad_block(pb, "b")
    builders.append(pb)

    pb = PartBuilder("b", "deck", atlases, "deck")
    build_deck_block(pb, "b", heavy=True)
    builders.append(pb)

    cer = ("main", "b_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
    cer_gr = ("main", "b_cer_gr", lambda w, h: paint_ceramic(w, h, rivets=True, groove_y=2))
    gm = ("main", "b_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    gm_dp = ("main", "b_gm_dp", lambda w, h: paint_gunmetal(w, h, tone="deep", louvers=True))
    cy_gl = ("trim", "b_cy_gl", lambda w, h: paint_cyan_glow(w, h))
    lt_sp = ("light", "b_lt", lambda w, h: paint_tinted_grey(w, h))

    # 3 & 4: post & post_top — heavy stepped plinth base + recessed gunmetal waist + flared capital cap!
    pb = PartBuilder("b", "post", atlases, "main")
    pb.add_box("bpost_plinth", [5.5, 0, 5.5], [10.5, 4, 10.5], {"default": cer, "down": gm})
    pb.add_box("bpost_waist", [6.2, 4, 6.2], [9.8, 7, 9.8], {"default": gm_dp}, skip_faces=("down", "up"))
    pb.add_box("bpost_body", [5.8, 7, 5.8], [10.2, 14, 10.2], {"default": cer})
    pb.add_box("bpost_joint", [5.5, 14, 5.5], [10.5, 16, 10.5], {"default": gm})
    builders.append(pb)

    pb = PartBuilder("b", "post_top", atlases, "main")
    pb.add_box("bptop_joint", [5.5, 0, 5.5], [10.5, 2, 10.5], {"default": gm})
    pb.add_box("bptop_body", [5.8, 2, 5.8], [10.2, 9, 10.2], {"default": cer})
    pb.add_box("bptop_neck", [6.2, 9, 6.2], [9.8, 11.5, 9.8], {"default": gm_dp}, skip_faces=("down", "up"))
    pb.add_box("bptop_capital", [5.5, 11.5, 5.5], [10.5, 16, 10.5], {"default": cer, "up": gm})
    builders.append(pb)

    # 5: beam
    pb = PartBuilder("b", "beam", atlases, "trim")
    t_cer = ("trim", "b_bm_cer", lambda w, h: paint_ceramic(w, h, rivets=True, groove_y=2))
    t_gm = ("trim", "b_bm_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    t_dp = ("trim", "b_bm_dp", lambda w, h: paint_gunmetal(w, h, tone="deep", louvers=True))

    pb.add_box("girder_core", [2.5, 12, 5.5], [29.5, 16, 10.5], {"default": t_dp, "up": t_cer, "down": t_gm}, skip_faces=("west", "east"))
    pb.add_box("girder_flange_out", [5, 13, 4.5], [27, 16, 5.5], {"default": t_cer}, skip_faces=("south",))
    pb.add_box("girder_flange_in", [5, 13, 10.5], [27, 16, 11.5], {"default": t_cer}, skip_faces=("north",))
    pb.add_box("girder_node_l_glow", [6, 12, 4.5], [9, 13, 5.5], {"default": cy_gl},
               glow_faces=("north", "down", "west", "east"), skip_faces=("up", "south"))
    pb.add_box("girder_node_r_glow", [23, 12, 4.5], [26, 13, 5.5], {"default": cy_gl},
               glow_faces=("north", "down", "west", "east"), skip_faces=("up", "south"))
    builders.append(pb)

    # 6: skirt
    pb = PartBuilder("b", "skirt", atlases, "trim")
    for idx, x0 in enumerate((-16, 0, 16)):
        pb.add_box(f"apron_upper_{idx}", [x0, 11, -1], [x0 + 16, 16, 0], {"default": t_cer}, skip_faces=("south",))
        pb.add_box(f"apron_waist_{idx}", [x0, 4, -1], [x0 + 16, 11, 0], {"default": t_dp}, skip_faces=("south", "up", "down"))
        pb.add_box(f"apron_foot_{idx}", [x0, 0, -1], [x0 + 16, 4, 0], {"default": t_cer}, skip_faces=("south",))
    pb.add_box("parapet_out_w", [-16, 16, -1], [4, 18, 0], {"default": t_cer}, skip_faces=("south", "down"))
    pb.add_box("parapet_out_e", [12, 16, -1], [32, 18, 0], {"default": t_cer}, skip_faces=("south", "down"))
    pb.add_box("parapet_in_w", [-16, 16, 0], [4, 18, 1], {"default": t_cer, "south": t_gm}, skip_faces=("north",))
    pb.add_box("parapet_in_e", [12, 16, 0], [31, 18, 1], {"default": t_cer, "south": t_gm}, skip_faces=("north",))
    pb.add_box("parapet_threshold", [4, 16, -1], [12, 17, 0.5], {"default": t_gm}, skip_faces=("down",))
    pb.add_box("threshold_led_glow", [6, 17, -1], [10, 18, 0], {"default": cy_gl},
               glow_faces=("north", "up", "west", "east"), skip_faces=("south", "down"))
    builders.append(pb)

    # 7: rack
    pb = PartBuilder("b", "rack", atlases, "main")
    pb.add_box("alcove_floor", [3.5, 0, 4], [12.5, 1, 12], {"default": gm, "up": cer})
    pb.add_box("alcove_backwall", [4, 1, 10.1], [12, 25, 12], {"default": cer_gr, "north": gm_dp}, skip_faces=("down",))
    pb.add_box("alcove_wing_w", [3, 1, 10.1], [4, 25, 11.6], {"default": cer}, skip_faces=("east", "down"))
    pb.add_box("alcove_wing_e", [12, 1, 10.1], [13, 25, 11.6], {"default": cer}, skip_faces=("west", "down"))
    pb.add_box("shoulder_cowl_w", [3.5, 20.4, 6], [5, 25, 10.1], {"default": cer, "east": gm}, skip_faces=("south",))
    pb.add_box("shoulder_cowl_e", [11, 20.4, 6], [12.5, 25, 10.1], {"default": cer, "west": gm}, skip_faces=("south",))
    pb.add_box("boot_guard_w", [3.5, 1, 3.5], [5, 5, 4.7], {"default": gm, "north": cer}, skip_faces=("down",))
    pb.add_box("boot_guard_e", [11, 1, 3.5], [12.5, 5, 4.7], {"default": gm, "north": cer}, skip_faces=("down",))
    pb.add_box("alcove_canopy", [3.5, 25, 4.8], [12.5, 27.5, 12], {"default": cer, "down": gm})
    builders.append(pb)

    # 8: rack_light
    pb = PartBuilder("b", "rack_light", atlases, "light")
    pb.add_box("canopy_flood_glow", [6, 23.8, 5.2], [10, 24.9, 8.2], {"default": lt_sp}, glow_faces=ALL_FACES)
    pb.add_box("canopy_brow_glow", [5.5, 25.5, 3.7], [10.5, 26.8, 4.7], {"default": lt_sp}, glow_faces=ALL_FACES)
    builders.append(pb)

    tdir = os.path.join(AR2_DIR, "b", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    for pb_item in builders:
        pb_item.write()
    with open(os.path.join(AR2_DIR, "b", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "整备舱位",
            "notes": "加厚阶梯柱础柱帽配凹槽厚横梁、全包斜面围裙及带侧护翼与顶置照灯的半封闭机甲整备舱位。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# Coplanar Overlap Verification & Stats Summary
# =============================================================================
def verify_and_stats():
    eps = 1e-4
    parts = ("pad", "deck", "post", "post_top", "beam", "skirt", "rack", "rack_light")
    overlaps = []
    for v in ("a", "b"):
        print(f"=== Variant {v} ===")
        for p in parts:
            d = json.load(open(os.path.join(AR2_DIR, v, "models", f"{p}.json"), encoding="utf-8"))
            els = d["elements"]
            faces = sum(len(e["faces"]) for e in els)
            glow = [e["name"] for e in els if any("neoforge_data" in fd for fd in e["faces"].values())]
            print(f"  {p:12s}: {len(els):2d} elements, {faces:3d} faces" + (f"  glow={glow}" if glow else ""))
            planes = {}
            for e in els:
                if (e.get("rotation") or {}).get("angle"):
                    continue
                fr, to = e["from"], e["to"]
                for f in e["faces"]:
                    if f == "north":
                        k, r = (f, round(fr[2], 4)), (fr[0], fr[1], to[0], to[1])
                    elif f == "south":
                        k, r = (f, round(to[2], 4)), (fr[0], fr[1], to[0], to[1])
                    elif f == "west":
                        k, r = (f, round(fr[0], 4)), (fr[2], fr[1], to[2], to[1])
                    elif f == "east":
                        k, r = (f, round(to[0], 4)), (fr[2], fr[1], to[2], to[1])
                    elif f == "down":
                        k, r = (f, round(fr[1], 4)), (fr[0], fr[2], to[0], to[2])
                    else:
                        k, r = (f, round(to[1], 4)), (fr[0], fr[2], to[0], to[2])
                    planes.setdefault(k, []).append((e["name"], r))
            for (f, coord), items in planes.items():
                for i in range(len(items)):
                    n1, (a0, b0, a1, b1) = items[i]
                    for j in range(i + 1, len(items)):
                        n2, (c0, d0, c1, d1) = items[j]
                        if min(a1, c1) - max(a0, c0) > eps and min(b1, d1) - max(b0, d0) > eps:
                            overlaps.append(f"{v}/{p}: {n1} & {n2} on {f}={coord}")
    print(f"Coplanar overlaps within parts: {len(overlaps)}")
    for o in overlaps:
        print("  OVERLAP:", o)
    return overlaps


def main():
    build_variant_a()
    build_variant_b()
    print("Generated AR2 Stage-1 variants: a, b")
    ov = verify_and_stats()
    if ov:
        sys.exit(1)


if __name__ == "__main__":
    main()
