#!/usr/bin/env python3
"""
MN2 Stage-2 Builder for Selected Variant B (双叉):
  - Touches ONLY Variant B (docs/art/mn2/b/ and docs/art/previews/MN2-b.png).
  - Leaves Variant A, Variant C, and B's cradle/lights parts completely untouched.
  - Adds the 3 rotating 16-segment rings:
      * ring_outer  (z thickness = 1.6, z in 7.2..8.8, bright brushed light-alloy)
      * ring_middle (z thickness = 1.4, z in 7.3..8.7, mid machined gunmetal steel)
      * ring_inner  (z thickness = 1.2, z in 7.4..8.6, deep titanium-slate steel)
    No cyan lines, no glow on rings; flat front/back faces; uniform thickness per ring.
  - Redesigns B's exposed 8x8 front panel (x 4..12, y 3..11 on chassis_core north face)
    with non-glowing machined dark-steel structure, and moves panel lamps into 3 separate
    `_glow` elements protruding at z=1..2 with ONLY outward (`north`) faces glowing on body_on.
  - Also runs a strict coplanar face overlap check on all modified/added models.
"""

import json
import math
import os
import sys
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mn2_build as b
import mn2_common as m

PAL = b.PAL


# =============================================================================
# Redesigned Front Panel & Separate Lamp Painters (for Variant B body/body_on)
# =============================================================================
def paint_b_front_panel_backing(w: int, h: int):
    """
    Non-glowing machined dark-steel backing for chassis_core north face (16x9).
    Exposed window is cols 4..11 (x 4..12), rows 0..7 (y 3..11):
      - Crisp recessed outer bezel border on col 4, col 11, row 0, row 7
      - Machined vertical ribs at col 6 and col 9 separating the two sensor slots & central waveguide
      - Recessed dark optical track behind the central beam & tiny industrial fastener dots
      - Zero cyan flood, zero glow.
    """
    im = Image.new("RGBA", (w, h), PAL["dk4"])
    px = im.load()
    # Clean dark steel base across full 16x9
    for y in range(h):
        for x in range(w):
            px[x, y] = PAL["dk3"] if (y == 0 or x == 0) else PAL["dk4"]

    # Exposed 8x8 window: x in 4..11, y in 0..7
    for y in range(0, 8):
        for x in range(4, 12):
            if y == 0:
                px[x, y] = PAL["dk5"]  # Top shadow recess lip under deck_north
            elif y == 7:
                px[x, y] = PAL["dk2"]  # Bottom machined rail above front_sill
            elif x == 4:
                px[x, y] = PAL["dk5"] if y % 2 == 0 else PAL["dk3"]  # Left recessed slot rib
            elif x == 11:
                px[x, y] = PAL["dk2"] if y % 2 == 0 else PAL["dk3"]  # Right recessed slot rib
            elif x in (6, 9):
                # Machined vertical divider ribs between sensor columns and central waveguide
                px[x, y] = PAL["stl3"] if y in (1, 6) else PAL["dk1"] if y % 2 == 0 else PAL["dk3"]
            elif x in (7, 8):
                # Central recessed optical waveguide channel (dark machined ribs)
                px[x, y] = PAL["dk5"] if y % 2 == 1 else PAL["dk4"]
            else:
                # Sensor column backing (x=5, x=10)
                px[x, y] = PAL["dk5"]
    # Subtle micro-rivets on top/bottom exposed frame corners
    for rx, ry in ((4, 0), (11, 0), (4, 7), (11, 7)):
        px[rx, ry] = PAL["stl2"]
    return im


def paint_panel_sensor_bar(w: int, h: int, lit: bool):
    """1x6 vertical sensor column face (segmented optical diodes, restrained cyan when lit)."""
    im = Image.new("RGBA", (w, h), PAL["dk4"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            # Segmented 3-node sensor column (rows 0, 2, 4 bright; rows 1, 3, 5 dimmer bezel/gap)
            if lit:
                if y in (1, 3, 4):
                    px[x, y] = PAL["cy1"] if y == 1 else PAL["cy2"]
                else:
                    px[x, y] = PAL["cy4"]
            else:
                px[x, y] = PAL["off1"] if y in (1, 3, 4) else PAL["dk4"]
    return im


def paint_panel_beam_bar(w: int, h: int, lit: bool):
    """2x6 central optical waveguide emitter face (focused core slit + machined frame)."""
    im = Image.new("RGBA", (w, h), PAL["dk4"])
    px = im.load()
    for y in range(h):
        for x in range(w):
            if y in (0, h - 1):
                px[x, y] = PAL["cy3"] if lit else PAL["off2"]
            elif y in (2, 3):
                px[x, y] = PAL["cy1"] if lit else PAL["off1"]
            else:
                px[x, y] = PAL["cy2"] if lit else PAL["off2"]
    return im


def rebuild_variant_b_body():
    """Rebuild ONLY b/body and b/body_on (keeping chassis/chassis_on atlases clean & self-contained)."""
    # Preserve existing frame.png and lights.png untouched; only rewrite chassis.png & chassis_on.png
    # Note: b/cradle_lower, b/cradle_upper, b/cradle_folded reference `chassis` for their `b_ch_arm` louver sprite!
    # Wait: check if cradle_lower / cradle_folded use `chassis`!
    # YES! In mn2_build.py, build_variant_b() packed `b_ch_arm` into `chassis.png`!
    # So we MUST inspect existing b/cradle_lower, b/cradle_folded UVs or avoid changing existing pixels in chassis.png!
    # Better yet: load the EXISTING b/textures/chassis.png as our base for `chassis` and pack new body sprites
    # into a dedicated `body_b.png` & `body_b_on.png` (64x64) so `chassis.png` is 100% UNTOUCHED (zero diff on cradle_lower/folded)!
    atlases = {
        "body_b": b.Atlas("body_b", 64),
        "body_b_on": b.Atlas("body_b_on", 64),
    }

    for part, lit in (("body", False), ("body_on", True)):
        ck = "body_b_on" if lit else "body_b"
        pb = b.PartBuilder("b", part, atlases, ck)

        ch_std = (ck, "b_ch_std", lambda w, h: b.paint_chassis(w, h, rivets=True))
        ch_south = (ck, "b_sock_s", lambda w, h: b.paint_chassis_socket(w, h, 8.0, 3.5))
        ch_west = (ck, "b_sock_w", lambda w, h: b.paint_chassis_socket(w, h, 6.0, 3.5))
        ch_east = (ck, "b_sock_e", lambda w, h: b.paint_chassis_socket(w, h, 8.0, 3.5))
        dk_base = (ck, "b_dk_base", lambda w, h: b.paint_steel(w, h, tone="dark"))
        st_ring = (ck, "b_st_ring", lambda w, h: b.paint_steel(w, h, tone="mid"))
        panel_bk = (ck, "b_panel_bk", lambda w, h: paint_b_front_panel_backing(w, h))
        cyan_lp = (ck, f"b_cy_lp_{int(lit)}", lambda w, h: b.paint_cyan_lamp(w, h, lit=lit))
        lens_top = (ck, f"b_lens_{int(lit)}", lambda w, h: b.paint_lens_core(w, h, lit=lit))
        sens_lp = (ck, f"b_sens_{int(lit)}", lambda w, h: paint_panel_sensor_bar(w, h, lit=lit))
        beam_lp = (ck, f"b_beam_{int(lit)}", lambda w, h: paint_panel_beam_bar(w, h, lit=lit))

        glow_n = ("north",) if lit else ()
        glow_u = ("up",) if lit else ()

        # 1. Base plinth (unchanged)
        pb.add_box("base_plinth", [0, 0, 0], [16, 2, 16], {"default": dk_base}, skip_faces=("up",))

        # 2. Main chassis core — NO GLOW on north face! Backing & frame never glow!
        pb.add_box(
            "chassis_core", [0, 2, 2], [16, 11, 16],
            {
                "north": panel_bk,
                "south": ch_south,
                "west": ch_west,
                "east": ch_east,
                "up": st_ring,
                "down": dk_base,
            },
            glow_faces=(),
        )

        # 3. Upper perimeter deck framing central focusing lens (unchanged)
        pb.add_box("deck_north", [0, 11, 1], [16, 12, 5], {"default": ch_std, "south": dk_base}, skip_faces=("down",))
        pb.add_box("deck_south", [0, 11, 11], [16, 12, 16], {"default": ch_std, "north": dk_base}, skip_faces=("down",))
        pb.add_box("deck_west", [0, 11, 5], [5, 12, 11], {"default": ch_std, "east": dk_base}, skip_faces=("north", "south", "down"))
        pb.add_box("deck_east", [11, 11, 5], [16, 12, 11], {"default": ch_std, "west": dk_base}, skip_faces=("north", "south", "down"))

        # 4. Central optical focusing lens (unchanged)
        pb.add_box(
            "focus_lens_glow", [5, 11, 5], [11, 12, 11],
            {"default": dk_base, "up": lens_top},
            glow_faces=glow_u,
            skip_faces=("north", "south", "west", "east", "down"),
        )

        # 5. Stepped front cheeks & sill (unchanged)
        pb.add_box("front_cheek_w", [0, 2, 1], [4, 11, 2], {"default": ch_std, "east": dk_base}, skip_faces=("south", "down", "up"))
        pb.add_box("front_cheek_e", [12, 2, 1], [16, 11, 2], {"default": ch_std, "west": dk_base}, skip_faces=("south", "down", "up"))
        pb.add_box("front_sill", [4, 2, 1], [12, 3, 2], {"default": dk_base}, skip_faces=("south", "west", "east", "down"))

        # 6. Front cheek status strips (unchanged, z=0..1, north glow only)
        pb.add_box("front_lamp_w_glow", [1, 4, 0], [3, 9, 1], {"default": dk_base, "north": cyan_lp}, glow_faces=glow_n, skip_faces=("south",))
        pb.add_box("front_lamp_e_glow", [13, 4, 0], [15, 9, 1], {"default": dk_base, "north": cyan_lp}, glow_faces=glow_n, skip_faces=("south",))

        # 7. NEW: Separate protruding front-panel lamp elements (z=1..2, inside exposed x 4..12, y 3..11)
        #    Zero overlap with panel (south face skipped), cheeks (x 0..4 / 12..16), sill (y 2..3), or deck (y 11..12)!
        #    Only the outward `north` face glows on body_on!
        pb.add_box(
            "panel_sensor_w_glow", [5, 4, 1], [6, 10, 2],
            {"default": dk_base, "north": sens_lp},
            glow_faces=glow_n,
            skip_faces=("south",),
        )
        pb.add_box(
            "panel_sensor_e_glow", [10, 4, 1], [11, 10, 2],
            {"default": dk_base, "north": sens_lp},
            glow_faces=glow_n,
            skip_faces=("south",),
        )
        pb.add_box(
            "panel_beam_glow", [7, 4, 1], [9, 10, 2],
            {"default": dk_base, "north": beam_lp},
            glow_faces=glow_n,
            skip_faces=("south",),
        )

        pb.write()

    tdir = os.path.join(b.MN2_DIR, "b", "textures")
    for atlas in atlases.values():
        atlas.save(tdir)


# =============================================================================
# Three 16-Segment Rotating Rings (ring_outer, ring_middle, ring_inner)
#   - Distinct metallic lightness values (bright alloy / mid gunmetal / deep slate)
#   - Crisp edge contrast for both day and night visibility
#   - ZERO cyan lines, ZERO glow
#   - Flat front/back Z faces, uniform Z thickness per ring, ZERO face overlap
# =============================================================================
def paint_ring_metallic(w: int, h: int, style: str, face_role: str):
    """
    3 metallic palettes matching Variant B's industrial frame (no cyan, no pure black):
      - outer:  bright brushed light-alloy (#F1F1F1 / #DFDFDF / #AEAEAE) with dark edge rim (#676767)
      - middle: mid machined gunmetal      (#A4A4A4 / #838383 / #616464) with bright edge rim (#D0D0D0)
      - inner:  deep titanium-slate        (#676767 / #4B4D4D / #3F4141) with crisp light rim (#AEAEAE)
    """
    if style == "outer":
        c_hi, c_mid, c_sh, c_rim = PAL["hi1"], PAL["mid2"], PAL["seam"], PAL["dk1"]
    elif style == "middle":
        c_hi, c_mid, c_sh, c_rim = PAL["mid3"], PAL["stl2"], PAL["dk2"], PAL["hi1"]
    else:
        c_hi, c_mid, c_sh, c_rim = PAL["stl1"], PAL["dk3"], PAL["dk4"], PAL["seam"]

    im = Image.new("RGBA", (w, h), c_mid)
    px = im.load()
    for y in range(h):
        for x in range(w):
            if face_role == "flat":
                # Front/back Z faces: crisp high-contrast outer/inner edges for day & night readability
                if x == 0 or y == 0:
                    px[x, y] = c_hi
                elif x == w - 1 or y == h - 1:
                    px[x, y] = c_rim if style == "outer" else c_sh
                else:
                    px[x, y] = c_mid
            else:
                # Radial outer/inner edge faces
                if y == 0 or x == 0:
                    px[x, y] = c_hi
                elif y == h - 1 or x == w - 1:
                    px[x, y] = c_sh
                else:
                    px[x, y] = c_mid
    return im


def build_ring_part(part_name: str, style: str, radius_mid: float,
                    radial_t: float, chord_l: float, z_thick: float,
                    atlases: dict):
    """
    Builds a 16-segment hexadecagon ring centered at (8, 8, 8) in the XY plane.
    Uses only Minecraft-legal Z rotations (-45, -22.5, 0, 22.5, 45) by swapping
    horizontal/vertical box orientation for 67.5/90/112.5-degree segments.
    """
    pb = b.PartBuilder("b", part_name, atlases, "rings")
    z0 = round(8.0 - z_thick * 0.5, 4)
    z1 = round(8.0 + z_thick * 0.5, 4)

    flat_sp = ("rings", f"{style}_flat", lambda w, h: paint_ring_metallic(w, h, style, "flat"))
    edge_sp = ("rings", f"{style}_edge", lambda w, h: paint_ring_metallic(w, h, style, "edge"))
    painters = {
        "north": flat_sp,
        "south": flat_sp,
        "west": edge_sp,
        "east": edge_sp,
        "up": edge_sp,
        "down": edge_sp,
    }

    for k in range(16):
        deg = k * 22.5
        rad = math.radians(deg)
        cx = round(8.0 + radius_mid * math.cos(rad), 4)
        cy = round(8.0 + radius_mid * math.sin(rad), 4)

        # Map each 22.5-deg sector to (dx, dy, angle_z) using only {0, +-22.5, +-45}
        mod180 = deg % 180.0
        if abs(mod180 - 0.0) < 1e-3:
            dx, dy, ang = radial_t, chord_l, 0
        elif abs(mod180 - 22.5) < 1e-3:
            dx, dy, ang = radial_t, chord_l, 22.5
        elif abs(mod180 - 45.0) < 1e-3:
            dx, dy, ang = radial_t, chord_l, 45
        elif abs(mod180 - 67.5) < 1e-3:
            dx, dy, ang = chord_l, radial_t, -22.5
        elif abs(mod180 - 90.0) < 1e-3:
            dx, dy, ang = chord_l, radial_t, 0
        elif abs(mod180 - 112.5) < 1e-3:
            dx, dy, ang = chord_l, radial_t, 22.5
        elif abs(mod180 - 135.0) < 1e-3:
            dx, dy, ang = radial_t, chord_l, -45
        else:  # 157.5
            dx, dy, ang = radial_t, chord_l, -22.5

        fr = [round(cx - dx * 0.5, 4), round(cy - dy * 0.5, 4), z0]
        to = [round(cx + dx * 0.5, 4), round(cy + dy * 0.5, 4), z1]
        rot = {"origin": [cx, cy, 8.0], "axis": "z", "angle": ang} if ang != 0 else None

        # Keep ALL 6 faces (rings rotate in every direction) and ZERO glow!
        pb.add_box(f"{part_name}_seg_{k:02d}", fr, to, painters, rotation=rot, glow_faces=())

    pb.write()


def build_variant_b_rings():
    atlases = {"rings": b.Atlas("rings", 64)}
    # Exact inner-chord lengths so adjacent segments meet cleanly at inner vertices with ZERO Z-face overlap!
    #   ring_outer  (8.3..9.6): R=8.85, T=1.0 -> r_near=8.35, L=3.32, z_thick=1.6 (7.2..8.8) -> r_far=9.53 <= 9.6
    #   ring_middle (6.9..8.2): R=7.45, T=1.0 -> r_near=6.95, L=2.76, z_thick=1.4 (7.3..8.7) -> r_far=8.10 <= 8.2
    #   ring_inner  (5.5..6.8): R=6.05, T=1.0 -> r_near=5.55, L=2.20, z_thick=1.2 (7.4..8.6) -> r_far=6.67 <= 6.8
    build_ring_part("ring_outer", "outer", radius_mid=8.85, radial_t=1.02, chord_l=3.32, z_thick=1.6, atlases=atlases)
    build_ring_part("ring_middle", "middle", radius_mid=7.45, radial_t=1.02, chord_l=2.76, z_thick=1.4, atlases=atlases)
    build_ring_part("ring_inner", "inner", radius_mid=6.05, radial_t=1.02, chord_l=2.20, z_thick=1.2, atlases=atlases)
    atlases["rings"].save(os.path.join(b.MN2_DIR, "b", "textures"))


# =============================================================================
# Strict Coplanar Face Overlap Check (for axis-aligned faces on body & rings)
# =============================================================================
def check_coplanar_overlaps(variant: str, parts):
    eps = 1e-4
    overlaps = []
    for part in parts:
        model = m.load(variant, part)
        els = model.get("elements", [])
        # Collect unrotated faces by (face_dir, plane_coord)
        planes = {}
        for e in els:
            if (e.get("rotation") or {}).get("angle"):
                continue
            fr, to = e["from"], e["to"]
            for f in e.get("faces", {}):
                if f == "north":
                    key, rect = (f, round(fr[2], 4)), (fr[0], fr[1], to[0], to[1])
                elif f == "south":
                    key, rect = (f, round(to[2], 4)), (fr[0], fr[1], to[0], to[1])
                elif f == "west":
                    key, rect = (f, round(fr[0], 4)), (fr[2], fr[1], to[2], to[1])
                elif f == "east":
                    key, rect = (f, round(to[0], 4)), (fr[2], fr[1], to[2], to[1])
                elif f == "down":
                    key, rect = (f, round(fr[1], 4)), (fr[0], fr[2], to[0], to[2])
                else:
                    key, rect = (f, round(to[1], 4)), (fr[0], fr[2], to[0], to[2])
                planes.setdefault(key, []).append((e["name"], rect))
        for (f, coord), items in planes.items():
            for i in range(len(items)):
                n1, (a0, b0, a1, b1) = items[i]
                for j in range(i + 1, len(items)):
                    n2, (c0, d0, c1, d1) = items[j]
                    if min(a1, c1) - max(a0, c0) > eps and min(b1, d1) - max(b0, d0) > eps:
                        overlaps.append(f"{variant}/{part}: {n1} & {n2} coplanar overlap on {f}={coord}")
    return overlaps


def main():
    rebuild_variant_b_body()
    build_variant_b_rings()
    ov = check_coplanar_overlaps("b", ["body", "body_on", "ring_outer", "ring_middle", "ring_inner"])
    print("Built MN2 Stage-2 for Variant B (body/body_on panel+lamps + 3 rings).")
    print(f"Coplanar overlap check: {'PASS (0 overlaps)' if not ov else ov}")
    if ov:
        sys.exit(1)


if __name__ == "__main__":
    main()
