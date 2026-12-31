"""Three machines in the language of the molecular transformer: plain porcelain volumes, gaps, a core that shows. One texel per pixel."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import math
import numpy as np
from PIL import Image, ImageDraw, ImageFont
import raster as R, show, sheet, kit
from palette import rgb
# the colours of the molecular transformer, measured from its textures
WT, W, M, MT_, ML, DK, IN = 'f1f1f1', 'd0d0d0', '818b90', 'a5afb3', 'b6bfc1', '464648', '2a2a2c'
CH, CC, END, LIT, CY, CB, CD = 'beae98', 'cebfa9', 'a69e90', '72dade', '2aded3', '02d1f3', '3d5a60'
T = {}


def flat(c, a=255):
    k = f'{c}/{a}'
    if k not in T:
        T[k] = np.zeros((16, 16, 4), np.uint8); T[k][:] = (*rgb('#' + c), a)
    return k


def pic(name, base, spots):
    T[name] = T[flat(base)].copy()
    for (x0, y0, x1, y1), c in spots: T[name][y0:y1, x0:x1] = (*rgb('#' + c), 255)
    return name


def box(f, t, side, up=None, down=None, glow=0, rot=None, **own):
    faces = {}
    for d in kit.FACES:
        c = own.get(d, up if d == 'up' and up else down if d == 'down' and down else side)
        if c: faces[d] = {'texture': c if c in T else flat(c)}
    e = {'from': list(f), 'to': list(t), 'faces': faces}
    if rot: e['rotation'] = {'axis': rot[0], 'angle': rot[1], 'origin': list(rot[2])}
    return e, glow


def china(f, t, up=WT, **k): return box(f, t, W, up, **k)
def metal(f, t, up=MT_, **k): return box(f, t, M, up, **k)


def glass(f, t):
    if 'glass' not in T:
        T['glass'] = T[flat('70828b', 89)].copy()
        T['glass'][:, :] = (0x70, 0x82, 0x8b, 80)
        for i in range(3): T['glass'][5 - i, 4 + i] = (0xd7, 0xe1, 0xde, 116)
    return box(f, t, 'glass', up='', down='')


def quads(parts):
    out = []
    for e, glow in parts:
        qs = R.element_quads([e], {}, pick=lambda ref: T[ref])
        for q in qs: q.glow = glow
        out += qs
    return out


def cog(x, y, z0, z1, r, turn):
    """A toothed roller seen from its end: two square bars, an eighth of a turn apart."""
    out = []
    for k in (0, 45):
        a = (turn + k + 45) % 90 - 45
        out.append(((x - r, y - r, z0), (x + r, y + r, z1), a))
    qs = []
    for f, t, a in out:
        for q in R.element_quads([box(f, t, M, M, M, north=MT_ if a == out[0][2] else ML, south=MT_)[0]], {}, pick=lambda ref: T[ref]):
            m = R.axis_rot('z', a); o = np.array([x, y, 0]) / 16
            qs.append(R.Quad((q.p - o) @ m.T + o, q.uv, q.tex, m @ q.n))
    axle = quads([box((x - .8, y - .8, z0 - .3), (x + .8, y + .8, z1 + .3), DK)])
    return qs + axle


def macerator(run=True, t=0.0):
    e = LIT if run else END
    pl = pic(f'macL{run}', WT, [((2, 2, 3, 14), CH), ((2, 2, 3, 3), CC), ((2, 13, 3, 14), CC), ((3, 2, 4, 3), CH), ((3, 13, 4, 14), CH), ((4, 2, 5, 3), e), ((4, 13, 5, 14), e)])
    pr = pic(f'macR{run}', WT, [((13, 2, 14, 14), CH), ((13, 2, 14, 3), CC), ((13, 13, 14, 14), CC), ((12, 2, 13, 3), CH), ((12, 13, 13, 14), CH), ((11, 2, 12, 3), e), ((11, 13, 12, 14), e)])
    solid = [china((0, 0, 0), (7, 3, 16)), china((9, 0, 0), (16, 3, 16)), metal((4, 0, 3), (12, 3.5, 13), DK),
             china((0, 9, 0), (7, 12, 16)), china((9, 9, 0), (16, 12, 16)), china((0, 12, 0), (5, 16, 16), pl, down=''), china((11, 12, 0), (16, 16, 16), pr, down=''),
             metal((1, 3, 6), (2, 9, 10)), metal((14, 3, 6), (15, 9, 10))]
    a = 360 * .5 * t
    return quads(solid) + cog(5.2, 6.25, 2.5, 13.5, 1.95, a) + cog(10.8, 6.25, 2.5, 13.5, 1.95, 22.5 - a) + quads([glass((2, 3.5, 1.5), (14, 9, 14.5))])


FIRE = kit.flame_frames(8, 8, 12)


def generator(run=True, t=0.0):
    e = LIT if run else END
    top = pic(f'gen{run}', WT, [q for x in (2, 13) for y in (2, 13) for q in (((x, y, x + 1, y + 1), CC),)] +
              [((3, y, 6, y + 1), CH) for y in (2, 13)] + [((10, y, 13, y + 1), CH) for y in (2, 13)] + [((x, 3, x + 1, 6), CH) for x in (2, 13)] + [((x, 10, x + 1, 13), CH) for x in (2, 13)] +
              [((x, y, x + 1, y + 1), e) for x in (6, 9) for y in (2, 13)] + [((x, y, x + 1, y + 1), e) for x in (2, 13) for y in (6, 9)])
    hot, g = ('f07a30', 1) if run else (M, 0)
    s = []
    for y0, y1 in ((0, 4), (5, 9)):
        s += [china((0, y0, 0), (4, y1, 16)), china((12, y0, 0), (16, y1, 16)), china((4, y0, 7), (12, y1, 16))]
    s += [china((4, 0, 0), (12, 2, 7)), china((0, 10, 0), (16, 14, 16), top)]
    s += [box((.5, 4, .5), (4, 5, 15.5), hot, glow=g), box((12, 4, .5), (15.5, 5, 15.5), hot, glow=g), box((4, 4, 8), (12, 5, 15.5), hot, glow=g), box((.5, 9, .5), (15.5, 10, 15.5), hot, down=DK, glow=g)]
    s += [box((4, 2, 6), (12, 9, 7), IN), box((4, 2, 0.5), (4.02, 9, 7), DK), box((11.98, 2, .5), (12, 9, 7), DK), metal((4, 2, 1), (12, 3, 6), DK)]
    s += [metal((u, 3, 1), (u + 1, 9, 2)) for u in (5.5, 9.5)]
    s += [metal((5, 14, 5), (11, 16, 6)), metal((5, 14, 10), (11, 16, 11)), metal((5, 14, 6), (6, 16, 10)), metal((10, 14, 6), (11, 16, 10)), box((6, 14, 6), (10, 14.1, 10), IN)]
    if run:
        T['fire'] = FIRE[int(t * 10) % 12].a
        for z, y0, y1 in ((4.6, 3, 9), (2.8, 3, 6.5)):
            f = box((4, y0, z), (12, y1, z + .01), '', north='fire', glow=1)
            f[0]['faces']['north']['uv'] = [0, 0, 16, 16]
            s.append(f)
    return quads(s)


def mfsu(run=True, t=0.0, level=.75):
    e = LIT if run else END
    s, spots = [], []
    for x, i in ((1, 1), (14, -1)):
        for y, j in ((1, 1), (14, -1)):
            spots += [((x, y, x + 1, y + 1), CC)]
            for k, c in ((1, CH), (2, e)): spots += [((x + i * k, y, x + i * k + 1, y + 1), c), ((x, y + j * k, x + 1, y + j * k + 1), c)]
    top = pic(f'mfsu{run}', WT, spots)
    for x in (0, 12):
        for z in (0, 12): s.append(china((x, 0, z), (x + 4, 16, z + 4), top))
    cap = pic('cap', MT_, [((4, 11, 12, 12), ML), ((11, 4, 12, 12), '829095')])
    s += [metal((1.5, 0, 1.5), (14.5, 3, 14.5), DK), metal((1.5, 13, 1.5), (14.5, 15.5, 14.5), cap, down=DK), box((4, 3, 4), (12, 13, 12), CD) if not run else box((4, 3, 4), (12, 3 + 10 * level, 12), CB, 'a2f3f9', glow=1)]
    for d in ('north', 'south', 'west', 'east'):
        b = [kit.Box((6, 6, 0), (10, 10, 3), {}), kit.Box((7, 7, -.0), (9, 9, 0.02), {})]
        b = kit.on_side(d, b)
        s.append(metal(b[0].f, b[0].t))
        c = CY if d == 'north' else CH
        o = {'north': 'z', 'south': 'z', 'west': 'x', 'east': 'x'}[d]
        f, q = list(b[1].f), list(b[1].t)
        i = 'xyz'.index(o)
        if f[i] < 8: f[i] -= .02
        else: q[i] += .02
        s.append(box(f, q, c, glow=1 if d == 'north' and run else 0))
    return quads(s) + quads([glass((2.5, 3, 2.5), (13.5, 13, 13.5))])


def compressor(run=True, t=0.0):
    e = LIT if run else END
    top = pic(f'cmp{run}', WT, [((2, 2, 14, 3), CH), ((2, 13, 14, 14), CH), ((2, 2, 3, 14), CH), ((13, 2, 14, 14), CH)] + [((x, y, x + 1, y + 1), CC) for x in (2, 13) for y in (2, 13)] +
              [((7, 2, 9, 3), e), ((7, 13, 9, 14), e), ((2, 7, 3, 9), e), ((13, 7, 14, 9), e)])
    d = 2.6 * math.sin(math.pi * min(1, t)) if run else 0
    s = [china((0, 0, 0), (16, 4, 16)), metal((3, 4, 3), (13, 5, 13)), china((0, 12, 0), (16, 16, 16), top), box((5, 15.9, 5), (11, 16.4, 11), M, MT_)]
    s += [metal((x, 4, z), (x + 2, 12, z + 2)) for x in (1, 13) for z in (1, 13)]
    s += [china((2.99, 9 - d, 2.99), (13.01, 11 - d, 13.01)), metal((5.5, 11 - d, 5.5), (10.5, 12, 10.5)), metal((4, 8.5 - d, 4), (12, 9 - d, 12), DK)]
    if run: s.append(box((6, 5, 6), (10, 5.9, 10), CC, 'e9dcc6'))
    return quads(s)


def furnace(run=True, t=0.0):
    e = LIT if run else END
    top = pic(f'fur{run}', WT, [q for x in (1, 14) for q in (((x, 2, x + 1, 14), CH), ((x, 2, x + 1, 3), CC), ((x, 13, x + 1, 14), CC), ((x, 7, x + 1, 9), e))])
    hot, g = ('f07a30', 1) if run else (M, 0)
    s = [china((0, 0, 0), (4, 16, 16), top), china((12, 0, 0), (16, 16, 16), top), china((5, 0, 1), (11, 3, 15)), china((5, 13, 1), (11, 15, 15)),
         box((4, 1, 1), (5, 14, 15), hot, glow=g), box((11, 1, 1), (12, 14, 15), hot, glow=g), box((5, 3, 6), (11, 13, 10), IN)]
    for z0, z1 in ((3, 4), (12, 13)):
        s += [box((5, y, z0), (11, y + 1, z1), 'ffa648' if run else M, 'ffdc92' if run else MT_, glow=g) for y in (4, 7, 10)]
    s += [metal((6, 15, z), (10, 15.5, z + 2)) for z in (3, 7, 11)]
    return quads(s) + quads([glass((5, 3, 1.5), (11, 13, 14.5))])


def transformer(run=True, t=0.0):
    b = 'producer/block_molecular_transformer'
    off, on = sheet.off_on(b)
    return R.block_quads(b, on if run else off, pick=lambda ref: show.at_tick(ref, 7))


ALL = (('分子重组仪（现有）', transformer), ('打粉机', macerator), ('火力发电机', generator), ('MFSU', mfsu), ('压缩机', compressor), ('电炉', furnace))


def shot(qs, view, w, h, scale, center=(.5, .5, .5)):
    return Image.fromarray(R.View(w, h, *view, scale, center=center).draw(qs).out())


if __name__ == '__main__':
    BG = (46, 54, 59)
    font = ImageFont.truetype('/System/Library/Fonts/STHeiti Medium.ttc', 24)
    S, H = 400, 640
    im = Image.new('RGB', (S * 6, S * 2 + 30 + H), BG)
    dr = ImageDraw.Draw(im)
    order = [ALL[i] for i in (0, 1, 4, 5, 2, 3)]
    for i, (name, make) in enumerate(order):
        dr.text((i * S + 24, 14), name, fill=(235, 238, 238), font=font)
        a = shot(make(True, .13), (-32, 28), S, S, S / 1.75); im.paste(a, (i * S, 40), a)
        a = shot(make(False), (148, 28), S, S, S / 1.75); im.paste(a, (i * S, S + 10), a)
    dr.text((24, 52), '工作', fill=(150, 162, 166), font=font); dr.text((24, S + 24), '待机，背面', fill=(150, 162, 166), font=font)
    row = []
    line = [(macerator, compressor), (macerator, compressor), (compressor, furnace), (furnace, furnace), (generator, None), (generator, None), (generator, transformer), (mfsu, mfsu), (mfsu, mfsu), (mfsu, mfsu)]
    for i, col in enumerate(line):
        for y, make in enumerate(col):
            if make: row += R.moved(make((i + y) % 3 != 2 or make is mfsu, .13 + i * .21 % .8), (9 - i, y, 0))
    a = shot(row, (-24, 22), S * 6, H, 196, (5, 1.0, .5)); im.paste(a, (0, S * 2 + 30), a)
    im.save(sys.argv[1])
