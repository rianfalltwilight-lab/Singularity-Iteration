"""usage: ARGENT_BASE=<tree> shot.py <out.png>: three machines from the front and from behind, and a wall of them."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from PIL import Image
import assets as A, raster as R, show, sheet
B = ['producer/block_powder_elc', 'generator/block_thermal_generator', 'wiring/block_mfsu']
S, BG = 330, (112, 128, 146)
from PIL import ImageDraw, ImageFont
F = ImageFont.truetype('/System/Library/Fonts/STHeiti Medium.ttc', 24)
W = 760
out = Image.new('RGB', (S * 6 + W, S + 44), BG)
ImageDraw.Draw(out).text((22, 10), sys.argv[2], fill=(255, 255, 255), font=F)
x = 0
for b in B:
    off, on = sheet.off_on(b)
    w = on or off
    for view in ((-32, 28), (148, 28)):
        im = show.image(b, w, view, S, show.frame_of(b, w), scale=S / 1.75, tick=7)
        out.paste(im, (x, 40), im); x += S
line = {}
rows = [[0, 0, 1, 1, 0], [2, 2, 2, 0, 1], [2, 2, 2, 1, 0]]
for j, r in enumerate(reversed(rows)):
    for i, k in enumerate(r):
        want = {**(sheet.off_on(B[k])[0] or {}), 'facing': 'north'}
        if k == 2: want.update({'north': 'false', 'south': 'false', 'east': str(i < 2).lower(), 'west': str(i > 0).lower(), 'up': str(j < 1).lower(), 'down': str(j > 0).lower()})
        line[(i, j, 0)] = (B[k], want)
v = R.View(W, S, -30, 20, 80, center=(2.5, 1.62, .5))
im = Image.fromarray(v.draw(R.scene(line)).out())
out.paste(im, (x, 40), im)
out.save(sys.argv[1])
