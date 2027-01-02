#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Paints every block texture of ATLAS, 32 x 32 each. All of it is drawn here; nothing is taken from elsewhere.
A module is a field and a rim: the rim is only drawn at open edges, so a wall becomes one surface (engine/geom/Skin.java).
Silver closes, graphite carries, copper conducts, gold looks at heat, amber marks the edge of what moves. Nothing else has a colour."""
import os, random
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/si_atlas/textures/block')
S = 32
def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) if isinstance(h, str) else tuple(h[:3])
def add(c, d): return tuple(max(0, min(255, int(round(v + d)))) for v in rgb(c))
def mix(a, b, t): return tuple(int(x + (y - x) * t) for x, y in zip(rgb(a), rgb(b)))
class Pic:
    def __init__(s, w=S, h=S, c='808080', seed=1): s.w, s.h, s.r = w, h, random.Random(seed); s.im = Image.new('RGBA', (w, h), rgb(c) + (255,)); s.p = s.im.load()
    def dot(s, x, y, c, a=255):
        if 0 <= x < s.w and 0 <= y < s.h: s.p[x, y] = rgb(c) + (a,)
    def box(s, x0, y0, x1, y1, c, a=255):
        for y in range(max(0, y0), min(s.h, y1 + 1)):
            for x in range(max(0, x0), min(s.w, x1 + 1)): s.p[x, y] = rgb(c) + (a,)
        return s
    def edge(s, x0, y0, x1, y1, lit, dark=None): dark = dark or lit; return s.box(x0, y1, x1, y1, dark).box(x1, y0, x1, y1, dark).box(x0, y0, x1 - 1, y0, lit).box(x0, y0, x0, y1 - 1, lit)
    def metal(s, x0, y0, x1, y1, c, grain=3, bevel=True, up=14, down=-30):
        """Rolled sheet: short runs of slightly different tone, and light on the upper and left edge."""
        for y in range(y0, y1 + 1):
            x, v = x0, 0
            while x <= x1:
                n, v = s.r.randrange(5, 14), s.r.choice((-1, 0, 0, 1)) * grain
                for k in range(x, min(x1 + 1, x + n)): s.dot(k, y, add(c, v))
                x += n
        if bevel: s.edge(x0, y0, x1, y1, add(c, up), add(c, down))
        return s
    def well(s, x0, y0, x1, y1, c): s.box(x0, y0, x1, y1, c); return s.edge(x0, y0, x1, y1, add(c, -14), add(c, 26))
    def bolt(s, x, y, c): return s.box(x, y, x + 1, y + 1, add(c, -46)).box(x, y, x, y, add(c, 22))
    def noise(s, n):
        for y in range(s.h):
            for x in range(s.w): c = s.p[x, y]; s.p[x, y] = add(c, s.r.randint(-n, n)) + (c[3],)
        return s
    def save(s, name): s.im.save(os.path.join(OUT, name + '.png')); return s
    def split(s, name, n):
        for i in range(n * n): s.im.crop((S * (i % n), S * (i // n), S * (i % n) + S, S * (i // n) + S)).save(os.path.join(OUT, f'{name}_{i}.png'))
SILVER, GRAPH, DEEP, STEEL, COPPER, GOLD, AMBER, CYAN = 'e4e8eb', '3a4149', '171a1e', 'a7b0b8', 'c9733f', 'bd9449', 'f0b030', '5fd0ee'
def rims():
    for name, tones in (('rim_hull', ('fafbfc', 'dde2e6', 'b3bbc3')), ('rim_hull_lo', ('8b949d', 'c8ced4', 'eef1f3')), ('rim_dark', ('77818b', '59626c', '4b535c', '454d56', '3a4149', '23272c')), ('rim_dark_lo', ('1b1f23', '2e343a', '3a4149', '434b54', '4b535c', '5c656f'))):
        p = Pic(c=tones[-1], seed=2)
        for x in range(32): p.box(x, 0, x, 31, tones[min(x, len(tones) - 1)])
        p.save(name)
    Pic(c='98a1aa').save('seam'); Pic(c='f8fafb').save('seam_hi'); Pic(c='4a525b').save('joint')
    Pic(c='a2abb4').box(0, 0, 15, 15, 'fbfcfd').save('rivet')
def hull():
    p = Pic(64, 64, SILVER, 3).metal(0, 0, 63, 63, SILVER, 2, False); p.split('hull', 2)
    p = Pic(c=SILVER, seed=4).metal(0, 0, 31, 31, SILVER, 2, False).edge(4, 6, 27, 25, 'a9b2ba', 'f6f8f9').edge(5, 7, 26, 24, 'f6f8f9', 'b9c1c8')
    for x in (7, 23):
        for y in (9, 21): p.bolt(x, y, SILVER)
    p.box(13, 14, 18, 17, '59626c').box(13, 14, 18, 14, '30363d').save('hull_hatch')
    p = Pic(c=SILVER, seed=5).metal(0, 0, 31, 31, SILVER, 2, False).well(4, 7, 27, 24, '2a2f35')
    for y in range(9, 24, 3): p.box(6, y, 25, y, 'c3cad0').box(6, y + 1, 25, y + 1, '6b747e')
    p.save('hull_grille')
def frame():
    p = Pic(c=GRAPH, seed=7).metal(0, 0, 31, 31, '30363d', 2, False)
    p.box(11, 5, 20, 26, DEEP).edge(10, 4, 21, 27, '22272c', '4b545e').box(9, 5, 9, 26, '262b30').box(22, 5, 22, 26, '4b545e').box(11, 15, 20, 16, '3a4149').box(11, 15, 20, 15, '4b545e')
    p.save('frame_web')
    p = Pic(c=GRAPH, seed=8).metal(0, 0, 31, 31, '434b54', 3, False).edge(5, 5, 26, 26, '59636e', '22272c').well(12, 12, 19, 19, '23282d').box(14, 14, 17, 17, '6b7580').box(14, 14, 16, 14, '98a2ac')
    for x in (7, 23):
        for y in (7, 23): p.bolt(x, y, '4b545e')
    p.save('frame_node')
    p = Pic(c=GRAPH, seed=9).metal(0, 0, 31, 31, '3d454d', 3, False).edge(7, 7, 24, 24, '4f5963', '24292e').save('frame_plate')
def base():
    p = Pic(64, 64, '8b949c', 10).metal(0, 0, 63, 63, '89929a', 2, False)
    for j in range(8):
        for i in range(8):
            x, y = i * 8 + 1, j * 8 + 1
            for k in range(5): a, b = (x + k, y + k) if (i + j) % 2 else (x + 5 - k, y + k); p.dot(a, b, 'aeb7be'); p.dot(a, b + 1, '656e77')
    p.split('base', 2)
    p = Pic(c='a3a6a6', seed=11).noise(5)
    for _ in range(26): x, y = p.r.randrange(32), p.r.randrange(32); p.box(x, y, x + p.r.randrange(3), y, add('a3a6a6', p.r.choice((-13, -8, 9))))
    p.box(0, 31, 31, 31, '7c8081').box(0, 20, 31, 20, '8c9091').box(0, 21, 31, 21, 'b2b5b5').save('base_side')
def glass():
    p = Pic(c='000000', seed=12)
    for y in range(32):
        for x in range(32): k = (x + y) % 32; p.p[x, y] = rgb('41586a' if 9 < k < 13 or k == 15 else '2c3f4e') + (118 if 9 < k < 13 or k == 15 else 104,)
    p.save('window')
    p = Pic(c='fff6e0', seed=13).box(0, 0, 31, 31, 'fff4da')
    for k in range(0, 32, 8): p.box(k, 0, k, 31, 'ffe9bd').box(0, k, 31, k, 'ffe9bd')
    p.save('lamp')
def socket(p, cx, cy, r):
    """A square shaft in a square bearing, stepped corners: {r} is half its width."""
    def oct(k, c, cut):
        for y in range(-k, k):
            for x in range(-k, k):
                if (abs(x + .5) + abs(y + .5)) < 2 * k - cut: p.dot(cx + x, cy + y, c)
    oct(r, '20252a', r * .55); oct(r - 1, '8d97a1', r * .55); oct(r - 2, '707a84', r * .5); oct(int(r * .72), '262b30', r * .35); oct(int(r * .72) - 1, '1a1e22', r * .35)
    k = max(3, int(r * .42)); p.metal(cx - k, cy - k, cx + k - 1, cy + k - 1, 'b3bcc4', 3); q = max(1, k // 2); p.box(cx - q, cy - q, cx + q - 1, cy + q - 1, '3a4149').box(cx - q, cy - q, cx + q - 1, cy - q, '1f2429')
def drive():
    p = Pic(c='30363d', seed=20).metal(0, 0, 31, 31, '343b42', 2, False); socket(p, 16, 16, 11)
    for x, y in ((5, 5), (25, 5), (5, 25), (25, 25)): p.bolt(x, y, '59636e')
    p.box(15, 3, 16, 4, AMBER).box(15, 27, 16, 28, AMBER).box(3, 15, 4, 16, AMBER).box(27, 15, 28, 16, AMBER).save('drive')
    p = Pic(c='30363d', seed=21).metal(0, 0, 31, 31, '3d454d', 2, False)
    for x in (6, 14, 22): p.well(x, 7, x + 4, 24, '1b1f24').box(x + 1, 14, x + 3, 17, '7b858f')
    p.save('drive_side')
    for n, name in ((2, 'drive2'), (3, 'drive3')):
        w = 32 * n; p = Pic(w, w, '30363d', 22 + n).metal(0, 0, w - 1, w - 1, '343b42', 2, False); c = w // 2; socket(p, c, c, int(w * .42))
        for i in range(4): # jaws that hold the ring
            for s in (-1, 1):
                t = int(w * .17) * s
                for k in range(3, 9): a, b = c + t, k; x, y = ((a, b), (w - 1 - b, a), (w - 1 - a, w - 1 - b), (b, w - 1 - a))[i]; (p.box(x - 2, y, x + 2, y, 'a7b0b8' if k < 8 else '59636e') if i % 2 == 0 else p.box(x, y - 2, x, y + 2, 'a7b0b8' if k < 8 else '59636e'))
            a, b = c, 4; x, y = ((a, b), (w - 1 - b, a), (w - 1 - a, w - 1 - b), (b, w - 1 - a))[i]; p.box(x - 1, y - 1, x, y, AMBER)
        for x in (5, w - 7):
            for y in (5, w - 7): p.bolt(x, y, '59636e').edge(x - 2, y - 2, x + 3, y + 3, '4b545e', '23282d')
        p.split(name, n)
def coil():
    def strand(p, k, o, vertical=True):
        for i, c in enumerate(('e9a271', 'd27c46', 'b9663a', '7c4326')): p.box(k + i, o, k + i, 31, c)
    p = Pic(c='7c4326', seed=30)
    for k in range(0, 32, 4): strand(p, k, 0)
    p.noise(3).save('coil'); q = Pic(c='30363d', seed=31); q.im.paste(p.im); q.p = q.im.load(); q.metal(0, 9, 31, 22, '59636e', 3).box(0, 8, 31, 8, '5b3119').bolt(4, 15, '77818b').bolt(26, 15, '77818b').box(13, 13, 18, 18, '30363d').save('coil_clamp')
    p = Pic(c='7c4326', seed=32)
    for k in range(0, 32, 4):
        for i, c in enumerate(('e9a271', 'd27c46', 'b9663a', '7c4326')): p.box(k + i, k + i, 31, k + i, c).box(k + i, k + i, k + i, 31, c)
    p.noise(3).save('coil_turn')
    p = Pic(c='30363d', seed=33).metal(0, 0, 31, 31, '3d454d', 2, False)
    for k in range(3, 14, 3): p.edge(k, k, 31 - k, 31 - k, 'e0935e', '9a552f').edge(k + 1, k + 1, 30 - k, 30 - k, 'b9663a', '7c4326')
    p.box(15, 15, 16, 16, DEEP).save('coil_node')
def others():
    p = Pic(c=DEEP, seed=40)
    for x in range(0, 32, 8): p.box(x + 1, 0, x + 1, 31, 'c4ccd3').box(x + 2, 0, x + 4, 31, '98a2ab').box(x + 5, 0, x + 5, 31, '59636e')
    p.box(0, 15, 31, 16, '59636e').box(0, 14, 31, 14, '77818b').noise(2).save('radiator')
    p = Pic(64, 64, '4a3918', 41)
    for j in range(4):
        for i in range(4): x, y = i * 16, j * 16; p.metal(x, y, x + 15, y + 15, GOLD if (i + j) % 2 else 'b0883f', 4, True, 26, -48).edge(x + 4, y + 4, x + 11, y + 11, '94702f', 'd9b468')
    p.split('capture', 2)
    for n, name in ((1, 'emitter'), (3, 'emitter3')):
        w = 32 * n; p = Pic(w, w, '30363d', 42 + n).metal(0, 0, w - 1, w - 1, '343b42', 2, False); k = 3 * n
        for c, t in (('a7b0b8', n), ('1b1f24', n), (COPPER, n + 1), ('1b1f24', n), ('59636e', n)):
            for _ in range(t): p.edge(k, k, w - 1 - k, w - 1 - k, c, add(c, -36)); k += 1
        p.box(k, k, w - 1 - k, w - 1 - k, '0d2029'); m = (w - 2 * k) // 4; p.box(k + m, k + m, w - 1 - k - m, w - 1 - k - m, '1a5264').box(k + m + 1, k + m + 1, w - 2 - k - m, w - 2 - k - m, '3a9fbd').box(k + m + 1, k + m + 1, k + m + n, k + m + n, 'd5f6ff')
        p.save(name) if n == 1 else p.split(name, n)
    p = Pic(c='30363d', seed=46).metal(0, 0, 31, 31, '3d454d', 2, False).box(0, 12, 31, 19, COPPER).box(0, 12, 31, 12, 'e9a271').box(0, 19, 31, 19, '7c4326').box(0, 15, 31, 16, '8a4d2b').save('emitter_side')
    p = Pic(c='9fc0da', seed=47)
    for y in range(32):
        for x in range(32): d = x + 31 - y; p.dot(x, y, 'e6f3fc' if 26 <= d < 33 or 37 <= d < 39 else mix('5b95cb', 'a9d2f0', d / 62))
    p.box(15, 0, 16, 31, '59636e').box(0, 15, 31, 16, '59636e').save('mirror')
    for y in range(32):
        for x in range(32): d = x + 31 - y; p.dot(x, y, 'e6f3fc' if 26 <= d < 33 or 37 <= d < 39 else mix('5b95cb', 'a9d2f0', d / 62))
    p.edge(0, 0, 31, 31, 'eef5fa', '59636e').save('mirror_face')
    p = Pic(c=SILVER, seed=48).metal(0, 0, 31, 31, SILVER, 2, True).box(0, 9, 31, 9, '98a1aa').box(0, 10, 31, 10, 'f8fafb').box(0, 20, 31, 20, '98a1aa').box(0, 21, 31, 21, 'f8fafb')
    for y in (4, 14, 25): p.box(3, y, 5, y + 1, '59636e').box(26, y, 28, y + 1, '59636e')
    p.save('mirror_side')
    p = Pic(64, 64, '4b4f58', 49)
    for j in range(4):
        for i in range(2): x = i * 32 + (16 if j % 2 else 0); [p.metal(a, j * 16, a + 31, j * 16 + 15, '5d626d', 3, True, 20, -28) for a in (x, x - 64)]
    p.split('mass', 2)
    p = Pic(c='1f2429', seed=53).metal(0, 0, 31, 31, '2a2f35', 2, False)
    for y in (8, 22): p.box(0, y, 31, y + 1, '3d454d').box(0, y + 2, 31, y + 2, DEEP)
    for x in range(4, 30, 6): p.box(x, 11, x + 2, 21, '22272c')
    p.save('piston')
    p = Pic(c=SILVER, seed=54).metal(0, 0, 31, 31, SILVER, 2, False)
    for y in range(9, 22, 4): p.box(8, y, 23, y + 1, '30363d').box(8, y + 2, 23, y + 2, 'f8fafb')
    p.save('piston_side')
    def front(name, seed, f): p = Pic(c='1b1f24', seed=seed).metal(0, 0, 31, 31, '23282d', 1, False); f(p); p.save(name)
    def control(p):
        for y, w, c in ((7, 13, '8fe0b0'), (9, 9, '4aa9c6'), (11, 16, '4aa9c6'), (13, 7, '8fe0b0')): p.box(7, y, 6 + w, y, c)
        for i, h in enumerate((3, 5, 4, 7, 6, 8)): p.box(7 + 3 * i, 25 - h, 8 + 3 * i, 25, AMBER if i == 5 else '4aa9c6')
        p.box(6, 16, 25, 16, '3a4149')
    front('control', 50, control)
    def power(p):
        for k, c in ((6, COPPER), (7, 'e9a271'), (8, '7c4326')): p.edge(k, k, 31 - k, 31 - k, c)
        p.metal(11, 11, 20, 20, COPPER, 3, True, 40, -50).box(15, 11, 16, 20, '7c4326').box(11, 15, 20, 16, '7c4326')
    front('power', 51, power)
    front('port', 52, lambda p: p.metal(7, 7, 24, 24, STEEL, 3).well(10, 10, 21, 21, '14171b').box(11, 15, 20, 16, '59636e').box(15, 11, 16, 20, '59636e'))
def machine():
    Pic(c=STEEL, seed=60).metal(0, 0, 31, 31, STEEL, 4, True, 26, -34).save('steel'); Pic(c='59636e', seed=61).metal(0, 0, 31, 31, '59636e', 3, True, 18, -24).save('steel_dark'); Pic(c=GRAPH, seed=62).metal(0, 0, 31, 31, '363d45', 2, True, 16, -16).save('graphite')
    Pic(c=SILVER, seed=63).metal(0, 0, 31, 31, SILVER, 2, True, 12, -40).save('silver'); Pic(c=AMBER, seed=64).metal(0, 0, 31, 31, AMBER, 4, True, 18, -50).save('amber'); Pic(c=COPPER, seed=65).metal(0, 0, 31, 31, COPPER, 5, True, 34, -46).save('copper')
    p = Pic(c='c5cdd4', seed=66)
    for x in range(32): p.box(x, 0, x, 31, mix('e8edf1', '8b959e', x / 31))
    p.noise(2).box(0, 0, 1, 31, 'f8fafb').save('blade')
    p = Pic(c='22262b', seed=67).metal(0, 0, 31, 31, '24292e', 2, False)
    for y in range(3, 32, 8): p.box(0, y, 31, y, '3a4149')
    p.save('belt'); Pic(c='ffffff').save('light'); Pic(c=GOLD, seed=68).metal(0, 0, 31, 31, GOLD, 5, True, 30, -60).save('gold'); Pic(c='2a2f35', seed=69).metal(0, 0, 31, 31, '262b30', 2, False).save('dark')
    p = Pic(c='a3a6a6', seed=70)
    for y in range(0, 32, 4): p.box(0, y, 31, y, 'f4f0e6').box(0, y + 1, 31, y + 2, 'e2dccf').box(0, y + 3, 31, y + 3, 'a59d8e')
    p.save('ceramic')
    p = Pic(c='b0b8bf', seed=71).metal(0, 0, 31, 31, 'b9c1c8', 3, True, 30, -50).edge(3, 3, 28, 28, '8b949d', 'dfe4e8').box(13, 0, 18, 31, '59636e').box(14, 13, 17, 18, AMBER).save('crate')
def water():
    """Deep water from above: long waves that meet themselves at every edge, three tones and a few bright crests."""
    import math
    p = Pic(c='2f6f9e', seed=80)
    for y in range(32):
        for x in range(32):
            u, v = 2 * math.pi * x / 32, 2 * math.pi * y / 32; h = math.sin(2 * v + 1.3 * math.sin(u)) + 0.6 * math.sin(u - 3 * v + 0.8 * math.sin(2 * u)) + 0.35 * math.sin(3 * u + 2 * v)
            p.dot(x, y, '5b9fc6' if h > 1.45 else '3d80ad' if h > 0.55 else '316f9c' if h > -0.6 else '285f8a')
    p.noise(1).save('water')
    # foam: white, with a breath of blue and soft lumps
    p = Pic(c='e6eff3', seed=81)
    for i in range(30): x, y = p.r.randrange(32), p.r.randrange(32); p.box(x, y, x + 1 + p.r.randrange(4), y + p.r.randrange(3), p.r.choice(('f6fafb', 'd9e7ed', 'f0f6f8', 'c9dde6')))
    p.noise(1).save('foam')
if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for f in (rims, hull, frame, base, glass, drive, coil, others, machine, water): f()
    print(len([f for f in os.listdir(OUT) if f.endswith('.png')]), 'textures')
