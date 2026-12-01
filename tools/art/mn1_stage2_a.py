#!/usr/bin/env python3
"""
MN1 Stage-2 Extension for Selected Variant A (桁架钻架):
  1. Updates Variant A body/body_on so the side (east/west) and back (south)
     cable sockets are dead-centered at the block center (x=8 / z=8, y=7.5).
  2. Adds top_drive indicator band using texture variable `#mark` (default `mark_iron`).
  3. Builds the 3 Stage-2 parts for Variant A:
       - flywheel   (4..12, 3..11, 0..4, spin around z at (8,7,2), r <= 4)
       - laser_head (3..13, 0..8, 3..13, at y+24)
       - bit        (1..15, 0..12, 1..15, spin around y at (8,6,8), r <= 7, uses `#bit`)
  4. Generates the 6 Stage-2 textures with identical layouts per group:
       - bit_iron.png, bit_diamond.png, bit_iridium.png
       - mark_iron.png, mark_diamond.png, mark_iridium.png
  5. Renders a supplementary Stage-2 parts preview sheet (docs/art/previews/MN1-a-stage2-parts.png)
     showing laser_head, flywheel, 3 bit tiers, and 3 top_drive mark tiers.

Uses only Python standard library + Pillow.
"""

import json
import math
import os
import sys
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mn1_build as b
import mn1_common as m
import preview_mn1 as pv

PAL = b.PAL

# Material palettes for Stage-2 bit & top_drive mark tiers (no pure black!)
TIER_PALS = {
    "iron": {
        "hi": (244, 246, 248, 255),
        "mid": (196, 202, 210, 255),
        "sh": (132, 138, 148, 255),
        "dk": (76, 80, 88, 255),
        "accent": (226, 232, 238, 255),
    },
    "diamond": {
        "hi": (190, 252, 255, 255),
        "mid": (86, 224, 236, 255),
        "sh": (34, 152, 176, 255),
        "dk": (24, 86, 108, 255),
        "accent": (140, 248, 255, 255),
    },
    "iridium": {
        "hi": (250, 248, 255, 255),
        "mid": (208, 206, 236, 255),
        "sh": (136, 134, 178, 255),
        "dk": (74, 72, 108, 255),
        "accent": (236, 224, 255, 255),
    },
}


def paint_chassis_centered_socket(w: int, h: int, cx: float, cy: float):
    """Light-grey casing with dark octagonal cable socket centered at exact (cx, cy) pixel coords."""
    im = b.paint_chassis(w, h, rivets=True, socket=False)
    px = im.load()
    # Symmetric 7x7 / 8x8 octagonal cable port centered at (cx, cy)
    for y in range(h):
        for x in range(w):
            dx = x + 0.5 - cx
            dy = y + 0.5 - cy
            adx, ady = abs(dx), abs(dy)
            # Octagon test: max(|dx|,|dy|) <= 3.5 and |dx|+|dy| <= 5.0
            if max(adx, ady) <= 3.5 and (adx + ady) <= 5.0:
                if max(adx, ady) >= 2.6 or (adx + ady) >= 4.1:
                    # Outer metallic bezel (top-left lit)
                    px[x, y] = PAL["stl3"] if (dx + dy < 0) else PAL["dk2"]
                elif max(adx, ady) <= 1.2:
                    # Deep socket bore
                    px[x, y] = PAL["dk4"]
                elif max(adx, ady) <= 2.0:
                    px[x, y] = PAL["dk3"]
                else:
                    px[x, y] = PAL["dk1"] if (dx + dy < 0) else PAL["dk2"]
    return im


def paint_mark_strip(w: int, h: int, tier: str):
    """Tier indicator band for top_drive (#mark): bold, ground-readable tier color strip."""
    tp = TIER_PALS[tier]
    im = Image.new("RGBA", (w, h), PAL["dk2"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            if x == 0 or x == w - 1:
                px[x, y] = PAL["dk2"] if y == 0 else PAL["dk3"]
            else:
                # Bold 2-pixel-tall tier color strip readable from ground level
                if y == 0:
                    px[x, y] = tp["hi"] if x <= w // 2 else tp["mid"]
                else:
                    px[x, y] = tp["mid"] if x <= w // 2 else tp["sh"]
    return im


def paint_bit_atlas(tier: str) -> Image.Image:
    """
    32x32 shared-layout texture for the rotary drill bit (bit_iron / bit_diamond / bit_iridium).
    All three tiers share the exact same UV regions:
      - (0, 0, 16, 16): heavy spiral-fluted bit body (dark steel base + tier-colored cutting edges)
      - (16, 0, 32, 16): hardened tier-colored cutter teeth / blades
      - (0, 16, 16, 32): top shank / collar dark steel with tier rivets
      - (16, 16, 32, 32): bottom pilot cone & hardened tip (brightest tier material)
    """
    tp = TIER_PALS[tier]
    im = Image.new("RGBA", (32, 32), PAL["dk2"])
    px = im.load()

    # Region 1: (0..16, 0..16) fluted drill body
    for y in range(16):
        for x in range(16):
            if (x + y) % 4 == 0:
                px[x, y] = tp["hi"] if x < 8 else tp["mid"]
            elif (x + y) % 4 == 1:
                px[x, y] = tp["sh"]
            elif x % 4 == 0:
                px[x, y] = PAL["stl4"]
            else:
                px[x, y] = PAL["dk2"] if y < 10 else PAL["dk3"]

    # Region 2: (16..32, 0..16) cutter blades (tier material with crisp top-left bevel)
    for y in range(16):
        for x in range(16, 32):
            lx = x - 16
            if lx == 0 or y == 0:
                px[x, y] = tp["hi"]
            elif lx == 15 or y == 15:
                px[x, y] = tp["dk"]
            elif (lx + y) % 3 == 0:
                px[x, y] = tp["accent"]
            elif lx < 8:
                px[x, y] = tp["mid"]
            else:
                px[x, y] = tp["sh"]

    # Region 3: (0..16, 16..32) threaded shank / dark steel collar
    for y in range(16, 32):
        ly = y - 16
        for x in range(16):
            if ly % 3 == 0:
                px[x, y] = PAL["stl3"] if x < 8 else PAL["dk1"]
            elif x == 0:
                px[x, y] = PAL["stl2"]
            elif x == 15:
                px[x, y] = PAL["dk4"]
            else:
                px[x, y] = PAL["dk2"]
            if ly in (2, 13) and x in (2, 7, 13):
                px[x, y] = tp["mid"]

    # Region 4: (16..32, 16..32) hardened pilot tip (brightest tier specular)
    for y in range(16, 32):
        ly = y - 16
        for x in range(16, 32):
            lx = x - 16
            if lx < 4 and ly < 4:
                px[x, y] = tp["hi"]
            elif lx == 15 or ly == 15:
                px[x, y] = tp["dk"]
            elif (lx + ly) % 2 == 0:
                px[x, y] = tp["accent"]
            else:
                px[x, y] = tp["mid"]

    return im


def paint_laser_lens(w: int, h: int):
    """Focused high-energy amber/orange laser emitter optic lens."""
    im = Image.new("RGBA", (w, h), PAL["dk3"])
    px = im.load()
    cx, cy = w / 2.0, h / 2.0
    for y in range(h):
        for x in range(w):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < min(w, h) * 0.25:
                px[x, y] = PAL["yel1"]
            elif d < min(w, h) * 0.42:
                px[x, y] = PAL["org1"]
            elif d < min(w, h) * 0.52:
                px[x, y] = PAL["dk1"]
            else:
                px[x, y] = PAL["dk3"]
    return im


def build_variant_a_stage2():
    """Rebuild Variant A with centered side/back sockets + Stage-2 parts & textures."""
    atlases = {
        "chassis": b.Atlas("chassis", 64),
        "chassis_on": b.Atlas("chassis_on", 64),
        "frame": b.Atlas("frame", 64),
        "mech": b.Atlas("mech", 64),
    }

    # --- 1 & 2: body & body_on (with EXACT centered sockets on west, east, south!) ---
    for part, lit in (("body", False), ("body_on", True)):
        pb = b.PartBuilder("a", part, atlases, "chassis_on" if lit else "chassis")
        ch_key = "chassis_on" if lit else "chassis"
        ch_std = (ch_key, "a_ch_std", lambda w, h: b.paint_chassis(w, h, rivets=True))
        # Block center: x=8, z=8, y=7.5 (vertically centered in y 2..12 & aligned inside 4..12 cable zone!)
        # On chassis_core (x 0..16, y 2..12, z 4..16):
        #   south (w=16, h=10): x=8 -> cx=8.0, y=7.5 -> cy=4.5
        #   west  (w=12, h=10, u=0 is z=4): z=8 -> cx=4.0, y=7.5 -> cy=4.5
        #   east  (w=12, h=10, u=0 is z=16): z=8 -> cx=8.0, y=7.5 -> cy=4.5
        ch_south = (ch_key, "a_sock_s", lambda w, h: paint_chassis_centered_socket(w, h, 8.0, 4.5))
        ch_west = (ch_key, "a_sock_w", lambda w, h: paint_chassis_centered_socket(w, h, 4.0, 4.5))
        ch_east = (ch_key, "a_sock_e", lambda w, h: paint_chassis_centered_socket(w, h, 8.0, 4.5))
        ch_top = (ch_key, "a_top", lambda w, h: b.paint_wellhead_top(w, h))
        ch_haz = (ch_key, "a_haz", lambda w, h: b.paint_chassis(w, h, rivets=False, hazard_bottom=True))
        dk_base = (ch_key, "a_dk_base", lambda w, h: b.paint_steel(w, h, tone="dark"))
        recess_bk = (ch_key, "a_rec", lambda w, h: b.paint_recess_back(w, h, style="a"))
        glow_spec = (ch_key, f"a_glow_{int(lit)}", lambda w, h: b.paint_glow_vent(w, h, lit=lit, pattern="vertical"))
        inlet_top_spec = (ch_key, "a_inlet_top", lambda w, h: b.paint_inlet_top(w, h))
        st_gus = ("frame", "a_gusset", lambda w, h: b.paint_steel(w, h, tone="dark"))
        glow_faces = ("north",) if lit else ()

        pb.add_box(
            "chassis_core", [0, 2, 4], [16, 12, 16],
            {
                "north": recess_bk,
                "south": ch_south,
                "west": ch_west,
                "east": ch_east,
                "up": ch_top,
                "down": dk_base,
            },
        )
        pb.add_box("base_skid_rear", [0, 0, 4], [16, 2, 16], {"default": dk_base}, skip_faces=("up",))
        pb.add_box("base_skid_front", [0, 0, 0], [16, 3, 4], {"default": dk_base}, skip_faces=("south",))
        pb.add_box("front_wing_west", [0, 3, 1], [4, 12, 4], {"default": ch_std, "east": dk_base}, skip_faces=("south", "down"))
        pb.add_box("front_wing_east", [12, 3, 1], [16, 11, 4], {"default": ch_std, "west": dk_base}, skip_faces=("south", "down"))
        pb.add_box("front_brow", [4, 11, 1], [12, 12, 4], {"default": ch_std, "down": dk_base}, skip_faces=("south", "west", "east"))
        pb.add_box("lamp_west_glow", [1, 5, 0], [3, 10, 1], {"default": dk_base, "north": glow_spec}, glow_faces=glow_faces, skip_faces=("south",))
        pb.add_box("lamp_east_glow", [13, 5, 0], [15, 10, 1], {"default": dk_base, "north": glow_spec}, glow_faces=glow_faces, skip_faces=("south",))
        pb.add_box("ore_inlet_chute", [12, 11, 1], [16, 12, 4], {"default": dk_base, "up": inlet_top_spec, "north": ch_haz}, skip_faces=("down",))
        pb.add_box("front_gusset_w", [0, 3, 0], [1, 12, 1], {"default": st_gus}, skip_faces=("south",))
        pb.add_box("front_gusset_e", [15, 3, 0], [16, 12, 1], {"default": st_gus}, skip_faces=("south",))
        pb.write()

    # --- 3, 4, 5: mast_lower, mast_upper, mast_folded (unchanged from approved Stage 1 A) ---
    st_leg = ("frame", "a_leg", lambda w, h: b.paint_steel(w, h, tone="mid", bolts=True))
    st_br = ("frame", "a_brace", lambda w, h: b.paint_steel(w, h, tone="dark"))
    st_hz = ("frame", "a_hz", lambda w, h: b.paint_steel(w, h, tone="dark", stripes=True))

    pb = b.PartBuilder("a", "mast_lower", atlases, "chassis")
    for name, x0, z0 in (("leg_nw", 0, 0), ("leg_ne", 14, 0), ("leg_sw", 0, 14), ("leg_se", 14, 14)):
        pb.add_box(name, [x0, 12, z0], [x0 + 2, 32, z0 + 2], {"default": st_leg}, skip_faces=("down", "up"))
    pb.add_box("tie_base_s", [2, 12, 14], [14, 14, 16], {"default": st_br}, skip_faces=("west", "east"))
    for y0, tag in ((12, "base"), (21, "mid"), (30, "top")):
        pb.add_box(f"tie_{tag}_n", [2, y0, 0], [14, y0 + 2, 2], {"default": st_br}, skip_faces=("west", "east"))
        pb.add_box(f"tie_{tag}_w", [0, y0, 2], [2, y0 + 2, 14], {"default": st_br}, skip_faces=("north", "south"))
        pb.add_box(f"tie_{tag}_e", [14, y0, 2], [16, y0 + 2, 14], {"default": st_br}, skip_faces=("north", "south"))
    for bay, yc in (("lo", 17.5), ("hi", 26.5)):
        pb.add_box(f"brace_w_{bay}_n", [0, yc - 5, 4.5], [1, yc + 5, 5.5], {"default": st_br},
                   rotation={"origin": [0.5, yc, 5.0], "axis": "x", "angle": 45})
        pb.add_box(f"brace_w_{bay}_s", [0, yc - 5, 10.5], [1, yc + 5, 11.5], {"default": st_br},
                   rotation={"origin": [0.5, yc, 11.0], "axis": "x", "angle": -45})
        pb.add_box(f"brace_e_{bay}_n", [15, yc - 5, 4.5], [16, yc + 5, 5.5], {"default": st_br},
                   rotation={"origin": [15.5, yc, 5.0], "axis": "x", "angle": 45})
        pb.add_box(f"brace_e_{bay}_s", [15, yc - 5, 10.5], [16, yc + 5, 11.5], {"default": st_br},
                   rotation={"origin": [15.5, yc, 11.0], "axis": "x", "angle": -45})
    pb.add_box("brace_n_lo_w", [4.5, 12.5, 0], [5.5, 22.5, 1], {"default": st_br},
               rotation={"origin": [5.0, 17.5, 0.5], "axis": "z", "angle": -45})
    pb.add_box("brace_n_lo_e", [10.5, 12.5, 0], [11.5, 22.5, 1], {"default": st_br},
               rotation={"origin": [11.0, 17.5, 0.5], "axis": "z", "angle": 45})
    pb.write()

    pb = b.PartBuilder("a", "mast_upper", atlases, "chassis")
    for name, x0, z0 in (("uleg_nw", 0, 0), ("uleg_ne", 14, 0), ("uleg_sw", 0, 14), ("uleg_se", 14, 14)):
        pb.add_box(name, [x0, 0, z0], [x0 + 2, 14, z0 + 2], {"default": st_leg}, skip_faces=("down",))
    pb.add_box("utie_n", [2, 8, 0], [14, 10, 2], {"default": st_br}, skip_faces=("west", "east"))
    pb.add_box("utie_s", [2, 8, 14], [14, 10, 16], {"default": st_br}, skip_faces=("west", "east"))
    pb.add_box("utie_w", [0, 8, 2], [2, 10, 14], {"default": st_br}, skip_faces=("north", "south"))
    pb.add_box("utie_e", [14, 8, 2], [16, 10, 14], {"default": st_br}, skip_faces=("north", "south"))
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
    pb.add_box("crown_frame_n", [0, 14, 0], [16, 16, 3], {"default": st_hz, "up": st_leg})
    pb.add_box("crown_frame_s", [0, 14, 13], [16, 16, 16], {"default": st_leg})
    pb.add_box("crown_frame_w", [0, 14, 3], [3, 16, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("crown_frame_e", [13, 14, 3], [16, 16, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("crown_sheave_beam", [3, 14, 6], [13, 16, 10], {"default": ("frame", "a_sheave", lambda w, h: b.paint_steel(w, h, tone="deep"))})
    pb.write()

    pb = b.PartBuilder("a", "mast_folded", atlases, "chassis")
    pb.add_box("fold_hinge_nw", [0, 12, 0], [3, 15, 3], {"default": st_br})
    pb.add_box("fold_hinge_ne", [13, 12, 0], [16, 15, 3], {"default": st_br})
    pb.add_box("fold_hinge_sw", [0, 12, 13], [3, 15, 16], {"default": st_br})
    pb.add_box("fold_hinge_se", [13, 12, 13], [16, 15, 16], {"default": st_br})
    pb.add_box("fold_rail_w", [1, 13, 3], [3, 15, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("fold_rail_e", [13, 13, 3], [15, 15, 13], {"default": st_leg}, skip_faces=("north", "south"))
    pb.add_box("fold_brace_1", [3, 13, 7], [13, 14, 9], {"default": st_br},
               rotation={"origin": [8, 13.5, 8], "axis": "y", "angle": 22.5})
    pb.add_box("fold_crown_cap", [4, 14, 4], [12, 16, 12], {"default": st_hz, "up": st_leg})
    pb.write()

    # --- 6: top_drive (Stage 2 upgrade: adds `#mark` tier indicator ring around motor!) ---
    # Generate 16x16 mark_iron, mark_diamond, mark_iridium with IDENTICAL layout!
    mark_atlases = {}
    for tier in ("iron", "diamond", "iridium"):
        ma = b.Atlas(f"mark_{tier}", 16)
        # 8x2 side strip packed at (0, 0) with exact PartBuilder cache key ("band_8x2", 8, 2)
        ma.put_sprite(paint_mark_strip(8, 2, tier), key=("band_8x2", 8, 2))
        mark_atlases[tier] = ma

    # Expose `mark` key pointing to `mark_iron` by default in atlases dict
    atlases_td = dict(atlases)
    atlases_td["mark"] = mark_atlases["iron"]

    pb = b.PartBuilder("a", "top_drive", atlases_td, "chassis")
    ch_td = ("chassis", "a_td_ch", lambda w, h: b.paint_chassis(w, h, rivets=True))
    # Lower collar (y 0..2)
    pb.add_box("td_lower_collar", [5, 0, 5], [11, 2, 11], {"default": st_br})
    # Lower motor casing (y 2..5)
    pb.add_box("td_motor_lower", [4, 2, 4], [12, 5, 12], {"default": ch_td, "down": st_br}, skip_faces=("up",))
    # Tier indicator collar ring (y 5..7, x/z 4..12) -> ALL 4 sides show `#mark` (8x2 strip) clearly from ground!
    mark_spec = ("mark", "band_8x2", lambda w, h: paint_mark_strip(w, h, "iron"))
    pb.add_box("td_bit_mark_ring", [4, 5, 4], [12, 7, 12], {"default": mark_spec, "up": st_leg}, skip_faces=("down",))
    # Top hoist bail (y 7..8)
    pb.add_box("td_bail_top", [6, 7, 6], [10, 8, 10], {"default": st_hz})
    # Guide shoes engaging truss rails (x 3..4 and 12..13)
    pb.add_box("td_shoe_w", [3, 3, 6], [4, 6, 10], {"default": st_br}, skip_faces=("east",))
    pb.add_box("td_shoe_e", [12, 3, 6], [13, 6, 10], {"default": st_br}, skip_faces=("west",))
    pb.write()

    # --- 7 & 8: chuck & pipe_joint ---
    pb = b.PartBuilder("a", "chuck", atlases, "chassis")
    b.build_chuck(pb, "a")
    pb.write()
    pb = b.PartBuilder("a", "pipe_joint", atlases, "chassis")
    b.build_pipe_joint(pb, "a")
    pb.write()

    # --- 9 (STAGE 2): flywheel (4..12, 3..11, 0..4; spin around z at (8,7,2), r <= 4.0) ---
    pb = b.PartBuilder("a", "flywheel", atlases, "chassis")
    fw_rim = ("mech", "a_fw_rim", lambda w, h: b.paint_steel(w, h, tone="dark", bolts=True))
    fw_spk = ("mech", "a_fw_spk", lambda w, h: b.paint_steel(w, h, tone="mid"))
    fw_hub = ("mech", "a_fw_hub", lambda w, h: b.paint_steel(w, h, chrome=True))
    fw_mark = ("mech", "a_fw_mark", lambda w, h: b.paint_steel(w, h, tone="dark", stripes=True))

    # Central drive shaft hub (x 7..9, y 6..8, z 0..4) -> dist from (8,7) = 1.41 <= 4.0
    pb.add_box("fw_hub", [7, 6, 0], [9, 8, 4], {"default": fw_hub})
    # 4 octagonal rim arcs (max corner dist sqrt(3^2+2^2) = 3.61 <= 4.0, zero overlap!)
    # Top rim has engineering-yellow stripe so rotation is super readable even when folded!
    pb.add_box("fw_rim_top", [6, 9, 1], [10, 10, 3], {"default": fw_rim, "north": fw_mark, "up": fw_mark})
    pb.add_box("fw_rim_bot", [6, 4, 1], [10, 5, 3], {"default": fw_rim})
    pb.add_box("fw_rim_west", [5, 5, 1], [6, 9, 3], {"default": fw_rim})
    pb.add_box("fw_rim_east", [10, 5, 1], [11, 9, 3], {"default": fw_rim})
    # 4 inner spokes connecting hub to rim (recessed slightly at z 1..3 for depth)
    pb.add_box("fw_spoke_top", [7, 8, 1], [9, 9, 3], {"default": fw_spk}, skip_faces=("up", "down"))
    pb.add_box("fw_spoke_bot", [7, 5, 1], [9, 6, 3], {"default": fw_spk}, skip_faces=("up", "down"))
    pb.add_box("fw_spoke_west", [6, 6, 1], [7, 8, 3], {"default": fw_spk}, skip_faces=("west", "east"))
    pb.add_box("fw_spoke_east", [9, 6, 1], [10, 8, 3], {"default": fw_spk}, skip_faces=("west", "east"))
    pb.write()

    # --- 10 (STAGE 2): laser_head (3..13, 0..8, 3..13; replaces top_drive at y+24) ---
    pb = b.PartBuilder("a", "laser_head", atlases, "chassis")
    ch_lh = ("chassis", "a_lh_ch", lambda w, h: b.paint_chassis(w, h, rivets=True, vent=True))
    lh_lens = ("mech", "a_lh_lens", lambda w, h: paint_laser_lens(w, h))
    lh_dk = ("mech", "a_lh_dk", lambda w, h: b.paint_steel(w, h, tone="deep"))
    lh_ch = ("mech", "a_lh_chr", lambda w, h: b.paint_steel(w, h, chrome=True))

    # Main capacitor body (x 4..12, y 3..7, z 4..12)
    pb.add_box("lh_capacitor_body", [4, 3, 4], [12, 7, 12], {"default": ch_lh, "up": st_leg, "down": lh_dk})
    # Top power coupler bail (y 7..8)
    pb.add_box("lh_power_coupler", [6, 7, 6], [10, 8, 10], {"default": st_hz})
    # Guide shoes matching Variant A truss rails (x 3..4 and 12..13)
    pb.add_box("lh_shoe_w", [3, 4, 6], [4, 7, 10], {"default": st_br}, skip_faces=("east",))
    pb.add_box("lh_shoe_e", [12, 4, 6], [13, 7, 10], {"default": st_br}, skip_faces=("west",))
    # Focusing magnetic coil ring (y 1..3, x/z 5..11)
    pb.add_box("lh_focus_coil", [5, 1, 5], [11, 3, 11], {"default": lh_dk, "north": st_hz, "south": st_hz}, skip_faces=("up",))
    # Side cooling fins / emitter rails (y 1..3, x 4..5 / 11..12)
    pb.add_box("lh_fin_w", [4, 1, 7], [5, 3, 9], {"default": lh_ch}, skip_faces=("east", "up"))
    pb.add_box("lh_fin_e", [11, 1, 7], [12, 3, 9], {"default": lh_ch}, skip_faces=("west", "up"))
    # Downward laser aperture nozzle & amber focusing lens (y 0..1, x/z 6..10)
    pb.add_box("lh_emitter_nozzle", [6, 0, 6], [10, 1, 10], {"default": lh_dk, "down": lh_lens}, skip_faces=("up",))
    pb.write()

    # --- 11 (STAGE 2): bit (1..15, 0..12, 1..15; spin around y at (8,6,8), r <= 7.0; uses `#bit`!) ---
    bit_atlases = {}
    for tier in ("iron", "diamond", "iridium"):
        ba = b.Atlas(f"bit_{tier}", 32)
        ba.img = paint_bit_atlas(tier)
        bit_atlases[tier] = ba

    # Build bit model with explicit 1:1 UVs into the 4 fixed regions of the 32x32 bit_<tier>.png!
    # 32x32 -> 1 pixel = 0.5 UV units!
    def uv32(px, py, w, h):
        return [px * 0.5, py * 0.5, (px + w) * 0.5, (py + h) * 0.5]

    bit_elements = []

    def add_bit_box(name, fr, to, region_xy, skip=()):
        rx, ry = region_xy
        faces = {}
        for f in b.ALL_FACES:
            if f in skip:
                continue
            w, h = b.face_dims(f, fr, to)
            if w <= 0 or h <= 0:
                continue
            faces[f] = {"uv": uv32(rx, ry, w, h), "texture": "#bit"}
        bit_elements.append({"name": name, "from": list(fr), "to": list(to), "faces": faces})

    # 1. Top threaded shank connecting to 4x4 pipe_joint (x/z 6..10, y 9..12; r=2.83)
    add_bit_box("bit_shank", [6, 9, 6], [10, 12, 10], (0, 16))
    # 2. Upper fluted cutter crown (x/z 4..12, y 6..9; r=5.66 <= 7)
    add_bit_box("bit_crown_upper", [4, 6, 4], [12, 9, 12], (0, 0))
    # 3. 4 heavy outer rock-reamer blades (extend to 2..14; corner (9,2) -> dist sqrt(1+36)=6.08 <= 7!)
    add_bit_box("bit_blade_n", [7, 5, 2], [9, 9, 4], (16, 0), skip=("south",))
    add_bit_box("bit_blade_s", [7, 5, 12], [9, 9, 14], (16, 0), skip=("north",))
    add_bit_box("bit_blade_w", [2, 5, 7], [4, 9, 9], (16, 0), skip=("east",))
    add_bit_box("bit_blade_e", [12, 5, 7], [14, 9, 9], (16, 0), skip=("west",))
    # 4. Mid tapered cutter body (x/z 5..11, y 3..6; r=4.24 <= 7)
    add_bit_box("bit_crown_mid", [5, 3, 5], [11, 6, 11], (0, 0), skip=("up",))
    # 5. 4 mid cutting spurs (extend to 4..12 on N/S/W/E; r=4.12 <= 7)
    add_bit_box("bit_spur_n", [7, 3, 4], [9, 5, 5], (16, 0), skip=("south",))
    add_bit_box("bit_spur_s", [7, 3, 11], [9, 5, 12], (16, 0), skip=("north",))
    add_bit_box("bit_spur_w", [4, 3, 7], [5, 5, 9], (16, 0), skip=("east",))
    add_bit_box("bit_spur_e", [11, 3, 7], [12, 5, 9], (16, 0), skip=("west",))
    # 6. Lower pilot cone (x/z 6..10, y 1..3; r=2.83)
    add_bit_box("bit_pilot_cone", [6, 1, 6], [10, 3, 10], (16, 16), skip=("up",))
    # 7. Hardened center point (x/z 7..9, y 0..1; r=1.41)
    add_bit_box("bit_pilot_tip", [7, 0, 7], [9, 1, 9], (16, 16), skip=("up",))

    # Write bit.json and bit.bbmodel using PartBuilder wrapper
    atlases_bit = {"bit": bit_atlases["iron"], "chassis": atlases["chassis"]}
    pb_bit = b.PartBuilder("a", "bit", atlases_bit, "chassis")
    pb_bit.elements = bit_elements
    pb_bit.used_atlases = {"bit", "chassis"}
    pb_bit.write()

    # Save ALL textures for Variant A (4 base + 3 bit_* + 3 mark_*)
    tdir = os.path.join(b.MN1_DIR, "a", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)
    for ma in mark_atlases.values():
        ma.save(tdir)
    for ba in bit_atlases.values():
        ba.save(tdir)

    print("Built MN1 Stage-2 for Variant A (11 parts + 10 textures).")


# =============================================================================
# Supplementary Stage-2 Parts Preview Sheet (laser_head, flywheel, 3 bits, 3 marks)
# =============================================================================
def render_stage2_parts_sheet():
    """Render crisp 3/4 previews of flywheel, laser_head, 3 bit tiers, and 3 top_drive mark tiers."""
    def render_part_quads(part_name, tex_override=None):
        model = m.load("a", part_name)
        out = []
        for e, textures in m.elements(model):
            tex_map = dict(textures)
            if tex_override:
                tex_map.update(tex_override)
            a_pt, b_pt = e["from"], e["to"]
            ends = (a_pt, b_pt)
            for face, data in e.get("faces", {}).items():
                ref = m.resolve(data.get("texture", ""), tex_map)
                im = Image.open(m.texture_path("a", ref)).convert("RGBA")
                uv = data.get("uv") or m.default_uv(face, a_pt, b_pt)
                tl, tr, br, bl = [[ends[k][i] for i, k in enumerate(c)] for c in m.FACES[face]]
                size = m.face_size(face, a_pt, b_pt)
                cols, rows = max(1, round(size[0])), max(1, round(size[1]))
                if 0 in size:
                    continue
                normal = [x - y for x, y in zip(m.rotate(m.NORMALS[face], {**(e.get("rotation") or {}), "origin": [0, 0, 0], "rescale": False}), (0, 0, 0))]

                def point(s, t):
                    p = [(tl[i] * (1 - s) + tr[i] * s) * (1 - t) + (bl[i] * (1 - s) + br[i] * s) * t for i in range(3)]
                    return list(m.rotate(p, e.get("rotation")))

                for j in range(rows):
                    for i in range(cols):
                        s, t = (i + 0.5) / cols, (j + 0.5) / rows
                        px = min(im.width - 1, max(0, int((uv[0] + (uv[2] - uv[0]) * s) * im.width / 16)))
                        py = min(im.height - 1, max(0, int((uv[1] + (uv[3] - uv[1]) * t) * im.height / 16)))
                        colour = im.getpixel((px, py))
                        if colour[3] == 0:
                            continue
                        k = pv.SHADE[face]
                        out.append(([point(x / cols, y / rows) for x, y in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))],
                                    tuple(int(c * k) for c in colour[:3]) + (colour[3],), normal))
        return out

    panels = [
        ("flywheel (front 3/4)", "flywheel", None, 35, 25, 11, 6),
        ("laser_head (front 3/4)", "laser_head", None, 35, 25, 11, 4),
        ("laser_head (bottom 3/4)", "laser_head", None, 35, -30, 11, 4),
        ("top_drive + mark_iron", "top_drive", {"mark": f"{b.TEX_PREFIX}mark_iron"}, 35, 25, 11, 4),
        ("top_drive + mark_diamond", "top_drive", {"mark": f"{b.TEX_PREFIX}mark_diamond"}, 35, 25, 11, 4),
        ("top_drive + mark_iridium", "top_drive", {"mark": f"{b.TEX_PREFIX}mark_iridium"}, 35, 25, 11, 4),
        ("bit (bit_iron)", "bit", {"bit": f"{b.TEX_PREFIX}bit_iron"}, 35, 20, 10, 6),
        ("bit (bit_diamond)", "bit", {"bit": f"{b.TEX_PREFIX}bit_diamond"}, 35, 20, 10, 6),
        ("bit (bit_iridium)", "bit", {"bit": f"{b.TEX_PREFIX}bit_iridium"}, 35, 20, 10, 6),
    ]

    cols_n, rows_n = 3, 3
    cw, ch = 260, 260
    sheet = Image.new("RGB", (cw * cols_n, ch * rows_n), (94, 104, 112))
    for idx, (label, part_name, ov, yaw, pitch, scale, y_mid) in enumerate(panels):
        r, c = idx // cols_n, idx % cols_n
        cell = Image.new("RGBA", (cw, ch), (94, 104, 112, 255))
        cx, cy = cw // 2, ch // 2 + int(y_mid * scale * 0.65)
        faces = render_part_quads(part_name, ov)
        shown = []
        for pts, colour, normal in faces:
            n = pv.view([normal[0] + 8, normal[1], normal[2] + 8], yaw, pitch)
            if n[2] > -1e-6:
                continue
            seen = [pv.view(p, yaw, pitch) for p in pts]
            shown.append((sum(p[2] for p in seen) / 4, seen, colour))
        draw = ImageDraw.Draw(cell)
        for _, seen, colour in sorted(shown, key=lambda f: -f[0]):
            draw.polygon([(cx + p[0] * scale, cy - p[1] * scale) for p in seen], fill=colour)
        draw.text((8, 8), label, fill=(242, 245, 248, 255))
        draw.rectangle([0, 0, cw - 1, ch - 1], outline=(120, 130, 138, 255))
        sheet.paste(cell.convert("RGB"), (c * cw, r * ch))

    out_path = os.path.join(m.ROOT, "docs", "art", "previews", "MN1-a-stage2-parts.png")
    sheet.save(out_path)
    print(os.path.relpath(out_path, m.ROOT))


if __name__ == "__main__":
    build_variant_a_stage2()
    render_stage2_parts_sheet()
