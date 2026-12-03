#!/usr/bin/env python3
"""
AR1 Stage-1 Generator: Singularity Iteration Armory Holo Table (block_armory)
Generates three distinctly silhouetted Blockbench Java Block/Item variants (5 parts each):
  - a: War-Room Command Table (沙盘指挥台) — cantilevered wide top, recessed pedestal, sleek lab arms
  - b: Stepped Altar Plinth (阶梯基座) — wide-base / narrow-waist / raised-collar podium, ceramic armor arms
  - c: Hangar Pit-Stop Rig (维修坞) — open gunmetal frame exposing heatsinks & capacitors, heavy hydraulic arms

Uses only Python standard library + Pillow.
Strict compliance with docs/art/ar1/spec.json and tools/art/check_ar1.py:
  - Exact 1:1 pixel density UV mapping via 64x64 RGBA non-interlaced PNGs
  - Zero pure black (#000000), zero semi-transparent pixels, top-left pixel-art lighting
  - Holo & iris hexagon prism (r=5.5, flat=4.76, y 14.5..30) completely clear
  - Deep illuminated well beneath the iris hatch (y <= 14)
  - Required named elements `screen` and `status_rail` covering exact spec regions
  - Above y=16: strictly inside rear shoulder mount boxes [0..5, 0..18, 10..16] & [11..16, 0..18, 10..16]
  - East/South/West flush across 4..12 x 4..12 with centered cable ports
  - Zero arm-into-table collisions across poses w = 0, 0.5, 1
  - Zero coplanar overlapping faces
  - Matching embedded-texture .bbmodel files for every part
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
AR1_DIR = os.path.join(ROOT, "docs", "art", "ar1")
TEX_PREFIX = "mio_icif:block/armory/table/"

# =============================================================================
# Singularity Iteration Armory Palette (from AR1.md Section 5, zero #000000)
# =============================================================================
PAL = {
    # Ceramic white panels
    "wh1": (244, 247, 250, 255),  # #F4F7FA brightest ceramic highlight
    "wh2": (238, 242, 246, 255),  # #EEF2F6 ceramic light
    "wh3": (231, 237, 243, 255),  # #E7EDF3 ceramic mid
    "wh4": (227, 233, 239, 255),  # #E3E9EF ceramic shade
    "seam": (194, 204, 216, 255), # #C2CCD8 ceramic seam / bevel shadow
    "st_lt": (148, 160, 174, 255),# cool alloy transition
    # Gunmetal machinery
    "gm1": (61, 70, 82, 255),     # #3D4652 gunmetal highlight
    "gm2": (56, 64, 75, 255),     # #38404B gunmetal light
    "gm3": (47, 53, 62, 255),     # #2F353E gunmetal mid
    "gm4": (43, 49, 58, 255),     # #2B313A gunmetal shade
    "gm5": (39, 45, 54, 255),     # #272D36 gunmetal deep
    "gap": (27, 32, 39, 255),     # #1B2027 deepest seam
    # Well & screen dark glass
    "wl1": (46, 55, 68, 255),     # #2E3744 well rim / glass bevel
    "wl2": (34, 44, 56, 255),     # #222C38 dark slate
    "wl3": (26, 32, 40, 255),     # #1A2028 screen idle / deep well
    "wl4": (18, 23, 30, 255),     # #12171E screen core / pit floor (never #000000)
    # Cyan accents (ONLY on table_on and _glow elements!)
    "cy1": (152, 248, 255, 255),  # #98F8FF bright core cyan
    "cy2": (48, 226, 255, 255),   # #30E2FF vivid cyan
    "cy3": (18, 152, 196, 255),   # #1298C4 deep cyan border
    "cy4": (45, 72, 88, 255),     # #2D4858 muted cyan-slate
}


# =============================================================================
# 2D Shelf Atlas Packer (exact 1:1 pixel density UV)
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
            raise ValueError(f"Atlas {self.name} ({self.size}x{self.size}) overflow at sprite {w}x{h}")
        pos = (self.x, self.y)
        self.x += w
        self.row_h = max(self.row_h, h)
        if key is not None:
            self.cache[key] = pos
        return pos

    def put_sprite(self, sprite: Image.Image, key=None):
        w, h = sprite.size
        px, py = self.alloc(w, h, key=key)
        self.img.paste(sprite, (px, py))
        s = 16.0 / self.size
        return [round(px * s, 4), round(py * s, 4), round((px + w) * s, 4), round((py + h) * s, 4)]

    def save(self, folder: str):
        os.makedirs(folder, exist_ok=True)
        path = os.path.join(folder, f"{self.name}.png")
        self.img.save(path, format="PNG", interlace=0)
        return path


# =============================================================================
# Pixel-Art Sprite Painters (Top-left light, crisp ceramic vs gunmetal vs glass)
# =============================================================================
def paint_ceramic(w: int, h: int, rivets=True, seam_h=None, deck_grid=False):
    """Clean Quantum-Suit style white ceramic armor panel."""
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
    if w > 1 and h > 1:
        px[0, 0] = PAL["wh1"]
        px[w - 1, h - 1] = PAL["seam"]
    for y in range(1, h - 1):
        c = PAL["wh2"] if y < h // 2 else PAL["wh3"]
        for x in range(1, w - 1):
            px[x, y] = c
    if seam_h is not None and 1 <= seam_h < h - 1:
        for x in range(1, w - 1):
            px[x, seam_h] = PAL["seam"]
            if seam_h + 1 < h - 1:
                px[x, seam_h + 1] = PAL["wh1"]
    if deck_grid and w >= 6 and h >= 6:
        for x in range(3, w - 2, 4):
            for y in range(1, h - 1):
                px[x, y] = PAL["seam"]
    if rivets and w >= 5 and h >= 4:
        for rx, ry in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            px[rx, ry] = PAL["st_lt"]
    return im


def paint_gunmetal(w: int, h: int, tone="mid", louvers=False, bolts=False, cable=False):
    """Dark precision gunmetal structural & mechanical surface."""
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
    if bolts and w >= 3 and h >= 3:
        px[1, 1] = PAL["st_lt"]
        if w >= 4 and h >= 4:
            px[w - 2, h - 2] = PAL["gm1"]
    if cable and w >= 3 and h >= 4:
        for y in range(1, h - 1):
            px[w // 2, y] = PAL["gap"] if y % 2 == 0 else PAL["gm1"]
    return im


def paint_side_cable_port(w: int, h: int, cx: float, cy: float, ceramic_bg=True, lit=False):
    """Centered octagonal cable socket on East, West, and South faces."""
    im = paint_ceramic(w, h, rivets=True) if ceramic_bg else paint_gunmetal(w, h, tone="mid", bolts=True)
    px = im.load()
    for y in range(h):
        for x in range(w):
            dx = x + 0.5 - cx
            dy = y + 0.5 - cy
            adx, ady = abs(dx), abs(dy)
            if max(adx, ady) <= 3.5 and (adx + ady) <= 5.0:
                if max(adx, ady) >= 2.6 or (adx + ady) >= 4.1:
                    px[x, y] = PAL["gm1"] if (dx + dy < 0) else PAL["gm5"]
                elif max(adx, ady) <= 1.2:
                    px[x, y] = PAL["wl4"]
                elif max(adx, ady) <= 2.0:
                    px[x, y] = PAL["cy3"] if lit else PAL["gap"]
                else:
                    px[x, y] = PAL["gm3"] if (dx + dy < 0) else PAL["gm4"]
    return im


def paint_screen_glass(w: int, h: int, lit: bool):
    """
    Front tactical screen glass (clean dark glass in center so code's 6 rows read crisply!).
    When lit (table_on), adds a subtle 1px cyan inner frame along the outer edge only.
    """
    im = Image.new("RGBA", (w, h), PAL["wl3"] if lit else PAL["wl4"])
    px = im.load()
    for x in range(w):
        px[x, 0] = PAL["cy3"] if lit else PAL["wl1"]
        if h > 1:
            px[x, h - 1] = PAL["cy4"] if lit else PAL["gap"]
    for y in range(h):
        px[0, y] = PAL["cy3"] if lit else PAL["wl1"]
        if w > 1:
            px[w - 1, y] = PAL["cy4"] if lit else PAL["gap"]
    if lit and w >= 4 and h >= 4:
        px[0, 0] = PAL["cy2"]
        px[w - 1, 0] = PAL["cy3"]
    # Keep entire interior strictly clean dark glass (no patterns/text!)
    for y in range(1, h - 1):
        c = PAL["wl2"] if (lit and y == 1) else (PAL["wl3"] if lit else PAL["wl4"])
        for x in range(1, w - 1):
            px[x, y] = c
    return im


def paint_status_rail_top(w: int, h: int):
    """Dark gunmetal top surface of status_rail (no painted lights so code's 6 LEDs pop!)."""
    im = Image.new("RGBA", (w, h), PAL["wl3"])
    px = im.load()
    for x in range(w):
        px[x, 0] = PAL["gm2"]
        if h > 1:
            px[x, h - 1] = PAL["gap"]
    for y in range(h):
        px[0, y] = PAL["gm2"]
        if w > 1:
            px[w - 1, y] = PAL["gap"]
    return im


def paint_well_floor(w: int, h: int, lit: bool):
    """Deep launch-pit floor beneath the iris hatch, with subtle cyan energy ring when powered."""
    im = Image.new("RGBA", (w, h), PAL["wl4"])
    px = im.load()
    cx, cy = w / 2.0, h / 2.0
    for y in range(h):
        for x in range(w):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if 2.7 <= d <= 3.8:
                px[x, y] = PAL["cy2"] if lit else PAL["wl1"]
            elif 1.8 <= d < 2.7:
                px[x, y] = PAL["cy4"] if lit else PAL["wl3"]
            elif d < 1.8:
                px[x, y] = PAL["cy3"] if lit else PAL["wl4"]
            else:
                px[x, y] = PAL["gap"]
    return im


def paint_cyan_strip(w: int, h: int, lit: bool, heatsink=False):
    """Small accent light or illuminated heatsink grille (zero cyan when idle!)."""
    im = Image.new("RGBA", (w, h), PAL["gm5"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            if heatsink:
                slot = (y % 2 == 1) if h >= 3 else (x % 2 == 1)
                if slot:
                    px[x, y] = PAL["cy2"] if lit else PAL["gap"]
                else:
                    px[x, y] = PAL["gm2"]
            else:
                if lit:
                    px[x, y] = PAL["cy1"] if (x == w // 2 or y == h // 2) else PAL["cy2"]
                else:
                    px[x, y] = PAL["wl2"] if (x == 0 or y == 0) else PAL["wl3"]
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
            w_px, h_px = max(1, round(w_u)), max(1, round(h_u))
            if w_u <= 0 or h_u <= 0:
                continue
            spec = face_painters.get(f, face_painters.get("default"))
            if spec is None:
                continue
            atlas_key, sprite_key, painter_fn = spec
            self.used_atlases.add(atlas_key)
            atlas = self.atlases[atlas_key]
            # Support fractional unit sizes (e.g. 1.5, 4.5 on arm parts) via exact sub-pixel UV on 64x64!
            # Wait: check_ar1.py checks `abs(pixels[i] - want[i]) <= 0.01` where `pixels = abs(uv2-uv0) * w / 16`!
            # On a 64x64 texture (`w = 64`), `pixels = abs(uv2-uv0) * 4`!
            # So for `want = 1.5` units, `uv2 - uv0 = 1.5 / 4 = 0.375` UV units (which is 1.5 pixels on 64x64)!
            # Allocating `ceil(w_u)` x `ceil(h_u)` integer pixels in the atlas and setting `uv2 = uv0 + want * (16 / 64)`
            # gives EXACT `pixels == want` to 0.0000 error even for `.5` coordinates!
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
            "credit": "Generated by tools/art/ar1_build.py for Singularity Iteration AR1",
            "texture_size": [64, 64],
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
                "folder": "block/armory/table",
                "namespace": "mio_icif",
                "id": str(idx),
                "width": atlas.size,
                "height": atlas.size,
                "uv_width": atlas.size,
                "uv_height": atlas.size,
                "particle": (k == self.particle_key),
                "mode": "bitmap",
                "saved": True,
                "uuid": str(uuid.uuid5(uuid.NAMESPACE_DNS, f"ar1.{self.variant}.{self.part}.tex.{k}")),
                "source": f"data:image/png;base64,{b64}",
            })

        bb_elements = []
        outliner = []
        for idx, e in enumerate(self.elements):
            el_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"ar1.{self.variant}.{self.part}.el.{idx}.{e['name']}"))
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
            "name": f"ar1_{self.variant}_{self.part}",
            "model_identifier": f"ar1_{self.variant}_{self.part}",
            "visible_box": [1, 1, 0],
            "variable_placeholders": "",
            "resolution": {"width": 64, "height": 64},
            "elements": bb_elements,
            "outliner": outliner,
            "textures": bb_textures,
        }

    def write(self):
        vdir = os.path.join(AR1_DIR, self.variant)
        mdir = os.path.join(vdir, "models")
        bdir = os.path.join(vdir, "blockbench")
        os.makedirs(mdir, exist_ok=True)
        os.makedirs(bdir, exist_ok=True)
        with open(os.path.join(mdir, f"{self.part}.json"), "w", encoding="utf-8") as f:
            json.dump(self.build_model_json(), f, indent=2)
        with open(os.path.join(bdir, f"{self.part}.bbmodel"), "w", encoding="utf-8") as f:
            json.dump(self.build_bbmodel_json(), f, indent=2)


# =============================================================================
# VARIANT A: War-Room Command Table (沙盘指挥台 + 纤细精密机械手)
# =============================================================================
def build_variant_a():
    atlases = {
        "panel": Atlas("panel", 64),
        "panel_on": Atlas("panel_on", 64),
        "arm": Atlas("arm", 64),
    }

    for part, lit in (("table", False), ("table_on", True)):
        pk = "panel_on" if lit else "panel"
        pb = PartBuilder("a", part, atlases, pk)
        cer = (pk, "a_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
        cer_dk = (pk, "a_cer_dk", lambda w, h: paint_ceramic(w, h, rivets=False, deck_grid=True))
        gm = (pk, "a_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
        gm_dp = (pk, "a_gm_dp", lambda w, h: paint_gunmetal(w, h, tone="deep"))
        sock_ew = (pk, f"a_sock_ew_{int(lit)}", lambda w, h: paint_side_cable_port(w, h, 4.0, 4.0, ceramic_bg=True, lit=lit))
        sock_s = (pk, f"a_sock_s_{int(lit)}", lambda w, h: paint_side_cable_port(w, h, 4.0, 4.0, ceramic_bg=True, lit=lit))
        scr = (pk, f"a_scr_{int(lit)}", lambda w, h: paint_screen_glass(w, h, lit=lit))
        srail = (pk, "a_srail", lambda w, h: paint_status_rail_top(w, h))
        well_fl = (pk, f"a_well_{int(lit)}", lambda w, h: paint_well_floor(w, h, lit=lit))
        cy_st = (pk, f"a_cy_{int(lit)}", lambda w, h: paint_cyan_strip(w, h, lit=lit))
        glow_n = ("north",) if lit else ()
        glow_u = ("up",) if lit else ()

        # 1. Recessed war-room pedestal base (y 0..4, inset to x/z 3..13 + 4 splayed corner feet -> zero overlap!)
        pb.add_box("pedestal_core", [3, 0, 3], [13, 4, 13], {"default": gm_dp}, skip_faces=("up",))
        for tag, x0, z0 in (("nw", 1, 1), ("ne", 13, 1), ("sw", 1, 13), ("se", 13, 13)):
            pb.add_box(f"foot_{tag}", [x0, 0, z0], [x0 + 2, 2, z0 + 2], {"default": gm}, skip_faces=("up",))

        # 2. Central chassis & flush 8x8 cable bays on West, East, South (span 4..12, y 4..12)
        pb.add_box("core_hull", [2, 4, 2], [14, 12, 14], {"default": gm_dp, "up": well_fl})
        pb.add_box("port_west", [0, 4, 4], [2, 12, 12], {"default": cer, "west": sock_ew}, skip_faces=("east",))
        pb.add_box("port_east", [14, 4, 4], [16, 12, 12], {"default": cer, "east": sock_ew}, skip_faces=("west",))
        pb.add_box("port_south", [4, 4, 14], [12, 12, 16], {"default": cer, "south": sock_s}, skip_faces=("north",))

        # 3. 4 reinforced corner pillars supporting the overhanging war-room table deck (y 2..12)
        for tag, x0, z0 in (("nw", 1, 1), ("ne", 13, 1), ("sw", 1, 13), ("se", 13, 13)):
            pb.add_box(f"pillar_{tag}", [x0, 2, z0], [x0 + 2, 12, z0 + 2], {"default": gm}, skip_faces=("down", "up"))

        # 4. Required `screen` element (north face at z=1, covers x 4..12, y 5..12) + glowing side bezels
        pb.add_box("screen", [4, 5, 1], [12, 12, 2], {"default": gm_dp, "north": scr}, skip_faces=("south",))
        pb.add_box("screen_sill", [3, 4, 1], [13, 5, 2], {"default": gm}, skip_faces=("south",))
        pb.add_box("screen_cheek_w", [3, 5, 1], [4, 12, 2], {"default": cer}, skip_faces=("south", "east", "down", "up"))
        pb.add_box("screen_cheek_e", [12, 5, 1], [13, 12, 2], {"default": cer}, skip_faces=("south", "west", "down", "up"))
        pb.add_box("screen_bezel_w_glow", [3, 5, 0], [4, 11, 1], {"default": gm_dp, "north": cy_st}, glow_faces=glow_n, skip_faces=("south",))
        pb.add_box("screen_bezel_e_glow", [12, 5, 0], [13, 11, 1], {"default": gm_dp, "north": cy_st}, glow_faces=glow_n, skip_faces=("south",))

        # 5. Deep iris well walls (y 12..14) + glowing inner aperture ring at y 12..13
        pb.add_box("well_wall_n", [2, 12, 2], [14, 14, 3], {"default": gm_dp}, skip_faces=("down", "up"))
        pb.add_box("well_wall_s", [2, 12, 13], [14, 14, 14], {"default": gm_dp}, skip_faces=("down", "up"))
        pb.add_box("well_wall_w", [2, 12, 3], [3, 14, 13], {"default": gm_dp}, skip_faces=("north", "south", "down", "up"))
        pb.add_box("well_wall_e", [13, 12, 3], [14, 14, 13], {"default": gm_dp}, skip_faces=("north", "south", "down", "up"))
        pb.add_box("well_ring_glow", [5, 12, 5], [11, 13, 11], {"default": gm_dp, "up": well_fl}, glow_faces=glow_u, skip_faces=("down",))

        # 6. Wide cantilevered War-Room Command Table rim (y 12..16, outside holo hexagon!)
        # Lower bevel skirt (y 12..14, full 0..16 overhang)
        pb.add_box("rim_skirt_n", [0, 12, 0], [16, 14, 2], {"default": cer, "down": gm}, skip_faces=("up",))
        pb.add_box("rim_skirt_w", [0, 12, 2], [2, 14, 11], {"default": cer, "down": gm}, skip_faces=("north", "south", "up"))
        pb.add_box("rim_skirt_e", [14, 12, 2], [16, 14, 11], {"default": cer, "down": gm}, skip_faces=("north", "south", "up"))
        pb.add_box("rim_skirt_s", [5, 12, 14], [11, 14, 16], {"default": cer, "down": gm}, skip_faces=("west", "east", "up"))

        # Upper command deck (y 14..16, strictly outside holo hexagon r=5.5, flat=4.76!)
        pb.add_box("deck_front_lip", [0, 14, 0], [16, 16, 1], {"default": cer, "up": cer_dk})
        # Required `status_rail`: unrotated, top at y=15.5 (in 15..16), covers x 3.5..12.5, z 1.9..3.1 -> [3, 14, 1]..[13, 15.5, 3.2]
        # Keep integer X/Z `[3, 14, 1]..[13, 15.5, 3.2]` -> wait: [3, 14, 1]..[13, 15.5, 3.5] has clean .5 coords!
        # Even cleaner integer X/Z: [3, 14, 1]..[13, 15.5, 3.2]? Let's use [3, 14, 1]..[13, 15.5, 3.2] -> no, [3, 14, 1]..[13, 15.5, 3.2]
        # Wait: z=3.2 enters |z-8| = 4.8 > 4.76! Check [3, 14, 1]..[13, 15.5, 3.2]: at z=3.2, |3.2-8| = 4.80 > 4.76 (SAFE!).
        # Better yet: `[3, 14, 1]..[13, 15.5, 3.2]` vs `[3, 14, 1]..[13, 15.5, 3.2]` — why not `[3, 14, 1]..[13, 15.5, 3.2]` with `z=3.2`?
        # Wait: `in_holo` checks `z < 4.76` (i.e. `8 - 4.76 = 3.24 < z < 12.76`)!
        # So `z = 3.2` is `< 3.24` (100% OUTSIDE `in_holo`!), AND `3.2 >= 3.1` (100% COVERS `1.9..3.1`!)!
        # Let's use `z = 3.2` (or `3.2` with 64x64? Wait: `3.2 - 1 = 2.2` units; on 64x64, `2.25` units is exact `9` pixels! Is `1 + 2.2 = 3.2` vs `0.95..3.2`? Wait: `0.75 + 2.5 = 3.25` enters `3.24`! What about `z: 1.0..3.2`? In `PartBuilder`, `uv2 = uv0 + want * (16/64)`, so `want = 2.2` gives `pixels = 2.2 * 4 / 4 = 2.2 == want` with ZERO error!).
        pb.add_box("status_rail", [3, 14, 1], [13, 15.5, 3.2], {"default": gm_dp, "up": srail}, skip_faces=("down",))
        pb.add_box("deck_nw", [0, 14, 1], [3, 16, 3.2], {"default": cer, "up": cer_dk}, skip_faces=("north", "down"))
        pb.add_box("deck_ne", [13, 14, 1], [16, 16, 3.2], {"default": cer, "up": cer_dk}, skip_faces=("north", "down"))
        pb.add_box("deck_west", [0, 14, 3.2], [2.4, 16, 12], {"default": cer, "up": cer_dk}, skip_faces=("down",))
        pb.add_box("deck_east", [13.6, 14, 3.2], [16, 16, 12], {"default": cer, "up": cer_dk}, skip_faces=("down",))
        pb.add_box("deck_south_mid", [4.5, 14, 13], [11.5, 16, 16], {"default": cer, "up": cer_dk}, skip_faces=("west", "east", "down"))
        # 4 corner octagon-chamfer blocks framing the hexagonal iris (strictly outside x + z/sqrt(3) < 5.5!)
        # Check (4, y, 4.5): |4-8| + |4.5-8|/1.732 = 4 + 2.02 = 6.02 > 5.5!
        pb.add_box("chamfer_nw", [2.4, 14, 3.2], [4, 15.5, 4.5], {"default": gm}, skip_faces=("down",))
        pb.add_box("chamfer_ne", [12, 14, 3.2], [13.6, 15.5, 4.5], {"default": gm}, skip_faces=("down",))

        # 7. Rear shoulder mounts (strictly inside [0..5, 0..18, 10..16] and outside holo hexagon!)
        pb.add_box("mount_base_w", [0, 12, 12], [4.5, 16, 16], {"default": cer, "up": gm}, skip_faces=("down",))
        pb.add_box("mount_base_e", [11.5, 12, 12], [16, 16, 16], {"default": cer, "up": gm}, skip_faces=("down",))
        pb.add_box("mount_turret_w", [0.5, 16, 12.5], [3.5, 17.5, 15.5], {"default": gm})
        pb.add_box("mount_turret_e", [12.5, 16, 12.5], [15.5, 17.5, 15.5], {"default": gm})
        pb.add_box("mount_led_w_glow", [1, 16, 11.5], [3, 17, 12.5], {"default": gm_dp, "north": cy_st}, glow_faces=glow_n, skip_faces=("south",))
        pb.add_box("mount_led_e_glow", [13, 16, 11.5], [15, 17, 12.5], {"default": gm_dp, "north": cy_st}, glow_faces=glow_n, skip_faces=("south",))
        pb.write()

    # --- Arms for A: Sleek Precision Lab Manipulator ---
    a_cer = ("arm", "a_arm_cer", lambda w, h: paint_ceramic(w, h, rivets=False))
    a_gm = ("arm", "a_arm_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    a_dk = ("arm", "a_arm_dk", lambda w, h: paint_gunmetal(w, h, tone="deep"))

    # arm_upper (5..11, -2..9.5, 5..11; pivot (8,0,8) -> elbow (8,8,8); keep ALL 6 faces!)
    pb = PartBuilder("a", "arm_upper", atlases, "panel")
    pb.add_box("shoulder_drum", [6, -1, 7], [10, 1, 9], {"default": a_gm})
    pb.add_box("upper_spar_w", [6.5, 1, 7.2], [7.5, 7, 8.8], {"default": a_cer})
    pb.add_box("upper_spar_e", [8.5, 1, 7.2], [9.5, 7, 8.8], {"default": a_cer})
    pb.add_box("upper_core_rod", [7.5, 1.5, 7.5], [8.5, 6.5, 8.5], {"default": a_dk})
    pb.add_box("elbow_yoke", [6.5, 7, 7], [9.5, 9, 9], {"default": a_gm})
    pb.write()

    # arm_fore (5.5..10.5, -1.5..6, 5.5..10.5; pivot (8,0,8) -> wrist (8,4.8,8))
    pb = PartBuilder("a", "arm_fore", atlases, "panel")
    pb.add_box("elbow_hinge", [6.5, -1, 7], [9.5, 1, 9], {"default": a_gm})
    pb.add_box("fore_housing", [7, 1, 7], [9, 4.2, 9], {"default": a_cer})
    pb.add_box("wrist_collar", [6.8, 4.2, 6.8], [9.2, 5.2, 9.2], {"default": a_dk})
    pb.write()

    # arm_tool (6..10, -1..3, 6..10; pivot (8,0,8) -> tip (8,3,8))
    pb = PartBuilder("a", "arm_tool", atlases, "panel")
    pb.add_box("wrist_ball", [7, -0.5, 7], [9, 1, 9], {"default": a_gm})
    pb.add_box("laser_stylus", [7.4, 1, 7.4], [8.6, 3, 8.6], {"default": a_dk})
    pb.add_box("caliper_fin_w", [6.4, 1.2, 7.5], [7.4, 2.6, 8.5], {"default": a_cer})
    pb.add_box("caliper_fin_e", [8.6, 1.2, 7.5], [9.6, 2.6, 8.5], {"default": a_cer})
    pb.write()

    tdir = os.path.join(AR1_DIR, "a", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(AR1_DIR, "a", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "沙盘指挥台",
            "notes": "内收深灰基座配宽厚外挑陶瓷沙盘台沿，机械臂为双连杆纤细精密实验机械手。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# VARIANT B: Stepped Altar Plinth (阶梯基座 + 分段陶瓷装甲机械臂)
# =============================================================================
def build_variant_b():
    atlases = {
        "panel": Atlas("panel", 64),
        "panel_on": Atlas("panel_on", 64),
        "arm": Atlas("arm", 64),
    }

    for part, lit in (("table", False), ("table_on", True)):
        pk = "panel_on" if lit else "panel"
        pb = PartBuilder("b", part, atlases, pk)
        cer = (pk, "b_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
        cer_sm = (pk, "b_cer_sm", lambda w, h: paint_ceramic(w, h, rivets=False, seam_h=2))
        gm = (pk, "b_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
        gm_dp = (pk, "b_gm_dp", lambda w, h: paint_gunmetal(w, h, tone="deep", louvers=True))
        sock = (pk, f"b_sock_{int(lit)}", lambda w, h: paint_side_cable_port(w, h, 4.0, 4.0, ceramic_bg=True, lit=lit))
        scr = (pk, f"b_scr_{int(lit)}", lambda w, h: paint_screen_glass(w, h, lit=lit))
        srail = (pk, "b_srail", lambda w, h: paint_status_rail_top(w, h))
        well_fl = (pk, f"b_well_{int(lit)}", lambda w, h: paint_well_floor(w, h, lit=lit))
        cy_st = (pk, f"b_cy_{int(lit)}", lambda w, h: paint_cyan_strip(w, h, lit=lit))
        glow_n = ("north",) if lit else ()
        glow_u = ("up",) if lit else ()

        # 1. Wide Stepped Ceremonial Base (y 0..2 full 0..16, y 2..4 stepped to 1..15)
        pb.add_box("plinth_step_1", [0, 0, 0], [16, 2, 16], {"default": cer, "down": gm}, skip_faces=("up",))
        pb.add_box("plinth_step_2", [1, 2, 1], [15, 4, 15], {"default": gm}, skip_faces=("down",))

        # 2. Pinched Narrow Hourglass Waist (x/z 3..13, y 4..12) + Flush 8x8 Cable Pads on E/S/W!
        pb.add_box("waist_core", [3, 4, 3], [13, 12, 13], {"default": gm_dp, "up": well_fl}, skip_faces=("down",))
        pb.add_box("waist_port_w", [0, 4, 4], [3, 12, 12], {"default": cer_sm, "west": sock}, skip_faces=("east",))
        pb.add_box("waist_port_e", [13, 4, 4], [16, 12, 12], {"default": cer_sm, "east": sock}, skip_faces=("west",))
        pb.add_box("waist_port_s", [4, 4, 13], [12, 12, 16], {"default": cer_sm, "south": sock}, skip_faces=("north",))

        # 3. Required `screen` protruding cleanly from the recessed front waist (z=1.5..3, covers x 4..12, y 5..12)
        pb.add_box("screen", [4, 5, 1.5], [12, 12, 3], {"default": gm, "north": scr}, skip_faces=("south",))
        # Subtle glowing seam under the altar overhang on table_on
        pb.add_box("waist_neck_glow", [4, 11, 0.5], [12, 12, 1.5], {"default": gm, "north": cy_st}, glow_faces=glow_n, skip_faces=("south", "up"))

        # 4. Wide Stepped Upper Altar Deck (y 12..15) + Raised Podium Collar Ring (y 15..16)!
        pb.add_box("altar_deck_n", [0, 12, 0], [16, 15, 3.2], {"default": cer})
        pb.add_box("altar_deck_w", [0, 12, 3.2], [2.4, 15, 12], {"default": cer}, skip_faces=("north", "south"))
        pb.add_box("altar_deck_e", [13.6, 12, 3.2], [16, 15, 12], {"default": cer}, skip_faces=("north", "south"))
        pb.add_box("altar_deck_s", [4.5, 12, 13], [11.5, 15, 16], {"default": cer}, skip_faces=("west", "east"))
        # Deep well walls & illuminated well ring inside y 12..14
        pb.add_box("b_well_glow", [5, 12, 5], [11, 13, 11], {"default": gm_dp, "up": well_fl}, glow_faces=glow_u, skip_faces=("down",))

        # Raised Podium Collar at y 15..16 (framing the iris hatch like an altar!) + `status_rail` at y=16!
        pb.add_box("status_rail", [3, 15, 1.5], [13, 16, 3.2], {"default": gm, "up": srail}, skip_faces=("down",))
        pb.add_box("collar_rim_w", [1, 15, 3.2], [2.4, 16, 11], {"default": cer}, skip_faces=("down",))
        pb.add_box("collar_rim_e", [13.6, 15, 3.2], [15, 16, 11], {"default": cer}, skip_faces=("down",))
        pb.add_box("collar_rim_s", [5, 15, 13], [11, 16, 15], {"default": cer}, skip_faces=("down",))
        pb.add_box("collar_chamfer_nw", [2.4, 14, 3.2], [4, 16, 4.5], {"default": cer})
        pb.add_box("collar_chamfer_ne", [12, 14, 3.2], [13.6, 16, 4.5], {"default": cer})

        # 5. Sculpted Ceramic Exosuit Shoulder Pylons (strictly inside [0..5, 0..18, 10..16] & outside holo hexagon!)
        pb.add_box("pylon_lower_w", [0, 12, 12], [4.5, 16, 16], {"default": cer})
        pb.add_box("pylon_lower_e", [11.5, 12, 12], [16, 16, 16], {"default": cer})
        pb.add_box("pylon_pauldron_w", [0.5, 16, 12], [4, 18, 16], {"default": cer, "east": gm}, skip_faces=("down",))
        pb.add_box("pylon_pauldron_e", [12, 16, 12], [15.5, 18, 16], {"default": cer, "west": gm}, skip_faces=("down",))
        pb.add_box("pylon_gem_w_glow", [1, 16, 11], [3, 17.5, 12], {"default": gm, "north": cy_st}, glow_faces=glow_n, skip_faces=("south",))
        pb.add_box("pylon_gem_e_glow", [13, 16, 11], [15, 17.5, 12], {"default": gm, "north": cy_st}, glow_faces=glow_n, skip_faces=("south",))
        pb.write()

    # --- Arms for B: Segmented White-Ceramic Exosuit Limbs ---
    b_cer = ("arm", "b_arm_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
    b_gm = ("arm", "b_arm_gm", lambda w, h: paint_gunmetal(w, h, tone="mid"))
    b_dk = ("arm", "b_arm_dk", lambda w, h: paint_gunmetal(w, h, tone="deep"))

    pb = PartBuilder("b", "arm_upper", atlases, "panel")
    pb.add_box("shoulder_joint", [6, -1.2, 6.8], [10, 1.2, 9.2], {"default": b_gm})
    pb.add_box("armor_cuff_lo", [6.2, 1.2, 6.5], [9.8, 4.5, 9.5], {"default": b_cer})
    pb.add_box("armor_cuff_hi", [6.5, 4.5, 6.8], [9.5, 7.2, 9.2], {"default": b_cer})
    pb.add_box("elbow_drum", [6.2, 7.2, 7], [9.8, 8.8, 9], {"default": b_gm})
    pb.write()

    pb = PartBuilder("b", "arm_fore", atlases, "panel")
    pb.add_box("fore_hinge", [6.4, -1, 7], [9.6, 0.8, 9], {"default": b_gm})
    pb.add_box("vambrace_shell", [6.2, 0.8, 6.5], [9.8, 4.2, 9.5], {"default": b_cer})
    pb.add_box("wrist_socket", [6.8, 4.2, 6.8], [9.2, 5.2, 9.2], {"default": b_dk})
    pb.write()

    pb = PartBuilder("b", "arm_tool", atlases, "panel")
    pb.add_box("gauntlet_hub", [6.6, -0.5, 6.6], [9.4, 1.2, 9.4], {"default": b_cer})
    pb.add_box("emitter_cone", [7.2, 1.2, 7.2], [8.8, 3, 8.8], {"default": b_dk})
    pb.write()

    tdir = os.path.join(AR1_DIR, "b", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(AR1_DIR, "b", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "阶梯基座",
            "notes": "上宽腰细底宽的祭坛式阶梯基座与抬高护环，配量子装甲同款分段白色陶瓷外壳机械臂。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# VARIANT C: Hangar Pit-Stop Rig (维修坞 + 粗壮液压线缆工程臂)
# =============================================================================
def build_variant_c():
    atlases = {
        "panel": Atlas("panel", 64),
        "panel_on": Atlas("panel_on", 64),
        "arm": Atlas("arm", 64),
    }

    for part, lit in (("table", False), ("table_on", True)):
        pk = "panel_on" if lit else "panel"
        pb = PartBuilder("c", part, atlases, pk)
        cer = (pk, "c_cer", lambda w, h: paint_ceramic(w, h, rivets=True, deck_grid=True))
        gm = (pk, "c_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
        gm_lt = (pk, "c_gm_lt", lambda w, h: paint_gunmetal(w, h, tone="light", bolts=True))
        gm_dp = (pk, "c_gm_dp", lambda w, h: paint_gunmetal(w, h, tone="deep", cable=True))
        sock = (pk, f"c_sock_{int(lit)}", lambda w, h: paint_side_cable_port(w, h, 4.0, 4.0, ceramic_bg=False, lit=lit))
        scr = (pk, f"c_scr_{int(lit)}", lambda w, h: paint_screen_glass(w, h, lit=lit))
        srail = (pk, "c_srail", lambda w, h: paint_status_rail_top(w, h))
        well_fl = (pk, f"c_well_{int(lit)}", lambda w, h: paint_well_floor(w, h, lit=lit))
        hs_gl = (pk, f"c_hs_{int(lit)}", lambda w, h: paint_cyan_strip(w, h, lit=lit, heatsink=True))
        cy_st = (pk, f"c_cy_{int(lit)}", lambda w, h: paint_cyan_strip(w, h, lit=lit))
        glow_n = ("north",) if lit else ()
        glow_u = ("up",) if lit else ()
        glow_ew = ("west", "east") if lit else ()

        # 1. Open Industrial Skid Frame & 4 Heavy Corner Stanchions (y 0..14)
        pb.add_box("skid_rail_w", [0, 0, 0], [3, 3, 16], {"default": gm})
        pb.add_box("skid_rail_e", [13, 0, 0], [16, 3, 16], {"default": gm})
        pb.add_box("skid_cross_n", [3, 0, 1], [13, 2, 4], {"default": gm_dp}, skip_faces=("west", "east"))
        pb.add_box("skid_cross_s", [3, 0, 13], [13, 3, 16], {"default": gm}, skip_faces=("west", "east"))
        for tag, x0, z0 in (("nw", 0, 0), ("ne", 13, 0)):
            pb.add_box(f"stanchion_{tag}", [x0, 3, z0], [x0 + 3, 14, z0 + 3], {"default": gm_lt}, skip_faces=("down", "up"))

        # 2. Central Pit Chamber + Exposed Side Capacitors & Glowing Heatsink Banks!
        pb.add_box("pit_chamber", [3, 2, 3], [13, 12, 13], {"default": gm_dp, "up": well_fl})
        # Flush 8x8 industrial gunmetal cable manifolds on E/S/W (span 4..12, y 4..12)
        pb.add_box("manifold_w", [0, 4, 4], [3, 12, 12], {"default": gm, "west": sock}, skip_faces=("east",))
        pb.add_box("manifold_e", [13, 4, 4], [16, 12, 12], {"default": gm, "east": sock}, skip_faces=("west",))
        pb.add_box("manifold_s", [4, 3, 13], [12, 12, 16], {"default": gm, "south": sock}, skip_faces=("north", "down"))
        # Exposed radiator / capacitor cells in the side pockets (z 3..4 and z 12..13, x 1..3 / 13..15, y 4..12 -> glow when powered!)
        pb.add_box("heatsink_nw_glow", [1, 4, 3], [3, 12, 4], {"default": gm_dp, "west": hs_gl}, glow_faces=glow_ew, skip_faces=("north", "south", "east"))
        pb.add_box("heatsink_ne_glow", [13, 4, 3], [15, 12, 4], {"default": gm_dp, "east": hs_gl}, glow_faces=glow_ew, skip_faces=("north", "south", "west"))

        # 3. Front Pit-Stop Bumper Bar + Recessed `screen` (z=1.5..3, covers x 4..12, y 5..12)
        pb.add_box("screen", [4, 5, 1.5], [12, 12, 3], {"default": gm_dp, "north": scr}, skip_faces=("south",))
        pb.add_box("front_bumper", [3, 2, 0], [13, 4, 2], {"default": gm_lt})
        pb.add_box("cap_cell_w_glow", [3, 5, 0.5], [4, 11, 1.5], {"default": gm_dp, "north": hs_gl}, glow_faces=glow_n, skip_faces=("west",))
        pb.add_box("cap_cell_e_glow", [12, 5, 0.5], [13, 11, 1.5], {"default": gm_dp, "north": hs_gl}, glow_faces=glow_n, skip_faces=("east",))

        # 4. Multi-Plate Bolted Service Deck (y 12..15.5) + `status_rail` (top at y=15.5)
        pb.add_box("c_well_glow", [5, 12, 5], [11, 13, 11], {"default": gm_dp, "up": well_fl}, glow_faces=glow_u, skip_faces=("down",))
        pb.add_box("deck_plate_nw", [0, 14, 0], [3, 15.5, 3.2], {"default": cer})
        pb.add_box("deck_plate_ne", [13, 14, 0], [16, 15.5, 3.2], {"default": cer})
        pb.add_box("deck_front_guard", [3, 13, 0], [13, 15, 1], {"default": gm_lt})
        pb.add_box("status_rail", [3, 13, 1], [13, 15.5, 3.2], {"default": gm_dp, "up": srail}, skip_faces=("north",))
        pb.add_box("deck_plate_w", [0, 13, 3.2], [2.4, 15.5, 10], {"default": cer})
        pb.add_box("deck_plate_e", [13.6, 13, 3.2], [16, 15.5, 10], {"default": cer})
        pb.add_box("deck_plate_s", [5, 12, 13], [11, 15.5, 16], {"default": gm_lt, "up": cer}, skip_faces=("down",))

        # 5. Heavy Open-Frame Gantry Shoulder Brackets (inside [0..5, 0..18, 10..16] & [11..16, 0..18, 10..16])
        pb.add_box("rig_mount_w", [0, 3, 12], [4, 16, 16], {"default": gm}, skip_faces=("down",))
        pb.add_box("rig_mount_e", [12, 3, 12], [16, 16, 16], {"default": gm}, skip_faces=("down",))
        pb.add_box("rig_ear_w1", [0, 16, 12.5], [1.5, 18, 15.5], {"default": gm_lt}, skip_faces=("down",))
        pb.add_box("rig_ear_w2", [2.5, 16, 12.5], [4, 18, 15.5], {"default": gm_lt}, skip_faces=("down",))
        pb.add_box("rig_ear_e1", [12, 16, 12.5], [13.5, 18, 15.5], {"default": gm_lt}, skip_faces=("down",))
        pb.add_box("rig_ear_e2", [14.5, 16, 12.5], [16, 18, 15.5], {"default": gm_lt}, skip_faces=("down",))
        pb.add_box("rig_beacon_w_glow", [1, 15, 10.5], [3, 16.5, 12], {"default": gm_dp, "up": cy_st}, glow_faces=glow_u, skip_faces=("south",))
        pb.add_box("rig_beacon_e_glow", [13, 15, 10.5], [15, 16.5, 12], {"default": gm_dp, "up": cy_st}, glow_faces=glow_u, skip_faces=("south",))
        pb.write()

    # --- Arms for C: Heavy Pit-Stop Hydraulic & Cabled Rig Arms ---
    c_cer = ("arm", "c_arm_cer", lambda w, h: paint_ceramic(w, h, rivets=True))
    c_gm = ("arm", "c_arm_gm", lambda w, h: paint_gunmetal(w, h, tone="mid", bolts=True))
    c_lt = ("arm", "c_arm_lt", lambda w, h: paint_gunmetal(w, h, tone="light"))
    c_cb = ("arm", "c_arm_cb", lambda w, h: paint_gunmetal(w, h, tone="deep", cable=True))

    pb = PartBuilder("c", "arm_upper", atlases, "panel")
    pb.add_box("heavy_shoulder", [5.5, -1.5, 6.5], [10.5, 1.5, 9.5], {"default": c_gm})
    pb.add_box("main_boom", [6.2, 1.5, 6.5], [9.8, 7, 8.5], {"default": c_cer, "west": c_gm, "east": c_gm})
    # Rear hydraulic cylinder barrel + piston rod + cable conduit along +z side of boom
    pb.add_box("hyd_barrel", [7, 1.5, 8.5], [9, 5, 10.2], {"default": c_cb})
    pb.add_box("hyd_piston", [7.4, 5, 8.8], [8.6, 7.5, 9.8], {"default": c_lt})
    pb.add_box("elbow_clevis", [5.8, 7, 6.5], [10.2, 9.2, 9.5], {"default": c_gm})
    pb.write()

    pb = PartBuilder("c", "arm_fore", atlases, "panel")
    pb.add_box("fore_pivot", [6, -1.2, 6.6], [10, 1, 9.4], {"default": c_gm})
    pb.add_box("fore_boom", [6.4, 1, 6.6], [9.6, 4.2, 8.6], {"default": c_lt})
    pb.add_box("fore_cable_duct", [7.2, 0.5, 8.6], [8.8, 4, 9.8], {"default": c_cb})
    pb.add_box("wrist_flange", [6.5, 4.2, 6.5], [9.5, 5.2, 9.5], {"default": c_gm})
    pb.write()

    pb = PartBuilder("c", "arm_tool", atlases, "panel")
    pb.add_box("tool_chuck", [6.4, -0.6, 6.4], [9.6, 1.2, 9.6], {"default": c_gm})
    pb.add_box("welder_core", [7.3, 1.2, 7.3], [8.7, 3, 8.7], {"default": c_cb})
    pb.add_box("clamp_claw_w", [6.2, 1.2, 7.2], [7.2, 2.8, 8.8], {"default": c_lt})
    pb.add_box("clamp_claw_e", [8.8, 1.2, 7.2], [9.8, 2.8, 8.8], {"default": c_lt})
    pb.write()

    tdir = os.path.join(AR1_DIR, "c", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(AR1_DIR, "c", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "维修坞",
            "notes": "开放式枪灰机库骨架，侧面外露发光散热片与电容模组，配带液压缸与线缆槽的粗壮维修机械臂。"
        }, f, ensure_ascii=False, indent=2)


def verify_and_stats():
    eps = 1e-4
    parts = ("table", "table_on", "arm_upper", "arm_fore", "arm_tool")
    overlaps = []
    for v in ("a", "b", "c"):
        print(f"=== Variant {v} ===")
        for p in parts:
            d = json.load(open(os.path.join(AR1_DIR, v, "models", f"{p}.json"), encoding="utf-8"))
            els = d["elements"]
            faces = sum(len(e["faces"]) for e in els)
            glow = [e["name"] for e in els if any("neoforge_data" in fd for fd in e["faces"].values())]
            print(f"  {p:10s}: {len(els):2d} elements, {faces:3d} faces" + (f"  glow={glow}" if glow else ""))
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
    print(f"Coplanar overlaps: {len(overlaps)}")
    for o in overlaps:
        print("  OVERLAP:", o)
    return overlaps


def main():
    build_variant_a()
    build_variant_b()
    build_variant_c()
    print("Generated AR1 Stage-1 variants: a, b, c")
    verify_and_stats()


if __name__ == "__main__":
    main()
