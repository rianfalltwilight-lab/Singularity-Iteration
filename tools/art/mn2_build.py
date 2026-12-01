#!/usr/bin/env python3
"""
MN2 Stage-1 Generator: Singularity Iteration Advanced Miner (block_advanced_miner_elc)
Generates three distinctly silhouetted Blockbench Java Block/Item variants:
  - a: Four-Prong Cradle (四爪) — tall symmetric jewel-claw cradle with cradle_upper
  - b: Twin Fork Cradle (双叉) — heavy East/West gyroscope fork arms, open front & back
  - c: Focusing Dish (聚能底座) — low wide parabolic collector petals exposing the upper core (no cradle_upper)

Uses only Python standard library + Pillow.
Strict compliance with docs/art/mn2/spec.json and tools/art/check_mn2.py:
  - Exact 1:1 pixel density UV mapping via 64x64 / 16x16 RGBA non-interlaced PNGs
  - Core clearance >= 9.8 from (8, 29.6, 8) on cradle_lower, cradle_upper, lights_raised
  - Beam shaft [6, 12, 6]..[10, 40, 10] completely clear
  - Below y=16: strictly within 0..16 (zero protrusion into neighbor blocks)
  - East/South/West cable sockets centered at (8, 7.5) & flush across 4..12 x 4..12
  - Tinted lights_raised & lights_folded use dedicated white-to-light-grey lights.png (min >= 160, spread <= 8)
  - Matching embedded-texture .bbmodel files for every part
"""

import base64
import io
import json
import math
import os
import uuid
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MN2_DIR = os.path.join(ROOT, "docs", "art", "mn2")
TEX_PREFIX = "mio_icif:block/producer/advanced_miner/"

# =============================================================================
# Singularity Iteration Advanced Miner Palette (from block_adv_miner_elc.png)
# Zero pure black (#000000); precision industrial greys + cyan accent (body_on only)
# =============================================================================
PAL = {
    "hi2": (251, 251, 251, 255),   # #FBFBFB
    "hi1": (241, 241, 241, 255),   # #F1F1F1
    "mid1": (236, 234, 235, 255),  # #ECEAEB
    "mid2": (223, 223, 223, 255),  # #DFDFDF
    "mid3": (208, 208, 208, 255),  # #D0D0D0
    "seam": (174, 174, 174, 255),  # #AEAEAE
    "stl0": (164, 164, 164, 255),  # #A4A4A4
    "stl1": (159, 158, 158, 255),  # #9F9E9E
    "stl2": (146, 146, 146, 255),  # #929292
    "stl3": (131, 131, 131, 255),  # #838383
    "dk1": (103, 103, 103, 255),   # #676767
    "dk2": (97, 100, 100, 255),    # #616464
    "dk3": (75, 77, 77, 255),      # #4B4D4D
    "dk4": (63, 65, 65, 255),      # #3F4141
    "dk5": (44, 46, 48, 255),      # #2C2E30 deep interior (never pure black)
    # Cyan working glow
    "cy1": (189, 242, 255, 255),   # #BDF2FF
    "cy2": (79, 212, 255, 255),    # #4FD4FF
    "cy3": (42, 163, 209, 255),    # #2AA3D1
    "cy4": (23, 97, 127, 255),     # #17617F
    # Dark muted idle lens / lamp (almost no cyan visible when idle)
    "off1": (58, 90, 102, 255),    # #3A5A66
    "off2": (44, 70, 80, 255),     # #2C4650
    # Tinted light neutral white-to-light-grey (min >= 160, max-min <= 8)
    "lt1": (248, 248, 250, 255),
    "lt2": (222, 224, 226, 255),
    "lt3": (186, 188, 190, 255),
}


# =============================================================================
# 2D Shelf Atlas Packer (guarantees exact 1:1 pixel density UV)
# =============================================================================
class Atlas:
    def __init__(self, name: str, size: int = 64, bg=None):
        self.name = name
        self.size = size
        self.img = Image.new("RGBA", (size, size), bg or PAL["mid2"])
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
# Pixel-Art Sprite Painters (Top-left light, precision high-tech aesthetic)
# =============================================================================
def new_sprite(w: int, h: int, color):
    return Image.new("RGBA", (w, h), color)


def paint_chassis(w: int, h: int, rivets=True, louvers=False, seam_x=None):
    """Precision light-grey advanced machine casing panel (top-left lit)."""
    im = new_sprite(w, h, PAL["mid2"])
    px = im.load()
    for x in range(w):
        px[x, 0] = PAL["hi1"]
        if h > 1:
            px[x, h - 1] = PAL["seam"]
    for y in range(h):
        px[0, y] = PAL["hi1"]
        if w > 1:
            px[w - 1, y] = PAL["mid3"]
    if w > 1 and h > 1:
        px[0, 0] = PAL["hi2"]
        px[w - 1, h - 1] = PAL["stl1"]
    for y in range(1, h - 1):
        c = PAL["mid1"] if y < h // 2 else PAL["mid2"]
        for x in range(1, w - 1):
            px[x, y] = c
    if seam_x is not None and 1 <= seam_x < w - 1:
        for y in range(1, h - 1):
            px[seam_x, y] = PAL["seam"]
            if seam_x + 1 < w - 1:
                px[seam_x + 1, y] = PAL["hi1"]
    if rivets and w >= 5 and h >= 5:
        for rx, ry in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            px[rx, ry] = PAL["stl2"]
    if louvers and w >= 6 and h >= 6:
        for y in range(2, h - 2):
            for x in range(2, w - 2):
                px[x, y] = PAL["dk4"] if y % 2 == 0 else PAL["stl3"]
    return im


def paint_chassis_socket(w: int, h: int, cx: float, cy: float):
    """Light-grey casing with precision centered dark octagonal cable socket."""
    im = paint_chassis(w, h, rivets=True)
    px = im.load()
    for y in range(h):
        for x in range(w):
            dx = x + 0.5 - cx
            dy = y + 0.5 - cy
            adx, ady = abs(dx), abs(dy)
            if max(adx, ady) <= 3.5 and (adx + ady) <= 5.0:
                if max(adx, ady) >= 2.6 or (adx + ady) >= 4.1:
                    px[x, y] = PAL["stl2"] if (dx + dy < 0) else PAL["dk3"]
                elif max(adx, ady) <= 1.2:
                    px[x, y] = PAL["dk5"]
                elif max(adx, ady) <= 2.0:
                    px[x, y] = PAL["dk4"]
                else:
                    px[x, y] = PAL["dk2"] if (dx + dy < 0) else PAL["dk3"]
    return im


def paint_steel(w: int, h: int, tone="mid", trim=False, conduit=False):
    """Machined dark/mid industrial frame steel (top-left lit)."""
    if tone == "dark":
        c_hi, c_mid, c_sh = PAL["dk1"], PAL["dk3"], PAL["dk5"]
    elif tone == "deep":
        c_hi, c_mid, c_sh = PAL["dk2"], PAL["dk4"], PAL["dk5"]
    elif tone == "light":
        c_hi, c_mid, c_sh = PAL["hi1"], PAL["mid3"], PAL["stl2"]
    else:
        c_hi, c_mid, c_sh = PAL["stl0"], PAL["stl3"], PAL["dk2"]

    im = new_sprite(w, h, c_mid)
    px = im.load()
    for x in range(w):
        px[x, 0] = c_hi
        if h > 1:
            px[x, h - 1] = c_sh
    for y in range(h):
        px[0, y] = c_hi
        if w > 1:
            px[w - 1, y] = c_sh
    if trim and w >= 3 and h >= 4:
        for y in range(1, h - 1, 3):
            px[w // 2, y] = c_hi
    if conduit and w >= 3 and h >= 3:
        for y in range(1, h - 1):
            px[w // 2, y] = PAL["dk5"]
    return im


def paint_front_console(w: int, h: int, lit: bool, style="a"):
    """Recessed precision control & optical emitter front bay (north face)."""
    im = new_sprite(w, h, PAL["dk4"])
    px = im.load()
    for x in range(w):
        px[x, 0] = PAL["dk5"]
        if h > 1:
            px[x, h - 1] = PAL["dk1"]
    for y in range(h):
        px[0, y] = PAL["dk5"]
        if w > 1:
            px[w - 1, y] = PAL["dk1"]
    # Horizontal precision emitter grille lines (inspired by block_adv_miner_elc.png)
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            if style == "a":
                # 3 horizontal optical slits
                if y in (2, 4, 6) and 1 <= x <= w - 2:
                    px[x, y] = PAL["cy2"] if lit else PAL["off2"]
                    if lit and x in (w // 2 - 1, w // 2):
                        px[x, y] = PAL["cy1"]
                else:
                    px[x, y] = PAL["dk3"] if (y % 2 == 1) else PAL["dk5"]
            elif style == "b":
                # Twin vertical sensor columns flanking central optical bus
                if x in (2, w - 3) and 1 <= y <= h - 2:
                    px[x, y] = PAL["cy2"] if lit else PAL["off2"]
                elif x in (w // 2 - 1, w // 2) and y in (2, 3, 4, 5):
                    px[x, y] = PAL["cy1"] if lit else PAL["off1"]
                else:
                    px[x, y] = PAL["dk3"]
            else:
                # Central circular/octagonal emitter gauge
                cx, cy = w / 2.0, h / 2.0
                d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
                if d < 1.6:
                    px[x, y] = PAL["cy1"] if lit else PAL["off1"]
                elif d < 2.7:
                    px[x, y] = PAL["cy3"] if lit else PAL["off2"]
                else:
                    px[x, y] = PAL["dk3"] if (y % 2 == 0) else PAL["dk4"]
    return im


def paint_cyan_lamp(w: int, h: int, lit: bool):
    """Cyan working indicator strip on body_on; dark slate-teal on body."""
    im = new_sprite(w, h, PAL["dk4"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            if lit:
                if (w >= 3 and x == w // 2) or (h >= 3 and y == h // 2):
                    px[x, y] = PAL["cy1"]
                elif x == 0 or y == 0:
                    px[x, y] = PAL["cy2"]
                else:
                    px[x, y] = PAL["cy3"]
            else:
                px[x, y] = PAL["off1"] if (x == 0 or y == 0) else PAL["off2"]
    return im


def paint_top_deck_lens(w: int, h: int, lit: bool):
    """Top deck (16x16) showing central optical focusing aperture (x/z 5..11) + concentric emitter rings."""
    im = paint_chassis(w, h, rivets=True)
    px = im.load()
    cx, cy = w / 2.0, h / 2.0
    for y in range(h):
        for x in range(w):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < 1.6:
                px[x, y] = PAL["cy1"] if lit else PAL["off1"]
            elif d < 2.6:
                px[x, y] = PAL["cy2"] if lit else PAL["off2"]
            elif d < 3.4:
                px[x, y] = PAL["dk5"]
            elif d < 4.4:
                px[x, y] = PAL["stl1"] if (x + y < cx + cy) else PAL["dk2"]
            # 4 subtle energy conduit channels feeding the central lens from corners/cardinals
            if (x in (7, 8) or y in (7, 8)) and 4.4 <= d <= 6.2:
                px[x, y] = PAL["cy3"] if lit else PAL["dk3"]
    return im


def paint_lens_core(w: int, h: int, lit: bool):
    """Dedicated focusing optic lens block surface (4x4 / 6x6)."""
    im = new_sprite(w, h, PAL["dk4"])
    px = im.load()
    cx, cy = w / 2.0, h / 2.0
    r_max = min(w, h) * 0.5
    for y in range(h):
        for x in range(w):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < r_max * 0.45:
                px[x, y] = PAL["cy1"] if lit else PAL["off1"]
            elif d < r_max * 0.78:
                px[x, y] = PAL["cy2"] if lit else PAL["off2"]
            elif d < r_max * 0.98:
                px[x, y] = PAL["cy4"] if lit else PAL["dk4"]
            else:
                px[x, y] = PAL["dk3"]
    return im


def paint_tinted_light(w: int, h: int):
    """Pure white-to-light-grey texture for lights_raised & lights_folded (min >= 160, spread <= 8)."""
    im = new_sprite(w, h, PAL["lt2"])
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
            w_px, h_px = round(w_u), round(h_u)
            if w_px <= 0 or h_px <= 0:
                continue
            spec = face_painters.get(f, face_painters.get("default"))
            if spec is None:
                continue
            atlas_key, sprite_key, painter_fn = spec
            self.used_atlases.add(atlas_key)
            atlas = self.atlases[atlas_key]
            full_key = (sprite_key, w_px, h_px) if sprite_key is not None else None
            if full_key is not None and full_key in atlas.cache:
                px, py = atlas.cache[full_key]
                s = 16.0 / atlas.size
                uv = [round(px * s, 4), round(py * s, 4), round((px + w_px) * s, 4), round((py + h_px) * s, 4)]
            else:
                sprite = painter_fn(w_px, h_px)
                uv = atlas.put_sprite(sprite, key=full_key)
            fdata = {"uv": uv, "texture": f"#{atlas_key}"}
            if f in glow:
                fdata["neoforge_data"] = {"block_light": 15, "sky_light": 15}
            faces_json[f] = fdata

        elem = {
            "name": name,
            "from": list(fr),
            "to": list(to),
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
            "credit": "Generated by tools/art/mn2_build.py for Singularity Iteration MN2",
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
                "folder": "block/producer/advanced_miner",
                "namespace": "mio_icif",
                "id": str(idx),
                "width": atlas.size,
                "height": atlas.size,
                "uv_width": atlas.size,
                "uv_height": atlas.size,
                "particle": (k == self.particle_key),
                "mode": "bitmap",
                "saved": True,
                "uuid": str(uuid.uuid5(uuid.NAMESPACE_DNS, f"mn2.{self.variant}.{self.part}.tex.{k}")),
                "source": f"data:image/png;base64,{b64}",
            })

        bb_elements = []
        outliner = []
        for idx, e in enumerate(self.elements):
            el_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"mn2.{self.variant}.{self.part}.el.{idx}.{e['name']}"))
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
            "name": f"mn2_{self.variant}_{self.part}",
            "model_identifier": f"mn2_{self.variant}_{self.part}",
            "visible_box": [1, 1, 0],
            "variable_placeholders": "",
            "resolution": {"width": 64, "height": 64},
            "elements": bb_elements,
            "outliner": outliner,
            "textures": bb_textures,
        }

    def write(self):
        vdir = os.path.join(MN2_DIR, self.variant)
        mdir = os.path.join(vdir, "models")
        bdir = os.path.join(vdir, "blockbench")
        os.makedirs(mdir, exist_ok=True)
        os.makedirs(bdir, exist_ok=True)
        with open(os.path.join(mdir, f"{self.part}.json"), "w", encoding="utf-8") as f:
            json.dump(self.build_model_json(), f, indent=2)
        with open(os.path.join(bdir, f"{self.part}.bbmodel"), "w", encoding="utf-8") as f:
            json.dump(self.build_bbmodel_json(), f, indent=2)


# =============================================================================
# Shared Advanced Miner Body Builder
#   - East/South/West flush across 4..12 x 4..12 with DEAD-CENTERED cable sockets
#   - Top central optical focusing lens aperture (x/z 5..11) that glows cyan on body_on
#   - Recessed precision front console (north face) + cyan working lamps
# =============================================================================
def build_adv_body(pb: PartBuilder, variant: str, lit: bool):
    ch_key = "chassis_on" if lit else "chassis"
    ch_std = (ch_key, f"ch_{variant}", lambda w, h: paint_chassis(w, h, rivets=True))
    # Centered sockets at x=8/z=8, y=7.5 on chassis_core [0, 2, 2]..[16, 11, 16] (z 2..16 -> w=14, y 2..11 -> h=9):
    #   south (w=16, h=9): x=8 -> cx=8.0, y=7.5 -> 11-7.5=3.5
    #   west  (w=14, h=9, u=0 is z=2): z=8 -> cx=6.0, cy=3.5
    #   east  (w=14, h=9, u=0 is z=16): z=8 -> cx=8.0, cy=3.5
    ch_south = (ch_key, f"sock_s_{variant}", lambda w, h: paint_chassis_socket(w, h, 8.0, 3.5))
    ch_west = (ch_key, f"sock_w_{variant}", lambda w, h: paint_chassis_socket(w, h, 6.0, 3.5))
    ch_east = (ch_key, f"sock_e_{variant}", lambda w, h: paint_chassis_socket(w, h, 8.0, 3.5))
    dk_base = (ch_key, f"dk_base_{variant}", lambda w, h: paint_steel(w, h, tone="dark"))
    st_ring = (ch_key, f"st_ring_{variant}", lambda w, h: paint_steel(w, h, tone="mid"))
    front_con = (ch_key, f"con_{variant}_{int(lit)}", lambda w, h: paint_front_console(w, h, lit=lit, style=variant))
    cyan_lp = (ch_key, f"cy_lp_{variant}_{int(lit)}", lambda w, h: paint_cyan_lamp(w, h, lit=lit))
    lens_top = (ch_key, f"lens_{variant}_{int(lit)}", lambda w, h: paint_lens_core(w, h, lit=lit))
    glow_n = ("north",) if lit else ()
    glow_u = ("up",) if lit else ()

    # 1. Heavy machined base plinth (y 0..2, full 0..16 x 0..16)
    pb.add_box("base_plinth", [0, 0, 0], [16, 2, 16], {"default": dk_base}, skip_faces=("up",))

    # 2. Main precision chassis core (x 0..16, y 2..11, z 2..16) -> E/S/W 4..12 x 4..11 flush on 0/16!
    pb.add_box(
        "chassis_core", [0, 2, 2], [16, 11, 16],
        {
            "north": front_con,
            "south": ch_south,
            "west": ch_west,
            "east": ch_east,
            "up": st_ring,
            "down": dk_base,
        },
        glow_faces=glow_n,
    )

    # 3. Upper chassis perimeter deck (y 11..12) framing the central focusing lens (x/z 5..11)!
    # Ensures E/S/W 4..12 x y=11..12 is ALSO flush at 0/16 while leaving a true 3D recessed lens aperture!
    pb.add_box("deck_north", [0, 11, 1], [16, 12, 5], {"default": ch_std, "south": dk_base}, skip_faces=("down",))
    pb.add_box("deck_south", [0, 11, 11], [16, 12, 16], {"default": ch_std, "north": dk_base}, skip_faces=("down",))
    pb.add_box("deck_west", [0, 11, 5], [5, 12, 11], {"default": ch_std, "east": dk_base}, skip_faces=("north", "south", "down"))
    pb.add_box("deck_east", [11, 11, 5], [16, 12, 11], {"default": ch_std, "west": dk_base}, skip_faces=("north", "south", "down"))

    # 4. Central optical focusing lens aperture (x/z 5..11, y 11..12) — unmistakably where the beam goes down!
    pb.add_box(
        "focus_lens_glow", [5, 11, 5], [11, 12, 11],
        {"default": dk_base, "up": lens_top},
        glow_faces=glow_u,
        skip_faces=("north", "south", "west", "east", "down"),
    )

    # 5. Stepped front cheek housings flanking the recessed optical console (z 1..2, x 0..4 and 12..16)
    pb.add_box("front_cheek_w", [0, 2, 1], [4, 11, 2], {"default": ch_std, "east": dk_base}, skip_faces=("south", "down", "up"))
    pb.add_box("front_cheek_e", [12, 2, 1], [16, 11, 2], {"default": ch_std, "west": dk_base}, skip_faces=("south", "down", "up"))
    pb.add_box("front_sill", [4, 2, 1], [12, 3, 2], {"default": dk_base}, skip_faces=("south", "west", "east", "down"))

    # 6. Front cyan status light strips (z 0..1, mounted cleanly on front cheeks -> zero z-fight!)
    pb.add_box("front_lamp_w_glow", [1, 4, 0], [3, 9, 1], {"default": dk_base, "north": cyan_lp}, glow_faces=glow_n, skip_faces=("south",))
    pb.add_box("front_lamp_e_glow", [13, 4, 0], [15, 9, 1], {"default": dk_base, "north": cyan_lp}, glow_faces=glow_n, skip_faces=("south",))


# =============================================================================
# VARIANT A: Four-Prong Ring-Claw Cradle (四爪)
#   - Tallest, most symmetric silhouette; uses cradle_upper!
#   - 4 corner talons rise inside 0..16 (y 12..16), flare out to -2..18 around the core (y 16..32),
#     then curve back inward above the core (y 32..39) like a jewel setting!
# =============================================================================
def build_variant_a():
    atlases = {
        "chassis": Atlas("chassis", 64),
        "chassis_on": Atlas("chassis_on", 64),
        "frame": Atlas("frame", 64),
        "lights": Atlas("lights", 16, bg=PAL["lt2"]),
    }

    for part, lit in (("body", False), ("body_on", True)):
        pb = PartBuilder("a", part, atlases, "chassis_on" if lit else "chassis")
        build_adv_body(pb, "a", lit)
        pb.write()

    st_lt = ("frame", "a_st_lt", lambda w, h: paint_steel(w, h, tone="light", trim=True))
    st_md = ("frame", "a_st_md", lambda w, h: paint_steel(w, h, tone="mid"))
    st_dk = ("frame", "a_st_dk", lambda w, h: paint_steel(w, h, tone="dark"))
    lt_sp = ("lights", "a_lt", lambda w, h: paint_tinted_light(w, h))
    all_glow = ALL_FACES

    # --- cradle_lower (-2..18, 12..32, -2..18); y<16 strictly in 0..16! ---
    pb = PartBuilder("a", "cradle_lower", atlases, "chassis")
    # 4 corner bases (y 12..16, strictly inside 0..16)
    corners_base = [("nw", 0, 0), ("ne", 13, 0), ("sw", 0, 13), ("se", 13, 13)]
    for tag, x0, z0 in corners_base:
        pb.add_box(f"claw_base_{tag}", [x0, 12, z0], [x0 + 3, 16, z0 + 3], {"default": st_dk}, skip_faces=("down",))
    # 4 outward shoulder knees (y 16..20, stepping out to -2..1 / 15..18)
    # Check dist from (8, 29.6, 8): nearest corner (2, 20, 2) -> sqrt(6^2 + 6^2 + 9.6^2) = 12.81 >= 9.8!
    corners_knee = [("nw", -1, -1), ("ne", 14, -1), ("sw", -1, 14), ("se", 14, 14)]
    for tag, x0, z0 in corners_knee:
        pb.add_box(f"claw_knee_{tag}", [x0, 16, z0], [x0 + 3, 20, z0 + 3], {"default": st_md})
    # 4 tall vertical corner talons (y 20..32, x/z in [-2..1] / [15..18])
    # Nearest point to (8, 29.6, 8) is (1, 29.6, 1) -> sqrt(7^2 + 7^2) = 9.899 >= 9.8!
    corners_arm = [("nw", -2, -2), ("ne", 15, -2), ("sw", -2, 15), ("se", 15, 15)]
    for tag, x0, z0 in corners_arm:
        pb.add_box(f"claw_arm_{tag}", [x0, 20, z0], [x0 + 3, 32, z0 + 3], {"default": st_lt, "down": st_dk}, skip_faces=("up",))
    # Low perimeter collar ring connecting the 4 bases at y 12..14 (strictly outside shaft 6..10!)
    pb.add_box("collar_n", [3, 12, 1], [13, 14, 3], {"default": st_md}, skip_faces=("west", "east", "down"))
    pb.add_box("collar_s", [3, 12, 13], [13, 14, 15], {"default": st_md}, skip_faces=("west", "east", "down"))
    pb.add_box("collar_w", [1, 12, 3], [3, 14, 13], {"default": st_md}, skip_faces=("north", "south", "down"))
    pb.add_box("collar_e", [13, 12, 3], [15, 14, 13], {"default": st_md}, skip_faces=("north", "south", "down"))
    pb.write()

    # --- cradle_upper (-2..18, 0..8, -2..18, at y+32 -> assembled 32..40) ---
    pb = PartBuilder("a", "cradle_upper", atlases, "chassis")
    # Continue talons from y=0..4 (assembled 32..36) at [-2..1] / [15..18]
    for tag, x0, z0 in corners_arm:
        pb.add_box(f"claw_upper_{tag}", [x0, 0, z0], [x0 + 3, 4, z0 + 3], {"default": st_lt}, skip_faces=("down",))
    # Upper inward-curving crown tips at y=4..7 (assembled 36..39) stepping in to [-1..2] / [14..17]
    # Nearest point (2, 36, 2) -> sqrt(6^2 + 6^2 + 6.4^2) = 10.63 >= 9.8!
    for tag, x0, z0 in corners_knee:
        pb.add_box(f"claw_tip_{tag}", [x0, 4, z0], [x0 + 3, 7, z0 + 3], {"default": st_dk})
    # Final inward jewel-prong caps at y=6..8 (assembled 38..40) stepping in to [1..3] / [13..15]
    # Nearest point (3, 38, 3) -> sqrt(5^2 + 5^2 + 8.4^2) = 10.98 >= 9.8!
    for tag, x0, z0 in [("nw", 1, 1), ("ne", 13, 1), ("sw", 1, 13), ("se", 13, 13)]:
        pb.add_box(f"claw_cap_{tag}", [x0, 6, z0], [x0 + 2, 8, z0 + 2], {"default": st_md})
    pb.write()

    # --- lights_raised (-2..18, 12..32, -2..18, tinted white-to-light-grey, >= 1 unit proud of cradle) ---
    pb = PartBuilder("a", "lights_raised", atlases, "lights")
    # 4 corner emitter beacons mounted on the outer step of each talon knee at y 20..26 (strictly >= 9.8 from core!)
    # Place on the outer face of claw_knee (at y=16..20, knee is -1..2 -> outer -2..-1 is 1 unit proud! Zero overlap!)
    for tag, x0, z0 in [("nw", -2, 0), ("ne", 17, 0), ("sw", -2, 15), ("se", 17, 15)]:
        pb.add_box(f"claw_light_{tag}_glow", [x0, 17, z0], [x0 + 1, 20, z0 + 1], {"default": lt_sp}, glow_faces=all_glow)
    # 4 inner corner emitter nodes perched on top of the base collar at y 14..15 (dist from (8,29.6,8) > 15!)
    for tag, x0, z0 in [("n", 7, 1), ("s", 7, 14), ("w", 1, 7), ("e", 14, 7)]:
        pb.add_box(f"collar_light_{tag}_glow", [x0, 14, z0], [x0 + 2, 15, z0 + 1] if tag in ("n", "s") else [x0, 14, z0],
                   {"default": lt_sp}, glow_faces=all_glow) if tag in ("n", "s") else None
    pb.add_box("collar_light_w_glow", [1, 14, 7], [2, 15, 9], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("collar_light_e_glow", [14, 14, 7], [15, 15, 9], {"default": lt_sp}, glow_faces=all_glow)
    pb.write()

    # --- cradle_folded (0..16, 12..16, 0..16; leaves central lens 5..11 open!) ---
    pb = PartBuilder("a", "cradle_folded", atlases, "chassis")
    for tag, x0, z0 in corners_base:
        pb.add_box(f"fold_base_{tag}", [x0, 12, z0], [x0 + 3, 15, z0 + 3], {"default": st_dk}, skip_faces=("down",))
    # Folded claw tips tucked inward along the 4 edges (outside 5..11!)
    pb.add_box("fold_claw_n", [3, 13, 1], [13, 15, 3], {"default": st_lt}, skip_faces=("west", "east"))
    pb.add_box("fold_claw_s", [3, 13, 13], [13, 15, 15], {"default": st_lt}, skip_faces=("west", "east"))
    pb.add_box("fold_claw_w", [1, 13, 3], [3, 15, 13], {"default": st_lt}, skip_faces=("north", "south"))
    pb.add_box("fold_claw_e", [13, 13, 3], [15, 15, 13], {"default": st_lt}, skip_faces=("north", "south"))
    pb.write()

    # --- lights_folded (0..16, 12..16, 0..16, tinted, proud at y 15..16) ---
    pb = PartBuilder("a", "lights_folded", atlases, "lights")
    for tag, x0, z0 in [("nw", 1, 1), ("ne", 14, 1), ("sw", 1, 14), ("se", 14, 14)]:
        pb.add_box(f"fold_light_{tag}_glow", [x0, 15, z0], [x0 + 1, 16, z0 + 1], {"default": lt_sp}, glow_faces=all_glow)
    pb.write()

    tdir = os.path.join(MN2_DIR, "a", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(MN2_DIR, "a", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "四爪",
            "notes": "四角对称高挑戒爪式支架，自机身四角外展绕过核心后再向内收拢托住顶部，收起时四爪沿边平折露出发光透镜。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# VARIANT B: Twin Gyroscope Fork Cradle (双叉)
#   - Heavy East & West fork arms; North & South completely wide open!
#   - Uses cradle_upper for upper twin yoke emitter tips!
#   - Geometrically verified dist >= 9.8 from (8, 29.6, 8) everywhere!
# =============================================================================
def build_variant_b():
    atlases = {
        "chassis": Atlas("chassis", 64),
        "chassis_on": Atlas("chassis_on", 64),
        "frame": Atlas("frame", 64),
        "lights": Atlas("lights", 16, bg=PAL["lt2"]),
    }

    for part, lit in (("body", False), ("body_on", True)):
        pb = PartBuilder("b", part, atlases, "chassis_on" if lit else "chassis")
        build_adv_body(pb, "b", lit)
        pb.write()

    st_lt = ("frame", "b_st_lt", lambda w, h: paint_steel(w, h, tone="light", trim=True))
    st_md = ("frame", "b_st_md", lambda w, h: paint_steel(w, h, tone="mid"))
    st_dk = ("frame", "b_st_dk", lambda w, h: paint_steel(w, h, tone="dark"))
    ch_arm = ("chassis", "b_ch_arm", lambda w, h: paint_chassis(w, h, rivets=True, louvers=True))
    lt_sp = ("lights", "b_lt", lambda w, h: paint_tinted_light(w, h))
    all_glow = ALL_FACES

    # --- cradle_lower (-2..18, 12..32, -2..18); y<16 strictly in 0..16! ---
    pb = PartBuilder("b", "cradle_lower", atlases, "chassis")
    # Heavy West & East fork pedestals (y 12..16, strictly inside 0..16, z 3..13)
    pb.add_box("fork_ped_w", [0, 12, 3], [3, 16, 13], {"default": st_dk, "west": ch_arm}, skip_faces=("down",))
    pb.add_box("fork_ped_e", [13, 12, 3], [16, 16, 13], {"default": st_dk, "east": ch_arm}, skip_faces=("down",))
    # Outward flared fork shoulders (y 16..22, x -2..1 and 15..18, z 3..13)
    # Check nearest point (1, 22, 8) -> sqrt(7^2 + 7.6^2) = 10.33 >= 9.8!
    pb.add_box("fork_shld_w", [-2, 16, 3], [1, 22, 13], {"default": st_md, "west": ch_arm})
    pb.add_box("fork_shld_e", [15, 16, 3], [18, 22, 13], {"default": st_md, "east": ch_arm})
    # Split Y-fork vertical twin tines on West (x -2..0) and East (x 16..18) at z 0..2 and z 14..16 (y 22..32)
    # Check nearest point (0, 29.6, 2) -> sqrt(8^2 + 6^2) = 10.00 >= 9.8 AT ALL HEIGHTS!
    for side, x0 in (("w", -2), ("e", 16)):
        # Bridge connecting shoulder (z 3..13) to front & rear tines at y 20..22 (dist at y=22, x=0, z=2 -> 12.5!)
        pb.add_box(f"fork_yoke_n_{side}", [x0, 20, 0], [x0 + 2, 22, 3], {"default": st_dk}, skip_faces=("south",))
        pb.add_box(f"fork_yoke_s_{side}", [x0, 20, 13], [x0 + 2, 22, 16], {"default": st_dk}, skip_faces=("north",))
        # Tall vertical fork tines (y 22..32)
        pb.add_box(f"fork_tine_n_{side}", [x0, 22, 0], [x0 + 2, 32, 2], {"default": st_lt}, skip_faces=("down", "up"))
        pb.add_box(f"fork_tine_s_{side}", [x0, 22, 14], [x0 + 2, 32, 16], {"default": st_lt}, skip_faces=("down", "up"))
    pb.write()

    # --- cradle_upper (-2..18, 0..8, -2..18, at y+32 -> assembled 32..40) ---
    pb = PartBuilder("b", "cradle_upper", atlases, "chassis")
    # Upper fork tines (y 0..4 -> assembled 32..36) joined at top (y 4..6 -> assembled 36..38) into a side yoke arch!
    # Check yoke bridge at x -2..0, y 4..6 (assembled 36..38), z 2..14:
    # Nearest point (0, 36, 8) -> sqrt(8^2 + 6.4^2) = 10.24 >= 9.8!!
    for side, x0 in (("w", -2), ("e", 16)):
        pb.add_box(f"ufork_tine_n_{side}", [x0, 0, 0], [x0 + 2, 4, 2], {"default": st_lt}, skip_faces=("down", "up"))
        pb.add_box(f"ufork_tine_s_{side}", [x0, 0, 14], [x0 + 2, 4, 16], {"default": st_lt}, skip_faces=("down", "up"))
        pb.add_box(f"ufork_arch_{side}", [x0, 4, 0], [x0 + 2, 6, 16], {"default": st_dk, "up": st_lt})
    pb.write()

    # --- lights_raised (-2..18, 12..32, -2..18, tinted, proud of fork shoulders) ---
    pb = PartBuilder("b", "lights_raised", atlases, "lights")
    # Horizontal emitter bars perched on top of the flared fork shoulders (y 22..23, x -2..0 / 16..18, z 5..11)
    # Check nearest point (0, 23, 8) -> sqrt(8^2 + 6.6^2) = 10.37 >= 9.8!
    pb.add_box("fork_light_w_glow", [-2, 22, 5], [0, 23, 11], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("fork_light_e_glow", [16, 22, 5], [18, 23, 11], {"default": lt_sp}, glow_faces=all_glow)
    # Front/rear tine accent strips at y 26..30 (x -2..0, z -1..0 & 16..17 -> 1 unit proud!)
    for side, x0 in (("w", -2), ("e", 16)):
        pb.add_box(f"tine_light_n_{side}_glow", [x0, 26, -1], [x0 + 2, 30, 0], {"default": lt_sp}, glow_faces=all_glow)
        pb.add_box(f"tine_light_s_{side}_glow", [x0, 26, 16], [x0 + 2, 30, 17], {"default": lt_sp}, glow_faces=all_glow)
    pb.write()

    # --- cradle_folded (0..16, 12..16, 0..16; Twin West & East heavy cheek arms lowered, N/S still open!) ---
    pb = PartBuilder("b", "cradle_folded", atlases, "chassis")
    pb.add_box("fold_fork_w", [0, 12, 2], [4, 15, 14], {"default": st_lt, "west": ch_arm, "east": st_dk}, skip_faces=("down",))
    pb.add_box("fold_fork_e", [12, 12, 2], [16, 15, 14], {"default": st_lt, "east": ch_arm, "west": st_dk}, skip_faces=("down",))
    pb.add_box("fold_cap_nw", [0, 15, 2], [3, 16, 5], {"default": st_dk}, skip_faces=("down",))
    pb.add_box("fold_cap_sw", [0, 15, 11], [3, 16, 14], {"default": st_dk}, skip_faces=("down",))
    pb.add_box("fold_cap_ne", [13, 15, 2], [16, 16, 5], {"default": st_dk}, skip_faces=("down",))
    pb.add_box("fold_cap_se", [13, 15, 11], [16, 16, 14], {"default": st_dk}, skip_faces=("down",))
    pb.write()

    # --- lights_folded (0..16, 12..16, 0..16, tinted, proud at y 15..16 between caps) ---
    pb = PartBuilder("b", "lights_folded", atlases, "lights")
    pb.add_box("fold_light_w_glow", [1, 15, 6], [3, 16, 10], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("fold_light_e_glow", [13, 15, 6], [15, 16, 10], {"default": lt_sp}, glow_faces=all_glow)
    pb.write()

    tdir = os.path.join(MN2_DIR, "b", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(MN2_DIR, "b", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "双叉",
            "notes": "东西两侧对称厚重陀螺仪双叉支臂，南北前后完全贯通敞开，收起时双叉下沉为左右护肩露出中央透镜。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# VARIANT C: Focusing Petal Dish (聚能底座)
#   - Low, wide, parabolic petal collector cradling the core from underneath (y 12..23)
#   - Upper 70% of core & rings completely exposed! (NO cradle_upper!)
# =============================================================================
def build_variant_c():
    atlases = {
        "chassis": Atlas("chassis", 64),
        "chassis_on": Atlas("chassis_on", 64),
        "frame": Atlas("frame", 64),
        "lights": Atlas("lights", 16, bg=PAL["lt2"]),
    }

    for part, lit in (("body", False), ("body_on", True)):
        pb = PartBuilder("c", part, atlases, "chassis_on" if lit else "chassis")
        build_adv_body(pb, "c", lit)
        pb.write()

    st_lt = ("frame", "c_st_lt", lambda w, h: paint_steel(w, h, tone="light", trim=True))
    st_md = ("frame", "c_st_md", lambda w, h: paint_steel(w, h, tone="mid"))
    st_dk = ("frame", "c_st_dk", lambda w, h: paint_steel(w, h, tone="dark"))
    ch_pt = ("chassis", "c_ch_pt", lambda w, h: paint_chassis(w, h, rivets=True))
    lt_sp = ("lights", "c_lt", lambda w, h: paint_tinted_light(w, h))
    all_glow = ALL_FACES

    # --- cradle_lower (-2..18, 12..32, -2..18); low wide parabolic dish (y 12..23), NO cradle_upper! ---
    pb = PartBuilder("c", "cradle_lower", atlases, "chassis")
    # Inner stepped collar ring (y 12..16, strictly inside 0..16, leaves central shaft 6..10 & lens 5..11 open!)
    pb.add_box("dish_ring_n", [2, 12, 1], [14, 16, 4], {"default": st_dk, "north": ch_pt}, skip_faces=("down",))
    pb.add_box("dish_ring_s", [2, 12, 12], [14, 16, 15], {"default": st_dk, "south": ch_pt}, skip_faces=("down",))
    pb.add_box("dish_ring_w", [1, 12, 4], [4, 16, 12], {"default": st_dk, "west": ch_pt}, skip_faces=("north", "south", "down"))
    pb.add_box("dish_ring_e", [12, 12, 4], [15, 16, 12], {"default": st_dk, "east": ch_pt}, skip_faces=("north", "south", "down"))

    # 4 wide flared parabolic collector petals (y 16..20, reaching out to -2..18!)
    # Check nearest point at y=20, z=1: dy = 9.6, dz = 7 -> sqrt(9.6^2 + 7^2) = 11.88 >= 9.8!
    pb.add_box("petal_mid_n", [2, 16, -1], [14, 19, 2], {"default": ch_pt, "south": st_lt})
    pb.add_box("petal_mid_s", [2, 16, 14], [14, 19, 17], {"default": ch_pt, "north": st_lt})
    pb.add_box("petal_mid_w", [-1, 16, 2], [2, 19, 14], {"default": ch_pt, "east": st_lt})
    pb.add_box("petal_mid_e", [14, 16, 2], [17, 19, 14], {"default": ch_pt, "west": st_lt})

    # 4 outer angled petal tips (y 19..23, x/z in -2..0 / 16..18)
    # Check nearest point at y=23, z=0: dy = 6.6, dz = 8 -> sqrt(6.6^2 + 8^2) = 10.37 >= 9.8!
    pb.add_box("petal_tip_n", [3, 19, -2], [13, 22, 0], {"default": st_md, "up": st_lt})
    pb.add_box("petal_tip_s", [3, 19, 16], [13, 22, 18], {"default": st_md, "up": st_lt})
    pb.add_box("petal_tip_w", [-2, 19, 3], [0, 22, 13], {"default": st_md, "up": st_lt})
    pb.add_box("petal_tip_e", [16, 19, 3], [18, 22, 13], {"default": st_md, "up": st_lt})

    # 4 corner parabolic ribs tying the dish together (y 16..21, corner [-1..2] / [14..17])
    for tag, x0, z0 in [("nw", -1, -1), ("ne", 14, -1), ("sw", -1, 14), ("se", 14, 14)]:
        pb.add_box(f"dish_rib_{tag}", [x0, 16, z0], [x0 + 3, 21, z0 + 3], {"default": st_dk})
    pb.write()

    # --- lights_raised (-2..18, 12..32, -2..18, tinted, proud on top of petal tips at y 22..23) ---
    pb = PartBuilder("c", "lights_raised", atlases, "lights")
    # Nearest point at y=23, z=0: dist = sqrt(6.6^2 + 8^2) = 10.37 >= 9.8!
    pb.add_box("petal_light_n_glow", [5, 22, -2], [11, 23, 0], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("petal_light_s_glow", [5, 22, 16], [11, 23, 18], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("petal_light_w_glow", [-2, 22, 5], [0, 23, 11], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("petal_light_e_glow", [16, 22, 5], [18, 23, 11], {"default": lt_sp}, glow_faces=all_glow)
    pb.write()

    # --- cradle_folded (0..16, 12..16, 0..16; petals retracted neatly into a low octagonal collector bezel!) ---
    pb = PartBuilder("c", "cradle_folded", atlases, "chassis")
    pb.add_box("fold_petal_n", [2, 12, 1], [14, 15, 4], {"default": ch_pt, "south": st_dk}, skip_faces=("down",))
    pb.add_box("fold_petal_s", [2, 12, 12], [14, 15, 15], {"default": ch_pt, "north": st_dk}, skip_faces=("down",))
    pb.add_box("fold_petal_w", [1, 12, 4], [4, 15, 12], {"default": ch_pt, "east": st_dk}, skip_faces=("north", "south", "down"))
    pb.add_box("fold_petal_e", [12, 12, 4], [15, 15, 12], {"default": ch_pt, "west": st_dk}, skip_faces=("north", "south", "down"))
    for tag, x0, z0 in [("nw", 1, 1), ("ne", 13, 1), ("sw", 1, 13), ("se", 13, 13)]:
        pb.add_box(f"fold_rib_{tag}", [x0, 12, z0], [x0 + 2, 16, z0 + 2], {"default": st_dk}, skip_faces=("down",))
    pb.write()

    # --- lights_folded (0..16, 12..16, 0..16, tinted, proud at y 15..16 on the 4 folded petals) ---
    pb = PartBuilder("c", "lights_folded", atlases, "lights")
    pb.add_box("fold_light_n_glow", [5, 15, 1], [11, 16, 3], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("fold_light_s_glow", [5, 15, 13], [11, 16, 15], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("fold_light_w_glow", [1, 15, 5], [3, 16, 11], {"default": lt_sp}, glow_faces=all_glow)
    pb.add_box("fold_light_e_glow", [13, 15, 5], [15, 16, 11], {"default": lt_sp}, glow_faces=all_glow)
    pb.write()

    tdir = os.path.join(MN2_DIR, "c", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(MN2_DIR, "c", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "聚能底座",
            "notes": "低矮宽展的四瓣抛物面聚能反射盘，从下方拢住核心、完整露出核心上半部与三环，不做上段支架。"
        }, f, ensure_ascii=False, indent=2)


def main():
    build_variant_a()
    build_variant_b()
    build_variant_c()
    print("Generated MN2 Stage-1 variants: a, b, c")


if __name__ == "__main__":
    main()
