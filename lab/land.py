#!/usr/bin/env python3
"""Ground for the laboratory pictures, painted here. It never goes into the mod."""
import os, random
from PIL import Image
O = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'web', 'land')
def pic(name, seed, f):
    r = random.Random(seed); im = Image.new('RGBA', (32, 32)); p = im.load()
    for y in range(16):
        for x in range(16):
            c = f(x, y, r)
            for k in range(4): p[2 * x + k % 2, 2 * y + k // 2] = c + (255,)
    if name == 'sea': im.putalpha(176)
    im.save(os.path.join(O, name + '.png'))
def tone(c, r, n): v = r.choice((-n, -n // 2, 0, 0, n // 2, n)); return tuple(max(0, min(255, a + v)) for a in c)
pic('grass', 1, lambda x, y, r: tone((104, 146, 66), r, 14)); pic('dirt', 2, lambda x, y, r: tone((128, 92, 64), r, 16)); edge = random.Random(5); deep = [edge.choice((2, 3, 3, 4)) for _ in range(16)]
pic('grass_side', 3, lambda x, y, r: tone((104, 146, 66), r, 12) if y < deep[x] else tone((128, 92, 64), r, 16)); pic('stone', 4, lambda x, y, r: tone((126, 126, 127), r, 10)); pic('leaves', 6, lambda x, y, r: tone((62, 104, 40), r, 22)); pic('log', 7, lambda x, y, r: tone((98, 77, 48) if x % 4 else (74, 57, 36), r, 8)); pic('cloth', 8, lambda x, y, r: tone((58, 92, 148), r, 6)); pic('skin', 9, lambda x, y, r: tone((196, 148, 116), r, 5))
pic('sand', 10, lambda x, y, r: tone((219, 207, 163), r, 8)); pic('sea', 11, lambda x, y, r: tone((44, 84, 196) if (x + 3 * (y // 3)) % 9 > 2 else (62, 104, 214), r, 6))
