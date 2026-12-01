#!/usr/bin/env python3
"""
MN1 Stage-1 Generator: Singularity Iteration Electric Miner (block_miner_elc)
Generates three distinctly silhouetted Blockbench Java Block/Item variants:
  - a: Truss Derrick (桁架钻架)
  - b: Hydraulic Mast (液压导轨)
  - c: Gantry Frame (龙门框架)

Uses only Python standard library + Pillow.
Guarantees:
  - Exact 1:1 pixel density UV mapping via 64x64 RGBA texture atlases
  - Zero pure black (#000000), zero semi-transparent pixels, zero pillow shading
  - Top-left vanilla pixel-art lighting with Singularity Iteration palette
  - Identical body/body_on geometry with neoforge_data fullbright glow on body_on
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
MN1_DIR = os.path.join(ROOT, "docs", "art", "mn1")
TEX_PREFIX = "mio_icif:block/producer/miner/"

# =============================================================================
# Singularity Iteration Miner Palette (derived from block_miner_elc.png)
# No pure black (#000000); hue-neutral industrial greys + engineering yellow/orange
# =============================================================================
PAL = {
    "hi2": (251, 251, 251, 255),   # #FBFBFB brightest bevel highlight
    "hi1": (241, 241, 241, 255),   # #F1F1F1 chassis bright face
    "mid1": (236, 234, 235, 255),  # #ECEAEB chassis main
    "mid2": (223, 223, 223, 255),  # #DFDFDF chassis mid
    "mid3": (208, 208, 208, 255),  # #D0D0D0 chassis shade
    "seam": (174, 174, 174, 255),  # #AEAEAE panel seam / trim
    "stl1": (159, 158, 158, 255),  # #9F9E9E light steel
    "stl2": (146, 146, 146, 255),  # #929292 mid steel
    "stl3": (131, 131, 131, 255),  # #838383 dark steel
    "stl4": (102, 102, 105, 255),  # #666669 heavy steel
    "dk1": (84, 83, 84, 255),      # #545354 dark mechanical
    "dk2": (70, 70, 72, 255),      # #464648 deep recess
    "dk3": (48, 48, 49, 255),      # #303031 darkest cavity (not pure black)
    "dk4": (34, 35, 38, 255),      # #222326 extra deep shadow (not pure black)
    "yel1": (255, 236, 118, 255),  # #FFEC76 bright yellow glow / highlight
    "yel2": (240, 216, 58, 255),   # #F0D83A engineering yellow bright
    "yel3": (240, 212, 30, 255),   # #F0D41E engineering yellow mid
    "yel4": (243, 180, 23, 255),   # #F3B417 engineering yellow deep
    "org1": (232, 145, 71, 255),   # #E89147 warm orange accent / glow
    "org2": (220, 186, 102, 255),  # #DCBA66 warm brass/amber
    "chr1": (224, 232, 238, 255),  # #E0E8EE chrome piston highlight (cool shift)
    "chr2": (182, 194, 204, 255),  # #B6C2CC chrome mid
    "chr3": (128, 140, 152, 255),  # #808C98 chrome shadow
}


# =============================================================================
# 2D Shelf Atlas Packer (guarantees exact 1:1 pixel density UV)
# =============================================================================
class Atlas:
    def __init__(self, name: str, size: int = 64):
        self.name = name
        self.size = size
        self.img = Image.new("RGBA", (size, size), PAL["mid2"])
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
# Pixel-Art Sprite Painters (Top-left light, 2-4 value steps, zero pillow shade)
# =============================================================================
def new_sprite(w: int, h: int, color):
    return Image.new("RGBA", (w, h), color)


def paint_chassis(w: int, h: int, rivets=True, seam_y=None, dark_bottom=False,
                  socket=False, hazard_bottom=False, vent=False):
    """Light-grey Singularity Iteration machine casing panel (top-left lit)."""
    im = new_sprite(w, h, PAL["mid2"])
    px = im.load()
    # Top and left bright bevel (top-left light source)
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
    # Subtle inner horizontal panel tone (lighter upper half, cooler lower half)
    for y in range(1, h - 1):
        c = PAL["mid1"] if y < h // 2 else PAL["mid2"]
        for x in range(1, w - 1):
            px[x, y] = c
    if seam_y is not None and 1 <= seam_y < h - 1:
        for x in range(1, w - 1):
            px[x, seam_y] = PAL["seam"]
            if seam_y + 1 < h - 1:
                px[x, seam_y + 1] = PAL["hi1"]
    if dark_bottom and h >= 3:
        for x in range(w):
            px[x, h - 1] = PAL["dk2"]
            px[x, h - 2] = PAL["stl4"]
    if hazard_bottom and h >= 3:
        for x in range(w):
            c = PAL["yel3"] if ((x // 2) % 2 == 0) else PAL["dk3"]
            px[x, h - 1] = c
            if h >= 4:
                c2 = PAL["yel2"] if (((x + 1) // 2) % 2 == 0) else PAL["dk2"]
                px[x, h - 2] = c2
    if rivets and w >= 5 and h >= 5:
        for rx, ry in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            px[rx, ry] = PAL["stl2"]
    if vent and w >= 6 and h >= 5:
        vx0, vx1 = 2, w - 2
        vy0, vy1 = 2, h - 2
        for y in range(vy0, vy1):
            for x in range(vx0, vx1):
                px[x, y] = PAL["dk3"] if (y - vy0) % 2 == 0 else PAL["stl3"]
    if socket and w >= 10 and h >= 8:
        # Classic IC2/SI dark octagonal cable interface centered horizontally
        cx = w // 2
        cy = h // 2
        for dy in range(-3, 4):
            for dx in range(-3, 4):
                x, y = cx + dx, cy + dy
                if 0 <= x < w and 0 <= y < h:
                    dist = abs(dx) + abs(dy)
                    if dist <= 4:
                        if dist == 4:
                            px[x, y] = PAL["stl3"] if (dx + dy < 0) else PAL["dk2"]
                        elif dist <= 1:
                            px[x, y] = PAL["dk4"]
                        elif abs(dx) <= 1 and abs(dy) <= 1:
                            px[x, y] = PAL["dk3"]
                        else:
                            px[x, y] = PAL["dk1"] if (dx + dy < 0) else PAL["dk2"]
    return im


def paint_steel(w: int, h: int, tone="mid", stripes=False, bolts=False, chrome=False):
    """Dark/mid structural steel, truss beams, hydraulic cylinders, or chrome rods."""
    if chrome:
        c_hi, c_mid, c_sh = PAL["chr1"], PAL["chr2"], PAL["chr3"]
    elif tone == "dark":
        c_hi, c_mid, c_sh = PAL["stl4"], PAL["dk1"], PAL["dk3"]
    elif tone == "deep":
        c_hi, c_mid, c_sh = PAL["dk1"], PAL["dk2"], PAL["dk4"]
    else:
        c_hi, c_mid, c_sh = PAL["stl1"], PAL["stl3"], PAL["dk1"]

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
    if chrome and w >= 3:
        # Vertical specular band for hydraulic piston rod
        for y in range(h):
            px[max(0, w // 3), y] = PAL["hi2"]
            if w >= 4:
                px[w - 1, y] = PAL["dk1"]
    if stripes:
        for y in range(h):
            for x in range(w):
                if ((x + y) // 2) % 2 == 0:
                    px[x, y] = PAL["yel2"] if y == 0 else PAL["yel3"]
                else:
                    px[x, y] = PAL["dk2"] if y == 0 else PAL["dk3"]
    elif bolts and w >= 3 and h >= 4:
        for y in range(2, h - 1, 4):
            px[w // 2, y] = c_hi if tone != "mid" else PAL["dk2"]
    return im


def paint_recess_back(w: int, h: int, style="a"):
    """Detailed machinery backing behind the Stage-2 flywheel recess (x 4..12, y 3..11, z=4)."""
    im = new_sprite(w, h, PAL["dk2"])
    px = im.load()
    # Recessed frame border
    for x in range(w):
        px[x, 0] = PAL["dk4"]
        if h > 1:
            px[x, h - 1] = PAL["stl4"]
    for y in range(h):
        px[0, y] = PAL["dk4"]
        if w > 1:
            px[w - 1, y] = PAL["stl4"]
    cx, cy = w // 2, h // 2
    # Central drive shaft bearing boss (where Stage-2 flywheel mounts at (8,7,2))
    for dy in range(-2, 2):
        for dx in range(-2, 2):
            x, y = cx + dx, cy + dy
            if 1 <= x < w - 1 and 1 <= y < h - 1:
                px[x, y] = PAL["stl2"] if (dx < 0 or dy < 0) else PAL["dk1"]
    if 1 <= cx < w - 1 and 1 <= cy < h - 1:
        px[cx, cy] = PAL["dk4"]
        if cx - 1 >= 1:
            px[cx - 1, cy - 1] = PAL["hi1"]
    # Style-specific mechanical details (gear teeth / hydraulic pipes / cooling fins)
    if style == "a":
        for x in range(1, w - 1):
            if 1 < h - 2:
                px[x, 1] = PAL["dk3"]
                px[x, h - 2] = PAL["dk3"]
    elif style == "b":
        # Twin vertical hydraulic lines left & right of shaft
        for y in range(1, h - 1):
            if w >= 6:
                px[1, y] = PAL["stl3"]
                px[w - 2, y] = PAL["stl3"]
    else:
        # Horizontal machined cooling slots
        for y in range(1, h - 1, 2):
            for x in range(1, w - 1):
                if abs(x - cx) >= 2 or abs(y - cy) >= 2:
                    px[x, y] = PAL["dk3"]
    return im


def paint_glow_vent(w: int, h: int, lit: bool, pattern="vertical"):
    """Status lamp / glowing vent grille (dark steel when idle, warm yellow-orange when working)."""
    im = new_sprite(w, h, PAL["dk3"])
    px = im.load()
    for x in range(w):
        px[x, 0] = PAL["dk1"]
        if h > 1:
            px[x, h - 1] = PAL["dk4"]
    for y in range(h):
        px[0, y] = PAL["dk1"]
        if w > 1:
            px[w - 1, y] = PAL["dk4"]
    for y in range(max(0, 1 if h > 2 else 0), h - (1 if h > 2 else 0)):
        for x in range(max(0, 1 if w > 2 else 0), w - (1 if w > 2 else 0)):
            if pattern == "vertical":
                slot = (x % 2 == 1) if w >= 3 else True
            elif pattern == "horizontal":
                slot = (y % 2 == 1) if h >= 3 else True
            else:
                slot = True
            if slot:
                if lit:
                    px[x, y] = PAL["yel1"] if (y <= h // 2) else PAL["org1"]
                else:
                    px[x, y] = PAL["dk2"] if (y <= h // 2) else PAL["dk4"]
            else:
                px[x, y] = PAL["dk3"]
    return im


def paint_wellhead_top(w: int, h: int):
    """Top deck of the miner body showing central circular wellhead opening + collar bolts."""
    im = paint_chassis(w, h, rivets=True)
    px = im.load()
    cx, cy = w / 2.0 - 0.5, h / 2.0 - 0.5
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy)
            if d < 2.2:
                px[x, y] = PAL["dk4"]
            elif d < 3.4:
                px[x, y] = PAL["dk2"] if (x + y > cx + cy) else PAL["stl4"]
            elif d < 4.5:
                px[x, y] = PAL["stl1"] if (x < cx or y < cy) else PAL["stl3"]
    return im


def paint_pipe_shaft(w: int, h: int, spiral=False):
    """4x4 drill pipe texture with vertical steel sheen or spiral flutes."""
    im = new_sprite(w, h, PAL["stl3"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            if spiral and ((x + y) % 4 == 0):
                px[x, y] = PAL["dk2"]
            elif x == 0:
                px[x, y] = PAL["stl1"]
            elif x == 1:
                px[x, y] = PAL["mid3"]
            elif x == w - 1:
                px[x, y] = PAL["dk2"]
            else:
                px[x, y] = PAL["stl3"]
        if y in (0, h - 1):
            for x in range(w):
                px[x, y] = PAL["dk3"]
    return im


def paint_inlet_top(w: int, h: int):
    """Ore intake chute opening on body top deck (dark hopper cavity + hazard lip)."""
    im = new_sprite(w, h, PAL["dk4"])
    px = im.load()
    for x in range(w):
        px[x, 0] = PAL["yel3"] if x % 2 == 0 else PAL["dk2"]
        if h > 1:
            px[x, h - 1] = PAL["stl4"]
    for y in range(h):
        px[0, y] = PAL["stl3"]
        if w > 1:
            px[w - 1, y] = PAL["dk1"]
    return im


# =============================================================================
# Model & Blockbench Builder Helpers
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
    """Builds a Minecraft Java block model AND its matching Blockbench .bbmodel."""

    def __init__(self, variant: str, part: str, atlases: dict, particle_key: str):
        self.variant = variant
        self.part = part
        self.atlases = atlases
        self.particle_key = particle_key
        self.elements = []
        self.used_atlases = {particle_key}

    def add_box(self, name: str, fr, to, face_painters: dict,
                rotation=None, glow_faces=None, skip_faces=None):
        """
        face_painters: dict mapping face name (or "default") -> (atlas_key, sprite_key, painter_fn)
        painter_fn takes (w, h) and returns a PIL RGBA Image of size (w, h).
        """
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
            "credit": "Generated by tools/art/mn1_build.py for Singularity Iteration MN1",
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
                "folder": "block/producer/miner",
                "namespace": "mio_icif",
                "id": str(idx),
                "width": atlas.size,
                "height": atlas.size,
                "uv_width": atlas.size,
                "uv_height": atlas.size,
                "particle": (k == self.particle_key),
                "mode": "bitmap",
                "saved": True,
                "uuid": str(uuid.uuid5(uuid.NAMESPACE_DNS, f"mn1.{self.variant}.{self.part}.tex.{k}")),
                "source": f"data:image/png;base64,{b64}",
            })

        bb_elements = []
        outliner = []
        for idx, e in enumerate(self.elements):
            el_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"mn1.{self.variant}.{self.part}.el.{idx}.{e['name']}"))
            outliner.append(el_uuid)
            bb_faces = {}
            for f, fd in e["faces"].items():
                tk = fd["texture"].lstrip("#")
                # Blockbench stores UV in 0..16 for java_block
                bb_faces[f] = {
                    "uv": list(fd["uv"]),
                    "texture": key_to_idx[tk],
                }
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
            "meta": {
                "format_version": "4.10",
                "model_format": "java_block",
                "box_uv": False,
            },
            "name": f"mn1_{self.variant}_{self.part}",
            "model_identifier": f"mn1_{self.variant}_{self.part}",
            "visible_box": [1, 1, 0],
            "variable_placeholders": "",
            "resolution": {"width": 64, "height": 64},
            "elements": bb_elements,
            "outliner": outliner,
            "textures": bb_textures,
        }

    def write(self):
        vdir = os.path.join(MN1_DIR, self.variant)
        mdir = os.path.join(vdir, "models")
        bdir = os.path.join(vdir, "blockbench")
        os.makedirs(mdir, exist_ok=True)
        os.makedirs(bdir, exist_ok=True)
        with open(os.path.join(mdir, f"{self.part}.json"), "w", encoding="utf-8") as f:
            json.dump(self.build_model_json(), f, indent=2)
        with open(os.path.join(bdir, f"{self.part}.bbmodel"), "w", encoding="utf-8") as f:
            json.dump(self.build_bbmodel_json(), f, indent=2)


# =============================================================================
# Shared Painter Specs (concise shorthands)
# =============================================================================
def P_CH(key="ch_std", **kw):
    return ("chassis", key, lambda w, h: paint_chassis(w, h, **kw))


def P_ST(key="st_mid", **kw):
    return ("frame", key, lambda w, h: paint_steel(w, h, **kw))


def P_MC(key="mc_dk", **kw):
    return ("mech", key, lambda w, h: paint_steel(w, h, **kw))


def P_GLOW(atlas_key, key, lit, pattern="vertical"):
    return (atlas_key, key, lambda w, h: paint_glow_vent(w, h, lit=lit, pattern=pattern))


# =============================================================================
# Common Body Builder (respects flush east/south/west 4..12 x 4..12 & front flywheel recess)
# =============================================================================
def build_body_common(pb: PartBuilder, variant: str, lit: bool,
                      inlet_box, extra_fn=None):
    """
    Constructs a solid industrial miner base (0..16, 0..12, 0..16):
      - East, South, West flush at 0/16 across span 4..12, y 4..12 (cable ports!)
      - North front recess at x 4..12, y 3..11, z 0..4 reserved for Stage-2 flywheel
      - Detailed mechanical backing wall at z=4..16
      - Wellhead deck on top (y=12) + distinct ore inlet chute
      - Identical elements for body and body_on; only glow textures & neoforge_data change
    """
    ch_key = "chassis_on" if lit else "chassis"
    ch_std = (ch_key, f"ch_{variant}", lambda w, h: paint_chassis(w, h, rivets=True))
    ch_sock = (ch_key, f"ch_sock_{variant}", lambda w, h: paint_chassis(w, h, rivets=True, socket=True))
    ch_top = (ch_key, f"ch_top_{variant}", lambda w, h: paint_wellhead_top(w, h))
    ch_haz = (ch_key, f"ch_haz_{variant}", lambda w, h: paint_chassis(w, h, rivets=False, hazard_bottom=True))
    dk_base = (ch_key, f"dk_base_{variant}", lambda w, h: paint_steel(w, h, tone="dark"))
    recess_bk = (ch_key, f"rec_{variant}", lambda w, h: paint_recess_back(w, h, style=variant))
    glow_spec = (ch_key, f"glow_{variant}_{int(lit)}", lambda w, h: paint_glow_vent(w, h, lit=lit, pattern="vertical" if variant != "b" else "horizontal"))
    glow_faces = ("north",) if lit else ()

    # 1. Rear main block (z 4..16, y 2..12, x 0..16) -> guarantees flush E/S/W cable zones 4..12 x 4..12!
    pb.add_box(
        "chassis_core", [0, 2, 4], [16, 12, 16],
        {
            "north": recess_bk,
            "south": ch_sock,
            "west": ch_sock,
            "east": ch_sock,
            "up": ch_top,
            "down": dk_base,
        },
    )

    # 2. Heavy steel skid base (y 0..2, full footprint)
    pb.add_box(
        "base_skid_rear", [0, 0, 4], [16, 2, 16],
        {"default": dk_base},
        skip_faces=("up",),
    )
    pb.add_box(
        "base_skid_front", [0, 0, 0], [16, 3, 4],
        {"default": dk_base, "up": dk_base},
        skip_faces=("south",),
    )

    # 3. Front left & right chassis cheek wings flanking the flywheel recess (z 1..4 for 3D stepped depth)
    # Leave a clean 1-unit top step on the inlet side so the 3D ore hopper collar sits flush at y 11..12 with zero z-fight!
    w_top = 11 if variant == "b" else 12
    e_top = 11 if variant in ("a", "c") else 12
    pb.add_box(
        "front_wing_west", [0, 3, 1], [4, w_top, 4],
        {"default": ch_std, "east": dk_base, "north": ch_std},
        skip_faces=("south", "down"),
    )
    pb.add_box(
        "front_wing_east", [12, 3, 1], [16, e_top, 4],
        {"default": ch_std, "west": dk_base, "north": ch_std},
        skip_faces=("south", "down"),
    )

    # 4. Top brow bridge above flywheel recess (x 4..12, y 11..12, z 1..4)
    pb.add_box(
        "front_brow", [4, 11, 1], [12, 12, 4],
        {"default": ch_std, "down": dk_base, "north": ch_std},
        skip_faces=("south", "west", "east"),
    )

    # 5. Glowing status grilles mounted on front wings at z 0..1 (zero coplanar overlap!)
    pb.add_box(
        "lamp_west_glow", [1, 5, 0], [3, 10, 1],
        {"default": dk_base, "north": glow_spec},
        glow_faces=glow_faces,
        skip_faces=("south",),
    )
    pb.add_box(
        "lamp_east_glow", [13, 5, 0], [15, 10, 1],
        {"default": dk_base, "north": glow_spec},
        glow_faces=glow_faces,
        skip_faces=("south",),
    )

    # 6. Top-deck 3D ore intake hopper collar sitting cleanly on the stepped wing (y 11..12, z 1..4)
    ix0, iy0, iz0, ix1, iy1, iz1 = inlet_box
    inlet_top_spec = (ch_key, f"inlet_top_{variant}", lambda w, h: paint_inlet_top(w, h))
    pb.add_box(
        "ore_inlet_chute", [ix0, iy0, iz0], [ix1, iy1, iz1],
        {"default": dk_base, "up": inlet_top_spec, "north": ch_haz},
        skip_faces=("down",),
    )

    # 7. Variant-specific body accent details (must stay inside 0..16, 0..12, 0..16 and keep E/S/W 4..12 flush)
    if extra_fn is not None:
        extra_fn(pb, ch_key, lit)


# =============================================================================
# Shared Moving Parts Builders (with variant-specific silhouette tweaks)
# =============================================================================
def build_pipe_joint(pb: PartBuilder, variant: str):
    """16-tall drill pipe (shaft x/z 6..10, y 0..16) + couplings within radius 5."""
    shaft = ("mech", f"pipe_sh_{variant}", lambda w, h: paint_pipe_shaft(w, h, spiral=(variant == "b")))
    collar = ("mech", f"pipe_col_{variant}", lambda w, h: paint_steel(w, h, tone="dark", bolts=True))
    band = ("mech", f"pipe_bnd_{variant}", lambda w, h: paint_steel(w, h, tone="mid", stripes=(variant == "a")))

    # Continuous central shaft (x/z 6..10, y 0..16) - connects seamlessly when stacked
    pb.add_box("pipe_shaft", [6, 0, 6], [10, 16, 10], {"default": shaft})
    # Bottom & top threaded tool-joint collars (x/z 5..11 -> radius sqrt(3^2+3^2)=4.24 <= 5)
    pb.add_box("joint_collar_bot", [5, 0, 5], [11, 2, 11], {"default": collar})
    pb.add_box("joint_collar_top", [5, 14, 5], [11, 16, 11], {"default": collar})
    if variant == "c":
        # Heavy mid-span stabilizer ring
        pb.add_box("joint_mid_ring", [5, 7, 5], [11, 9, 11], {"default": band})
    elif variant == "a":
        pb.add_box("joint_grip_band", [5, 3, 5], [11, 4, 11], {"default": band})


def build_chuck(pb: PartBuilder, variant: str):
    """Rotating chuck (y 12..15, spins around (8,13.5,8), max radius 5.0)."""
    dk = ("mech", f"chk_dk_{variant}", lambda w, h: paint_steel(w, h, tone="dark"))
    st = ("mech", f"chk_st_{variant}", lambda w, h: paint_steel(w, h, tone="mid"))
    hz = ("mech", f"chk_hz_{variant}", lambda w, h: paint_steel(w, h, tone="dark", stripes=True))

    # Central rotary bushing ring (x/z 5..11 -> radius 4.24 <= 5)
    pb.add_box("chuck_hub", [5, 12, 5], [11, 14, 11], {"default": dk, "up": st})
    # 4 clamping jaws extending out to 4..12 on N/S/W/E (corners at (7,4) -> dist from (8,8) = sqrt(1+16)=4.12 <= 5!)
    jaw_h = 15
    pb.add_box("chuck_jaw_north", [7, 12, 4], [9, jaw_h, 6], {"default": st, "north": hz if variant == "b" else st})
    pb.add_box("chuck_jaw_south", [7, 12, 10], [9, jaw_h, 12], {"default": st, "south": hz if variant == "b" else st})
    pb.add_box("chuck_jaw_west", [4, 12, 7], [6, jaw_h, 9], {"default": st})
    pb.add_box("chuck_jaw_east", [10, 12, 7], [12, jaw_h, 9], {"default": st})
    if variant == "c":
        # Heavy upper lock cap
        pb.add_box("chuck_cap", [6, 14, 6], [10, 15, 10], {"default": dk})


# =============================================================================
# VARIANT A: Truss Derrick (桁架钻架)
# =============================================================================
def build_variant_a():
    atlases = {
        "chassis": Atlas("chassis", 64),
        "chassis_on": Atlas("chassis_on", 64),
        "frame": Atlas("frame", 64),
        "mech": Atlas("mech", 64),
    }

    def extra_body_a(pb, ch_key, lit):
        # Corner mounting gussets on front corners (x 0..2 / 14..16, y 10..12, z 0..1)
        st = ("frame", "a_gusset", lambda w, h: paint_steel(w, h, tone="dark"))
        pb.add_box("front_gusset_w", [0, 3, 0], [1, 12, 1], {"default": st}, skip_faces=("south",))
        pb.add_box("front_gusset_e", [15, 3, 0], [16, 12, 1], {"default": st}, skip_faces=("south",))

    for part, lit in (("body", False), ("body_on", True)):
        pb = PartBuilder("a", part, atlases, "chassis_on" if lit else "chassis")
        build_body_common(pb, "a", lit, inlet_box=(12, 11, 1, 16, 12, 4), extra_fn=extra_body_a)
        pb.write()

    # 3: mast_lower (y 12..32; clear x/z 3..13; door = south [5..11, 16..40, 13..16])
    pb = PartBuilder("a", "mast_lower", atlases, "chassis")
    st_leg = ("frame", "a_leg", lambda w, h: paint_steel(w, h, tone="mid", bolts=True))
    st_br = ("frame", "a_brace", lambda w, h: paint_steel(w, h, tone="dark"))
    st_hz = ("frame", "a_hz", lambda w, h: paint_steel(w, h, tone="dark", stripes=True))

    # 4 corner steel legs (2x2 each, strictly outside 3..13)
    for name, x0, z0 in (("leg_nw", 0, 0), ("leg_ne", 14, 0), ("leg_sw", 0, 14), ("leg_se", 14, 14)):
        pb.add_box(name, [x0, 12, z0], [x0 + 2, 32, z0 + 2], {"default": st_leg}, skip_faces=("down", "up"))

    # Horizontal tie-beams at y=12..14 (base collar), y=21..23 (mid-ring), y=30..32 (top splice)
    # South side ONLY has base collar at y=12..14 (below door y=16..40!), leaving south door 100% open!
    pb.add_box("tie_base_s", [2, 12, 14], [14, 14, 16], {"default": st_br}, skip_faces=("west", "east"))
    for y0, tag in ((12, "base"), (21, "mid"), (30, "top")):
        pb.add_box(f"tie_{tag}_n", [2, y0, 0], [14, y0 + 2, 2], {"default": st_br}, skip_faces=("west", "east"))
        pb.add_box(f"tie_{tag}_w", [0, y0, 2], [2, y0 + 2, 14], {"default": st_br}, skip_faces=("north", "south"))
        pb.add_box(f"tie_{tag}_e", [14, y0, 2], [16, y0 + 2, 14], {"default": st_br}, skip_faces=("north", "south"))

    # Rock-solid 45-deg K-braces (chevron /\) anchored directly into corner legs & horizontal tie-beams!
    # Lower bay (y 14..21) and upper bay (y 23..30), placed on outer 1-unit skin (strictly outside 3..13!)
    for bay, yc in (("lo", 17.5), ("hi", 26.5)):
        # West face (x 0..1)
        pb.add_box(f"brace_w_{bay}_n", [0, yc - 5, 4.5], [1, yc + 5, 5.5], {"default": st_br},
                   rotation={"origin": [0.5, yc, 5.0], "axis": "x", "angle": 45})
        pb.add_box(f"brace_w_{bay}_s", [0, yc - 5, 10.5], [1, yc + 5, 11.5], {"default": st_br},
                   rotation={"origin": [0.5, yc, 11.0], "axis": "x", "angle": -45})
        # East face (x 15..16)
        pb.add_box(f"brace_e_{bay}_n", [15, yc - 5, 4.5], [16, yc + 5, 5.5], {"default": st_br},
                   rotation={"origin": [15.5, yc, 5.0], "axis": "x", "angle": 45})
        pb.add_box(f"brace_e_{bay}_s", [15, yc - 5, 10.5], [16, yc + 5, 11.5], {"default": st_br},
                   rotation={"origin": [15.5, yc, 11.0], "axis": "x", "angle": -45})
    # North face K-braces (z 0..1) — keep element count <= 24 (4 legs + 10 ties + 8 side + 2 north = 24!)
    pb.add_box("brace_n_lo_w", [4.5, 12.5, 0], [5.5, 22.5, 1], {"default": st_br},
               rotation={"origin": [5.0, 17.5, 0.5], "axis": "z", "angle": -45})
    pb.add_box("brace_n_lo_e", [10.5, 12.5, 0], [11.5, 22.5, 1], {"default": st_br},
               rotation={"origin": [11.0, 17.5, 0.5], "axis": "z", "angle": 45})
    pb.write()

    # 4: mast_upper (local y 0..16 -> assembled 32..48; clear y 32..46 => local y 0..14; crown block at local y 14..16!)
    pb = PartBuilder("a", "mast_upper", atlases, "chassis")
    for name, x0, z0 in (("uleg_nw", 0, 0), ("uleg_ne", 14, 0), ("uleg_sw", 0, 14), ("uleg_se", 14, 14)):
        pb.add_box(name, [x0, 0, z0], [x0 + 2, 14, z0 + 2], {"default": st_leg}, skip_faces=("down",))
    # Upper ring beams at local y 8..10 (assembled 40..42 -> above south door y=16..40!)
    pb.add_box("utie_n", [2, 8, 0], [14, 10, 2], {"default": st_br}, skip_faces=("west", "east"))
    pb.add_box("utie_s", [2, 8, 14], [14, 10, 16], {"default": st_br}, skip_faces=("west", "east"))
    pb.add_box("utie_w", [0, 8, 2], [2, 10, 14], {"default": st_br}, skip_faces=("north", "south"))
    pb.add_box("utie_e", [14, 8, 2], [16, 10, 14], {"default": st_br}, skip_faces=("north", "south"))
    # Upper K-braces anchored between y=0 (lower mast top tie) and y=8 (upper tie) -> yc=4.5, length 9
    pb.add_box("ubrace_w_n", [0, 0, 4.5], [1, 9, 5.5], {"default": st_br},
               rotation={"origin": [0.5, 4.5, 5.0], "axis": "x", "angle": 45})
    pb.add_box("ubrace_w_s", [0, 0, 10.5], [1, 9, 11.5], {"default": st_br},
               rotation={"origin": [0.5, 4.5, 11.0], "axis": "x", "angle": -45})
    pb.add_box("ubrace_e_n", [15, 0, 4.5], [16, 9, 5.5], {"default": st_br},
               rotation={"origin": [15.5, 4.5, 5.0], "axis": "x", "angle": 45})
    pb.add_box("ubrace_e_s", [15, 0, 10.5], [16, 9, 11.5], {"default": st_br},
               rotation={"origin": [15.5, 4.5, 11.0], "axis": "x", "angle": -45})
    pb.add_box("ubrace_n_w", [4.5, 0, 0], [5.5, 9, 1], {"default": st_br},
               rotation={"origin": [5.0, 4.5, 0.5], "axis": "z", "angle": -45})
    pb.add_box("ubrace_n_e", [10.5, 0, 0], [11.5, 9, 1], {"default": st_br},
               rotation={"origin": [11.0, 4.5, 0.5], "axis": "z", "angle": 45})
    # Crown block (天车) at local y 14..16 (assembled y 46..48 -> completely above clear zone!)
    pb.add_box("crown_frame_n", [0, 14, 0], [16, 16, 3], {"default": st_hz, "up": st_leg})
    pb.add_box("crown_frame_s", [0, 14, 13], [16, 16, 16], {"default": st_leg})
    pb.add_box("crown_frame_w", [0, 14, 3], [3, 16, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("crown_frame_e", [13, 14, 3], [16, 16, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("crown_sheave_beam", [3, 14, 6], [13, 16, 10], {"default": ("frame", "a_sheave", lambda w, h: paint_steel(w, h, tone="deep"))})
    pb.write()

    # 5: mast_folded (y 12..16: truss folded flat like a collapsed derrick cap)
    pb = PartBuilder("a", "mast_folded", atlases, "chassis")
    pb.add_box("fold_hinge_nw", [0, 12, 0], [3, 15, 3], {"default": st_br})
    pb.add_box("fold_hinge_ne", [13, 12, 0], [16, 15, 3], {"default": st_br})
    pb.add_box("fold_hinge_sw", [0, 12, 13], [3, 15, 16], {"default": st_br})
    pb.add_box("fold_hinge_se", [13, 12, 13], [16, 15, 16], {"default": st_br})
    # Folded truss rails lying flat on left/right + hazard crown cap resting in center
    pb.add_box("fold_rail_w", [1, 13, 3], [3, 15, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("fold_rail_e", [13, 13, 3], [15, 15, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("fold_brace_1", [3, 13, 7], [13, 14, 9], {"default": st_br},
               rotation={"origin": [8, 13.5, 8], "axis": "y", "angle": 22.5})
    pb.add_box("fold_crown_cap", [4, 14, 4], [12, 16, 12], {"default": st_hz, "up": st_leg})
    pb.write()

    # 6: top_drive (3..13, 0..8, 3..13)
    pb = PartBuilder("a", "top_drive", atlases, "chassis")
    ch_td = ("chassis", "a_td_ch", lambda w, h: paint_chassis(w, h, rivets=True))
    pb.add_box("td_motor_housing", [4, 2, 4], [12, 7, 12], {"default": ch_td, "up": st_leg, "down": st_br})
    pb.add_box("td_lower_collar", [5, 0, 5], [11, 2, 11], {"default": st_br})
    pb.add_box("td_bail_top", [6, 7, 6], [10, 8, 10], {"default": st_hz})
    # Guide shoes reaching out to x=3 and x=13
    pb.add_box("td_shoe_w", [3, 3, 6], [4, 6, 10], {"default": st_br}, skip_faces=("east",))
    pb.add_box("td_shoe_e", [12, 3, 6], [13, 6, 10], {"default": st_br}, skip_faces=("west",))
    pb.write()

    # 7 & 8: chuck & pipe_joint
    pb = PartBuilder("a", "chuck", atlases, "chassis")
    build_chuck(pb, "a")
    pb.write()
    pb = PartBuilder("a", "pipe_joint", atlases, "chassis")
    build_pipe_joint(pb, "a")
    pb.write()

    # Save textures & variant.json
    tdir = os.path.join(MN1_DIR, "a", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(MN1_DIR, "a", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "桁架钻架",
            "door": "south",
            "inlet": [14, 12, 2.5],
            "notes": "四角经典钢桁架与45度K形斜撑，顶部带工程黄警示天车架，南侧贯通接管口。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# VARIANT B: Hydraulic Mast (液压导轨 / 桩工机械单侧双柱)
# =============================================================================
def build_variant_b():
    atlases = {
        "chassis": Atlas("chassis", 64),
        "chassis_on": Atlas("chassis_on", 64),
        "frame": Atlas("frame", 64),
        "mech": Atlas("mech", 64),
    }

    def extra_body_b(pb, ch_key, lit):
        # Heavy front stabilizer outrigger pads on lower corners (x 0..3 / 13..16, y 3..5, z 0..1)
        st = ("frame", "b_pad", lambda w, h: paint_steel(w, h, tone="deep"))
        pb.add_box("stabilizer_pad_w", [0, 3, 0], [3, 5, 1], {"default": st}, skip_faces=("south", "down"))
        pb.add_box("stabilizer_pad_e", [13, 3, 0], [16, 5, 1], {"default": st}, skip_faces=("south", "down"))

    for part, lit in (("body", False), ("body_on", True)):
        pb = PartBuilder("b", part, atlases, "chassis_on" if lit else "chassis")
        build_body_common(pb, "b", lit, inlet_box=(0, 11, 1, 4, 12, 4), extra_fn=extra_body_b)
        pb.write()

    # 3: mast_lower (y 12..32) — ALL structure concentrated on SOUTH spine (z 13..16)!
    # North, East, West completely open! -> door = "north"
    pb = PartBuilder("b", "mast_lower", atlases, "chassis")
    st_rail = ("frame", "b_rail", lambda w, h: paint_steel(w, h, tone="mid", bolts=True))
    st_cyl = ("frame", "b_cyl", lambda w, h: paint_steel(w, h, tone="dark"))
    st_rod = ("frame", "b_rod", lambda w, h: paint_steel(w, h, chrome=True))
    st_hz = ("frame", "b_hz", lambda w, h: paint_steel(w, h, tone="dark", stripes=True))
    ch_sh = ("chassis", "b_shroud", lambda w, h: paint_chassis(w, h, rivets=True))

    # Twin heavy vertical guide rails on south side (x 2..5 and x 11..14, z 13..16)
    pb.add_box("rail_sw", [2, 12, 13], [5, 32, 16], {"default": st_rail, "south": ch_sh}, skip_faces=("down", "up"))
    pb.add_box("rail_se", [11, 12, 13], [14, 32, 16], {"default": st_rail, "south": ch_sh}, skip_faces=("down", "up"))
    # Central hydraulic cylinder barrel (lower half y 12..25) + bright chrome piston rod (y 25..32)
    pb.add_box("hyd_cylinder_lower", [6, 12, 13], [10, 25, 16], {"default": st_cyl, "north": st_hz})
    pb.add_box("hyd_piston_lower", [7, 25, 14], [9, 32, 16], {"default": st_rod}, skip_faces=("down", "up"))
    # Rear cross-brace ties connecting the two rails (z 14..16, x 5..11 -> outside 3..13!)
    pb.add_box("rail_tie_bot", [5, 12, 14], [11, 15, 16], {"default": st_cyl}, skip_faces=("west", "east"))
    pb.add_box("rail_tie_top", [5, 29, 14], [11, 32, 16], {"default": st_cyl}, skip_faces=("west", "east"))
    # Side hydraulic hose manifolds tucked at x 1..2 and x 14..15, z 14..16 (outside 3..13!)
    pb.add_box("hose_duct_w", [1, 12, 14], [2, 30, 16], {"default": st_cyl}, skip_faces=("east", "down"))
    pb.add_box("hose_duct_e", [14, 12, 14], [15, 30, 16], {"default": st_cyl}, skip_faces=("west", "down"))
    pb.write()

    # 4: mast_upper (local y 0..16 -> assembled 32..48; clear y 32..46 => local y 0..14)
    pb = PartBuilder("b", "mast_upper", atlases, "chassis")
    pb.add_box("urail_sw", [2, 0, 13], [5, 14, 16], {"default": st_rail, "south": ch_sh}, skip_faces=("down",))
    pb.add_box("urail_se", [11, 0, 13], [14, 14, 16], {"default": st_rail, "south": ch_sh}, skip_faces=("down",))
    pb.add_box("hyd_piston_upper", [7, 0, 14], [9, 14, 16], {"default": st_rod}, skip_faces=("down",))
    pb.add_box("urail_tie_mid", [5, 10, 14], [11, 13, 16], {"default": st_cyl}, skip_faces=("west", "east"))
    # Cantilever gooseneck crown head at local y 14..16 (assembled y 46..48, reaches forward over drill axis!)
    pb.add_box("crown_spine", [2, 14, 11], [14, 16, 16], {"default": ch_sh, "south": st_hz})
    pb.add_box("crown_arm_w", [4, 14, 4], [6, 16, 11], {"default": st_rail}, skip_faces=("south",))
    pb.add_box("crown_arm_e", [10, 14, 4], [12, 16, 11], {"default": st_rail}, skip_faces=("south",))
    pb.add_box("crown_pulley_box", [6, 14, 5], [10, 16, 11], {"default": st_hz, "up": st_cyl})
    pb.write()

    # 5: mast_folded (y 12..16: hydraulic twin rails & cylinder folded forward horizontally over body!)
    pb = PartBuilder("b", "mast_folded", atlases, "chassis")
    pb.add_box("fold_pivot_s", [2, 12, 12], [14, 15, 16], {"default": st_cyl, "south": st_hz})
    pb.add_box("fold_rail_w", [2, 13, 2], [5, 16, 12], {"default": st_rail, "up": ch_sh}, skip_faces=("south",))
    pb.add_box("fold_rail_e", [11, 13, 2], [14, 16, 12], {"default": st_rail, "up": ch_sh}, skip_faces=("south",))
    pb.add_box("fold_cylinder", [6, 13, 4], [10, 16, 12], {"default": st_cyl, "up": st_rod}, skip_faces=("south",))
    pb.add_box("fold_head_nose", [5, 12, 1], [11, 15, 4], {"default": st_hz, "up": st_cyl})
    pb.write()

    # 6: top_drive (3..13, 0..8, 3..13) — cantilevered rotary carriage hugging south rails (z=13)!
    pb = PartBuilder("b", "top_drive", atlases, "chassis")
    ch_td = ("chassis", "b_td_ch", lambda w, h: paint_chassis(w, h, rivets=True))
    pb.add_box("td_carriage_back", [4, 1, 11], [12, 8, 13], {"default": st_cyl, "south": st_rail})
    pb.add_box("td_rotary_head", [5, 2, 5], [11, 7, 11], {"default": ch_td, "north": st_hz}, skip_faces=("south",))
    pb.add_box("td_spindle_neck", [6, 0, 6], [10, 2, 10], {"default": st_cyl})
    pb.add_box("td_top_cap", [6, 7, 6], [10, 8, 11], {"default": st_rail}, skip_faces=("south",))
    pb.write()

    # 7 & 8: chuck & pipe_joint
    pb = PartBuilder("b", "chuck", atlases, "chassis")
    build_chuck(pb, "b")
    pb.write()
    pb = PartBuilder("b", "pipe_joint", atlases, "chassis")
    build_pipe_joint(pb, "b")
    pb.write()

    tdir = os.path.join(MN1_DIR, "b", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(MN1_DIR, "b", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "液压导轨",
            "door": "north",
            "inlet": [2, 12, 2.5],
            "notes": "南侧单面重型双导轨配镀铬液压油缸与悬臂鹅颈天车，北东西三面完全开阔，收起时导轨整体前倾平放。"
        }, f, ensure_ascii=False, indent=2)


# =============================================================================
# VARIANT C: Gantry Frame (龙门框架 / 重型机床式)
# =============================================================================
def build_variant_c():
    atlases = {
        "chassis": Atlas("chassis", 64),
        "chassis_on": Atlas("chassis_on", 64),
        "frame": Atlas("frame", 64),
        "mech": Atlas("mech", 64),
    }

    def extra_body_c(pb, ch_key, lit):
        # Machined side plinth trim reinforcing the gantry column bases on north-west/east
        st = ("frame", "c_trim", lambda w, h: paint_steel(w, h, tone="mid"))
        pb.add_box("gantry_foot_w", [0, 10, 0], [3, 12, 1], {"default": st}, skip_faces=("south",))
        pb.add_box("gantry_foot_e", [13, 10, 0], [16, 12, 1], {"default": st}, skip_faces=("south",))

    for part, lit in (("body", False), ("body_on", True)):
        pb = PartBuilder("c", part, atlases, "chassis_on" if lit else "chassis")
        build_body_common(pb, "c", lit, inlet_box=(12, 11, 1, 16, 12, 4), extra_fn=extra_body_c)
        pb.write()

    # 3: mast_lower (y 12..32) — Twin thick solid box columns on WEST (x 0..3) and EAST (x 13..16)
    # North and South completely open! -> door = "north"
    pb = PartBuilder("c", "mast_lower", atlases, "chassis")
    ch_col = ("chassis", "c_col_ch", lambda w, h: paint_chassis(w, h, rivets=True, vent=True))
    ch_pln = ("chassis", "c_col_pln", lambda w, h: paint_chassis(w, h, rivets=True))
    st_dk = ("frame", "c_dk", lambda w, h: paint_steel(w, h, tone="dark", bolts=True))
    st_hz = ("frame", "c_hz", lambda w, h: paint_steel(w, h, tone="dark", stripes=True))

    # Base plinths (x 0..3 / 13..16, y 12..15, z 2..14)
    pb.add_box("col_base_w", [0, 12, 2], [3, 15, 14], {"default": st_dk, "north": st_hz, "south": st_hz}, skip_faces=("down",))
    pb.add_box("col_base_e", [13, 12, 2], [16, 15, 14], {"default": st_dk, "north": st_hz, "south": st_hz}, skip_faces=("down",))
    # Main wide box columns (x 0..3 / 13..16, y 15..32, z 3..13)
    pb.add_box("col_lower_w", [0, 15, 3], [3, 32, 13], {"default": ch_pln, "west": ch_col, "east": st_dk}, skip_faces=("down", "up"))
    pb.add_box("col_lower_e", [13, 15, 3], [16, 32, 13], {"default": ch_pln, "east": ch_col, "west": st_dk}, skip_faces=("down", "up"))
    # Vertical steel guide ribs on inner side of columns (still strictly inside x 2..3 and 13..14 -> outside 3..13?
    # Already inside x 0..3 and 13..16! Add outer vertical reinforcement fins at z=2..3 & 13..14, x 0..2 / 14..16)
    pb.add_box("col_fin_nw", [0, 15, 2], [2, 32, 3], {"default": st_dk}, skip_faces=("south", "down", "up"))
    pb.add_box("col_fin_sw", [0, 15, 13], [2, 32, 14], {"default": st_dk}, skip_faces=("north", "down", "up"))
    pb.add_box("col_fin_ne", [14, 15, 2], [16, 32, 3], {"default": st_dk}, skip_faces=("south", "down", "up"))
    pb.add_box("col_fin_se", [14, 15, 13], [16, 32, 14], {"default": st_dk}, skip_faces=("north", "down", "up"))
    pb.write()

    # 4: mast_upper (local y 0..16 -> assembled 32..48; clear y 32..46 => local y 0..14)
    pb = PartBuilder("c", "mast_upper", atlases, "chassis")
    pb.add_box("col_upper_w", [0, 0, 3], [3, 14, 13], {"default": ch_pln, "west": ch_col, "east": st_dk}, skip_faces=("down", "up"))
    pb.add_box("col_upper_e", [13, 0, 3], [16, 14, 13], {"default": ch_pln, "east": ch_col, "west": st_dk}, skip_faces=("down", "up"))
    pb.add_box("ucol_fin_nw", [0, 0, 2], [2, 14, 3], {"default": st_dk}, skip_faces=("south", "down", "up"))
    pb.add_box("ucol_fin_sw", [0, 0, 13], [2, 14, 14], {"default": st_dk}, skip_faces=("north", "down", "up"))
    pb.add_box("ucol_fin_ne", [14, 0, 2], [16, 14, 3], {"default": st_dk}, skip_faces=("south", "down", "up"))
    pb.add_box("ucol_fin_se", [14, 0, 13], [16, 14, 14], {"default": st_dk}, skip_faces=("north", "down", "up"))
    # Massive monolithic gantry cross-beam at local y 14..16 (assembled y 46..48)
    pb.add_box("gantry_beam_main", [0, 14, 2], [16, 16, 14], {"default": ch_pln, "north": st_hz, "south": st_hz, "down": st_dk})
    pb.write()

    # 5: mast_folded (y 12..16: telescoping gantry cross-beam lowered directly onto body top!)
    pb = PartBuilder("c", "mast_folded", atlases, "chassis")
    pb.add_box("fold_col_w", [0, 12, 2], [3, 14, 14], {"default": st_dk}, skip_faces=("down", "up"))
    pb.add_box("fold_col_e", [13, 12, 2], [16, 14, 14], {"default": st_dk}, skip_faces=("down", "up"))
    pb.add_box("fold_gantry_beam", [0, 14, 2], [16, 16, 14], {"default": ch_pln, "north": st_hz, "south": st_hz, "down": st_dk})
    pb.add_box("fold_center_lock", [5, 12, 5], [11, 14, 11], {"default": st_dk}, skip_faces=("down", "up"))
    pb.write()

    # 6: top_drive (3..13, 0..8, 3..13) — full-width gantry bridge carriage spanning x 3..13!
    pb = PartBuilder("c", "top_drive", atlases, "chassis")
    ch_td = ("chassis", "c_td_ch", lambda w, h: paint_chassis(w, h, rivets=True))
    pb.add_box("td_gantry_bridge", [3, 3, 5], [13, 7, 11], {"default": ch_td, "north": st_hz, "south": st_hz})
    pb.add_box("td_spindle_box", [5, 0, 5], [11, 3, 11], {"default": st_dk}, skip_faces=("up",))
    pb.add_box("td_upper_gearbox", [5, 7, 6], [11, 8, 10], {"default": st_dk}, skip_faces=("down",))
    pb.write()

    # 7 & 8: chuck & pipe_joint
    pb = PartBuilder("c", "chuck", atlases, "chassis")
    build_chuck(pb, "c")
    pb.write()
    pb = PartBuilder("c", "pipe_joint", atlases, "chassis")
    build_pipe_joint(pb, "c")
    pb.write()

    tdir = os.path.join(MN1_DIR, "c", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    with open(os.path.join(MN1_DIR, "c", "variant.json"), "w", encoding="utf-8") as f:
        json.dump({
            "name": "龙门框架",
            "door": "north",
            "inlet": [14, 12, 2.5],
            "notes": "左右宽厚箱形机壳立柱配顶部整体式重型龙门大横梁，前后全贯通，收起时横梁沿立柱直接沉降压低。"
        }, f, ensure_ascii=False, indent=2)


def main():
    build_variant_a()
    build_variant_b()
    build_variant_c()
    print("Generated MN1 Stage-1 variants: a, b, c")


if __name__ == "__main__":
    main()
