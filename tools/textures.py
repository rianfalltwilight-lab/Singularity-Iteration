#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Paints the block textures of ATLAS, 32 x 32 each. Everything here is drawn by this file; nothing is taken from elsewhere.
Silver is the riveted hull of Singularity Iteration (white 241), graphite is what carries, colour stands only for a medium or for something that moves."""
import os, random, sys
from PIL import Image
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/si_atlas/textures/block')
S = 32
def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
def add(c, d): return tuple(max(0, min(255, int(v + d))) for v in c)
def mix(a, b, t): return tuple(int(x + (y - x) * t) for x, y in zip(a, b))
class Pic:
    def __init__(s, w=S, h=S, c='808080', seed=1): s.w, s.h, s.r = w, h, random.Random(seed); s.im = Image.new('RGBA', (w, h), rgb(c) + (255,)); s.p = s.im.load()
    def box(s, x0, y0, x1, y1, c, a=255):
        c = rgb(c) if isinstance(c, str) else c
        for y in range(max(0, y0), min(s.h, y1 + 1)):
            for x in range(max(0, x0), min(s.w, x1 + 1)): s.p[x, y] = c + (a,)
        return s
    def edge(s, x0, y0, x1, y1, c): return s.box(x0, y0, x1, y0, c).box(x0, y1, x1, y1, c).box(x0, y0, x0, y1, c).box(x1, y0, x1, y1, c)
    def plate(s, x0, y0, x1, y1, c, up=10, down=-26, grain=4, brushed=True):
        """A plate of metal: light from above, a bright upper edge, a dark lower one, and the run of the rolling."""
        c = rgb(c) if isinstance(c, str) else c; n = y1 - y0 or 1
        for y in range(y0, y1 + 1):
            row = s.r.uniform(-grain, grain) if brushed else 0
            for x in range(x0, x1 + 1):
                if (x - x0) % 7 == 0: row = s.r.uniform(-grain, grain) if brushed else 0
                s.p[x % s.w, y % s.h] = add(c, 5 - 9 * (y - y0) / n + row) + (255,)
        s.box(x0, y0, x1, y0, add(c, up)).box(x0, y0, x0, y1, add(c, up // 2)).box(x0, y1, x1, y1, add(c, down)).box(x1, y0, x1, y1, add(c, down * 2 // 3)); return s
    def grain(s, n):
        for y in range(s.h):
            for x in range(s.w): c = s.p[x, y]; s.p[x, y] = add(c[:3], s.r.uniform(-n, n)) + (c[3],)
        return s
    def rivet(s, x, y, c): c = rgb(c) if isinstance(c, str) else c; return s.box(x, y, x + 1, y + 1, add(c, -34)).box(x, y, x, y, add(c, 12))
    def save(s, name): s.im.save(os.path.join(OUT, name + '.png')); return s
    def quarters(s, name):
        for i in range(4): s.im.crop((S * (i % 2), S * (i // 2), S * (i % 2) + S, S * (i // 2) + S)).save(os.path.join(OUT, f'{name}_{i}.png'))
SILVER, DARK, SEAM, COPPER, STEEL, AMBER, CYAN = 'e9ecef', '2b3036', '8d959e', 'd07a46', 'a9b2bb', 'f2b632', '66e0ff'
def main():
    os.makedirs(OUT, exist_ok=True)
    p = Pic(64, 64, SEAM, 3); p.plate(1, 1, 62, 62, SILVER); p.edge(5, 5, 58, 58, 'd3d8dd')
    for x in (8, 54):
        for y in (8, 54): p.rivet(x, y, SILVER)
    for x in (30, ): p.rivet(x, 8, SILVER).rivet(x, 54, SILVER)
    p.quarters('hull')
    p = Pic(64, 64, '15181c', 4); p.plate(1, 1, 62, 30, DARK, 14, -14, 3).plate(1, 33, 30, 62, DARK, 14, -14, 3).plate(33, 33, 62, 62, DARK, 14, -14, 3)
    for x, y in ((4, 4), (58, 4), (4, 26), (58, 26), (4, 36), (58, 58), (4, 58), (58, 36)): p.rivet(x, y, '444b54')
    p.quarters('graphite')
    p = Pic(64, 64, '9da1a3', 5); p.grain(7)
    for _ in range(90): x, y = p.r.randrange(64), p.r.randrange(64); p.box(x, y, x + p.r.randrange(2), y, add(rgb('9da1a3'), p.r.choice((-16, -10, 10))))
    p.box(0, 0, 63, 0, 'b6babb').box(0, 63, 63, 63, '7d8183').box(63, 0, 63, 63, '84888a').box(0, 0, 0, 63, 'b0b4b5'); p.box(14, 14, 15, 15, '74787a').box(48, 48, 49, 49, '74787a').box(48, 14, 49, 15, '74787a').box(14, 48, 15, 49, '74787a'); p.quarters('concrete')
    p = Pic(64, 64, '59616a', 6); p.plate(0, 0, 63, 63, '6b747d', 12, -22, 2)
    for y in range(8):
        for x in range(8):
            a, b = x * 8 + 2, y * 8 + 2
            for k in range(4): q = (a + k, b + k) if (x + y) % 2 else (a + 3 - k, b + k); p.box(q[0], q[1], q[0], q[1], '97a1aa'); p.box(q[0], q[1] + 1, q[0], q[1] + 1, '4b535b')
    p.quarters('deck')
    p = Pic(c='1d2126', seed=7); p.plate(0, 0, 7, 31, '3a4149', 16, -10, 3).plate(24, 0, 31, 31, '3a4149', 16, -10, 3).box(8, 0, 23, 31, '20252a').box(8, 0, 9, 31, '14171b').box(22, 0, 23, 31, '2c3238')
    for y in (5, 21): p.rivet(3, y, '4f5862').rivet(27, y, '4f5862'); p.box(13, y - 1, 18, y + 4, '14171b').box(13, y + 5, 18, y + 5, '343b42')
    p.save('beam_side'); p = Pic(c='2a2f35', seed=8); p.plate(0, 0, 31, 31, '363d45', 16, -16, 3).edge(6, 6, 25, 25, '1a1e22').box(7, 7, 24, 24, '2c3238').rivet(2, 2, '4f5862').rivet(28, 2, '4f5862').rivet(2, 28, '4f5862').rivet(28, 28, '4f5862').save('beam_end')
    p = Pic(c='7a3f22', seed=9)
    for y in range(0, 32, 4): p.box(0, y, 31, y, 'f0a878').box(0, y + 1, 31, y + 2, COPPER).box(0, y + 3, 31, y + 3, '8a4828')
    p.grain(5); p.box(0, 0, 1, 31, '33383f').box(30, 0, 31, 31, '33383f').box(15, 0, 16, 31, '3a4047').save('coil_side')
    p = Pic(c='2a2f35', seed=10); p.plate(0, 0, 31, 31, '363d45', 16, -16, 3)
    for k in range(4, 13, 2): p.edge(k, k, 31 - k, 31 - k, COPPER if k % 4 == 0 else '8a4828')
    p.box(13, 13, 18, 18, '1a1e22').save('coil_end')
    p = Pic(c=SILVER, seed=11); p.plate(0, 0, 31, 31, 'd9dee2', 8, -20, 3).box(0, 0, 31, 3, 'aab2ba').box(0, 4, 31, 4, '79828a').box(0, 28, 31, 31, 'aab2ba').box(0, 27, 31, 27, 'eef1f3').box(4, 5, 7, 26, 'f4f6f8').box(24, 5, 27, 26, 'b9c0c7').save('pipe_side')
    p = Pic(c='aab2ba', seed=12); p.plate(0, 0, 31, 31, 'aab2ba').edge(6, 6, 25, 25, '79828a').box(7, 7, 24, 24, '3a4149')
    for x in (4, 26):
        for y in (4, 26): p.rivet(x, y, 'c4ccd3')
    p.save('pipe_end')
    p = Pic(c='4a525b', seed=13); p.plate(0, 0, 31, 31, '4f5862', 20, -18, 5).save('fin_side'); p.save('fin_end')
    p = Pic(c=SEAM, seed=14); p.plate(0, 0, 31, 31, SILVER).box(3, 3, 28, 28, '1b1f24')
    for y in range(4, 28, 4): p.box(4, y, 27, y + 1, 'c9cfd5').box(4, y + 2, 27, y + 2, '7c858e')
    p.save('vent')
    p = Pic(c='000000', seed=15); p.box(0, 0, 31, 31, '4d6678', 96).edge(0, 0, 31, 31, '39414a').edge(1, 1, 30, 30, '242a30')
    for k in range(5): p.box(5 + k, 11 - k, 5 + k, 11 - k, 'dfeaf0', 170).box(6 + k, 12 - k, 6 + k, 12 - k, 'dfeaf0', 130).box(22 + k, 27 - k, 22 + k, 27 - k, 'dfeaf0', 110)
    p.save('glass')
    p = Pic(c='fff8e6', seed=16); p.edge(0, 0, 31, 31, '59616a').edge(1, 1, 30, 30, 'aab2ba').edge(2, 2, 29, 29, 'ffeec0').box(15, 3, 16, 28, 'fffdf4').save('lamp')
    p = Pic(c=AMBER, seed=17)
    for y in range(32):
        for x in range(32):
            if (x + y) % 16 < 8: p.p[x, y] = rgb('23272c') + (255,)
    p.grain(4).box(0, 0, 31, 0, '59616a').box(0, 31, 31, 31, '14171b').save('stripe')
    p = Pic(64, 64, '8d959e', 18)
    for j in range(4):
        for i in range(4):
            a, b = i * 16, j * 16; p.box(a + 1, b + 1, a + 14, b + 14, '14264a').box(a + 1, b + 1, a + 14, b + 4, '1b3260')
            for k in (4, 8, 12): p.box(a + k, b + 1, a + k, b + 14, '2c4a80')
            p.box(a + 1, b + 7, a + 14, b + 7, '6f86ad')
    p.quarters('cell')
    p = Pic(64, 64, '6e4f1c', 19)
    for j in range(4):
        for i in range(4): p.plate(i * 16, j * 16, i * 16 + 15, j * 16 + 15, 'd9a944', 26, -44, 6)
    p.quarters('gold')
    p = Pic(c='1a1e22', seed=20)
    for x in range(0, 32, 4): p.box(x, 0, x, 31, '59616a').box(x + 1, 0, x + 2, 31, '3d454d').box(x + 3, 0, x + 3, 31, '171a1e')
    p.grain(4).box(0, 0, 31, 1, '6b747d').box(0, 30, 31, 31, '30363d').save('tubes_side'); p = Pic(c='30363d', seed=21); p.plate(0, 0, 31, 31, '3a4149', 16, -16, 3)
    for y in range(4, 30, 6):
        for x in range(4, 30, 6): p.box(x, y, x + 2, y + 2, '14171b')
    p.save('tubes_end')
    p = Pic(c=DARK, seed=22); p.plate(0, 0, 31, 31, '363d45', 16, -16, 3)
    for k, c in ((3, '79828a'), (4, 'aab2ba'), (6, '1a1e22'), (7, COPPER), (8, COPPER), (10, '1a1e22')): p.edge(k, k, 31 - k, 31 - k, c)
    p.box(11, 11, 20, 20, '0c2430').box(12, 12, 19, 19, '1c5a70').box(13, 13, 18, 18, '3fb4d6').box(14, 14, 15, 15, 'd8f8ff').save('lens')
    p = Pic(c=SEAM, seed=23); p.plate(0, 0, 31, 31, SILVER).edge(3, 3, 28, 28, 'd3d8dd')
    for x in (5, 25):
        for y in (5, 25): p.rivet(x, y, SILVER)
    p.save('hull_case')
    p = Pic(c='000000', seed=24); p.box(0, 0, 31, 31, '000000', 0)
    for k in range(0, 32, 8): p.box(k, 0, k + 1, 31, '59616a').box(0, k, 31, k + 1, '6b747d')
    for k in range(4, 32, 8): p.box(k, 0, k, 31, '3d454d')
    p.edge(0, 0, 31, 31, '79828a').save('grate')
    p = Pic(c='e8e2d6', seed=25)
    for y in range(0, 32, 4): p.box(0, y, 31, y, 'f8f4ea').box(0, y + 3, 31, y + 3, 'aaa294')
    p.box(0, 0, 8, 31, 'f2ede2').grain(2).save('insulator')
    p = Pic(c='2b3036', seed=26); p.plate(0, 0, 31, 31, 'c9cfd5').edge(0, 0, 31, 31, '3a4149').edge(1, 1, 30, 30, '59616a').box(2, 14, 29, 17, '3a4149').box(13, 12, 18, 19, AMBER).box(14, 13, 17, 18, '23272c').save('crate')
    def machine(name, seed, paint): p = Pic(c=SEAM, seed=seed); p.plate(0, 0, 31, 31, SILVER).edge(4, 4, 27, 27, '59616a').box(5, 5, 26, 26, '14171b'); paint(p); p.save(name)
    def core(p):
        for k in (7, 11): p.edge(k, k, 31 - k, 31 - k, '2c6b7d' if k == 7 else '3fb4d6')
        p.box(14, 14, 17, 17, 'd8f8ff').box(15, 5, 16, 10, '2c6b7d').box(15, 21, 16, 26, '2c6b7d').box(5, 15, 10, 16, '2c6b7d').box(21, 15, 26, 16, '2c6b7d')
    machine('core', 30, core)
    machine('console', 31, lambda p: [p.box(7, y, 7 + w, y, c) for y, w, c in ((8, 12, '7fe7a8'), (10, 8, '3fb4d6'), (12, 15, '3fb4d6'), (14, 6, '7fe7a8'))] + [p.box(7 + 3 * i, 25 - h, 8 + 3 * i, 25, '3fb4d6' if i % 3 else AMBER) for i, h in enumerate((3, 5, 4, 7, 6, 8))])
    def plug(ins):
        def f(p):
            p.edge(7, 7, 24, 24, COPPER).edge(8, 8, 23, 23, '8a4828')
            for k in range(5): y = 12 + k if ins else 19 - k; p.box(15 - k if not ins else 11 + k, y, 16 + k if not ins else 20 - k, y, AMBER)
        return f
    machine('output', 32, plug(False)); machine('input', 33, plug(True))
    machine('fluid', 34, lambda p: p.edge(8, 8, 23, 23, '79828a').edge(9, 9, 22, 22, 'aab2ba').box(10, 10, 21, 21, '10202c').box(10, 15, 21, 21, '2f7fd0').box(10, 15, 21, 15, '86c4ff'))
    machine('hatch', 35, lambda p: p.plate(7, 7, 24, 24, 'aab2ba').box(7, 15, 24, 16, '1a1e22').box(13, 11, 18, 13, '23272c').box(13, 18, 18, 20, '23272c'))
    # for parts that move
    p = Pic(c=STEEL, seed=40); p.plate(0, 0, 31, 31, STEEL, 22, -26, 7).save('steel'); p = Pic(c=AMBER, seed=41); p.plate(0, 0, 31, 31, AMBER, 20, -50, 4).save('amber'); p = Pic(c='1c1f23', seed=42); p.plate(0, 0, 31, 31, '22262b', 10, -8, 3)
    for y in range(3, 32, 8): p.box(0, y, 31, y, '33393f')
    p.save('belt')
    p = Pic(c='a8c4dc', seed=43)
    for y in range(32):
        for x in range(32): p.p[x, y] = mix(rgb('7fa6c8'), rgb('e4f0f8'), ((x + 31 - y) % 64) / 63) + (255,)
    p.edge(0, 0, 31, 31, '79828a').save('mirror')
    p = Pic(c='ffffff', seed=44); p.save('light'); p = Pic(c='c9ccd0', seed=45)
    for y in range(0, 32, 8):
        for x in range(0, 32, 8): v = p.r.randrange(190, 256); p.box(x, y, x + 7, y + 7, (v, v, v))
    p.save('plasma')
    # a sheet for the eye, and for the laboratory: every picture in one
    names = sorted(f[:-4] for f in os.listdir(OUT) if f.endswith('.png')); print(len(names), 'textures')
if __name__ == '__main__': main()
