"""The drawing kit of PROJECT ARGENT: faces written down pixel by pixel, recesses, moving parts and what moves them.

A device is a full block. Its faces are 16 x 16. A `recess` pushes a rectangle of a face into the block; the pixels of that
rectangle stay where they are on the face, so the picture of the face is complete by itself (far away, in a list, in a book).
Moving parts are boxes inside a recess. They may be drawn at twice the pixel density (32 to a block), nothing else may.
"""
import numpy as np

from palette import rgb

SIDES = ('north', 'south', 'west', 'east')
FACES = SIDES + ('up', 'down')


class Face:
    """A picture. (x, y) counts from the top left, rectangles are [x0, x1) x [y0, y1)."""

    def __init__(self, w=16, h=16, fill=None):
        self.a = np.zeros((h, w, 4), np.uint8)
        if fill:
            self.rect(0, 0, w, h, fill)

    @property
    def w(self): return self.a.shape[1]

    @property
    def h(self): return self.a.shape[0]

    def copy(self):
        f = Face(self.w, self.h)
        f.a = self.a.copy()
        return f

    def put(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x] = (0, 0, 0, 0) if c is None else (*rgb(c), 255)
        return self

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, c)
        return self

    def h_line(self, x0, x1, y, c): return self.rect(x0, y, x1, y + 1, c)

    def v_line(self, x, y0, y1, c): return self.rect(x, y0, x + 1, y1, c)

    def art(self, x, y, text, **swap):
        """Text to pixels; a dot keeps what is there, '_' clears it. swap(old=new) exchanges letters."""
        for j, line in enumerate(t for t in text.strip('\n').split('\n')):
            for i, c in enumerate(line.strip('|')):
                c = swap.get(c, c)
                if c not in '. ':
                    self.put(x + i, y + j, None if c == '_' else c)
        return self

    def paste(self, other, x, y):
        for j in range(other.h):
            for i in range(other.w):
                if other.a[j, i, 3] and 0 <= x + i < self.w and 0 <= y + j < self.h:
                    self.a[y + j, x + i] = other.a[j, i]
        return self

    def swap(self, **m):
        """A copy with whole colours exchanged, for the running picture of a face."""
        f = self.copy()
        for old, new in m.items():
            hit = (self.a[..., :3] == rgb(old)).all(-1) & (self.a[..., 3] > 0)
            f.a[hit] = (*rgb(new), 255)
        return f

    def flip(self):
        f = self.copy()
        f.a = f.a[:, ::-1].copy()
        return f

    def turn(self, k=1):
        f = Face(self.h if k % 2 else self.w, self.w if k % 2 else self.h)
        f.a = np.rot90(self.a, -k).copy()
        return f


# ------------------------------------------------------------------------------------------------ the enamel sheet
def enamel(tier=1, top=False):
    """The casing. 1 classic: a rolled edge. 2 precision: a seam that parts housing and base. 3 advanced: one piece, only the
    joint to the next block. 4 quantum: ceramic, a hairline reveal of graphite."""
    f = Face(fill='c')
    if top:
        f.h_line(0, 16, 0, 'd').h_line(0, 16, 15, 'd').v_line(0, 0, 16, 'd').v_line(15, 0, 16, 'd')
        f.h_line(1, 15, 1, 'b').v_line(1, 1, 15, 'b')
        return f
    f.h_line(0, 16, 0, 'a').v_line(0, 0, 16, 'b').h_line(0, 16, 15, 'e').v_line(15, 0, 16, 'd')
    f.put(0, 0, 'a').put(15, 0, 'c').put(0, 15, 'd').put(15, 15, 'e')
    if tier == 2:
        f.h_line(0, 16, 12, 'e').h_line(0, 16, 13, 'a')
    if tier >= 3:
        f = Face(fill='c')
        f.h_line(0, 16, 0, 'b').h_line(0, 16, 15, 'd')
    return f


def joint(tier, top, edges):
    """The casing of a block that stands in a bank: only the open edges (1 top, 2 right, 4 bottom, 8 left) are rolled."""
    f, whole = Face(fill='c'), enamel(tier, top)
    up, right, low, left = (bool(edges & b) for b in (1, 2, 4, 8))
    for y in range(16):
        for x in range(16):
            dx, dy = (x if left else 9, 15 - x if right else 9), (y if up else 9, 15 - y if low else 9)
            if min(*dx, *dy) < (2 if top else 1):
                # the pixel of the whole casing at the same distance from the open edges
                sx = x if min(dx) < 2 else 8
                sy = y if min(dy) < 2 else 8
                f.a[y, x] = whole.a[sy, sx]
    return f


def sunk(f, x0, y0, x1, y1, fill='j', deep='k'):
    """An opening: the lip around it catches the light below and right, the edge inside is dark above and left."""
    f.h_line(x0 - 1, x1 + 1, y0 - 1, 'f').v_line(x0 - 1, y0 - 1, y1 + 1, 'e')
    f.h_line(x0 - 1, x1 + 1, y1, 'a').v_line(x1, y0 - 1, y1 + 1, 'b')
    f.put(x0 - 1, y1, 'd').put(x1, y0 - 1, 'd')
    f.rect(x0, y0, x1, y1, fill)
    if deep:
        f.h_line(x0, x1, y0, deep).v_line(x0, y0, y1, deep)
    return f


def slots(f, x0, x1, ys, dark='h', light='a'):
    """Louvres: a dark slot with its lower lip in the light."""
    for y in ys:
        f.h_line(x0, x1, y, dark).h_line(x0, x1, y + 1, light)
    return f


def lamp(f, x=12, y=13, on=False, color='I'):
    """The one lamp of a machine: always the same place, set in a dark bezel of a single pixel below."""
    f.put(x, y, color if on else 'g')
    return f


def plate(f, x=3, y=13, w=3, c='B'):
    """The maker's plate."""
    f.h_line(x, x + w, y, c)
    return f


# ------------------------------------------------------------------------------------------------ boxes and parts
class Box:
    """from/to in pixels of the block; tex: a Face for each side it shows ('*' for all). r = (axis, angle, origin)."""

    def __init__(self, f, t, tex, r=None):
        self.f, self.t, self.r = [float(v) for v in f], [float(v) for v in t], r
        self.tex = {k: v for k, v in tex.items() if k != '*'}
        if '*' in tex:
            for d in FACES:
                self.tex.setdefault(d, tex['*'])
        self.tex = {k: v for k, v in self.tex.items() if v is not None}


def solid(c, w=1, h=1): return Face(w, h, c)


def shaded(w, h, light, mid, dark):
    """A machined block: light edge above, dark edge below."""
    f = Face(w, h, mid)
    f.h_line(0, w, 0, light).h_line(0, w, h - 1, dark)
    return f


class Part:
    def __init__(self, name, boxes, pivot=(8, 8, 8), moves=(), light=None, show=None, detail=False, still=True, side='north'):
        """show: None always, 'run' only while it turns, 'fault' when it is held up. still: drawn in the resting model too."""
        self.name, self.boxes, self.pivot, self.moves = name, boxes, pivot, list(moves)
        self.light, self.show, self.detail, self.still, self.side = light, show, detail, still, side


class Device:
    all = {}

    def __init__(self, id, tier=1, kind='', name='', on='_on'):
        self.id, self.tier, self.kind, self.on_suffix = id, tier, kind, on
        side = enamel(tier)
        self.faces = {d: side for d in SIDES}
        self.faces['up'] = enamel(tier, top=True)
        self.faces['south'] = back(tier)
        self.faces['down'] = enamel(tier, top=True)
        self.on = {}
        self.recesses = {}
        self.parts = []
        self.air = []
        self.spin = None
        self.extra = []       # static boxes besides the block
        self.note = name
        self.states = None    # 'facing6', 'facing4' (and 'lit'): the block state file is written too
        self.joint = None     # the name of the casing it shares with the blocks of its bank
        Device.all[id] = self

    def face(self, d, f, on=None):
        for k in (SIDES if d == 'sides' else (d,)):
            self.faces[k] = f
            if on is not None:
                self.on[k] = on
        return self

    def recess(self, d, x0, y0, x1, y1, depth, glow=False):
        self.recesses.setdefault(d, []).append((x0, y0, x1, y1, depth, glow))
        return self

    def inset(self, d, x0, y0, x1, y1):
        """A piece of its own picture on the shared casing of a bank."""
        return self.recess(d, x0, y0, x1, y1, 0)

    def part(self, *a, **k):
        self.parts.append(Part(*a, **k))
        return self

    def fix(self, *boxes, side='north'):
        """Boxes that never move."""
        self.extra += [(b, side) for b in boxes]
        return self

    def lamp(self, x=12, y=13, run='I', side='north'):
        """The one lamp: dark, green while it works, amber when it cannot go on, red without power. It shines by itself."""
        f = self.faces[side] = self.faces[side].copy()
        f.put(x, y, 'g')
        spot = on_side(side, [nbox(x, y, x + 1, y + 1, -0.02, 0, solid(run))])
        self.part('lamp', spot, show='run', light={'glow': 1}, side=side)
        self.part('fault', on_side(side, [nbox(x, y, x + 1, y + 1, -0.03, 0, solid('a'))]), show='fault', light={'by': 'fault'}, side=side)
        return self

    def turn(self, name, boxes, pivot, axis, rate, same=1, blur=None, side='north', **k):
        """A part that turns; `blur` are the boxes that take its place at speed."""
        mv = [{'do': 'spin', 'axis': axis, 'rate': rate, **({'same': same} if same > 1 else {})}] + k.pop('moves', [])
        self.part(name, boxes, pivot=pivot, moves=mv, side=side, **({'show': 'slow'} if blur else {}), **k)
        if blur:
            self.part(name + '_fast', blur, pivot=pivot, moves=[{**mv[0], 'rate': rate / 8}] + mv[1:], side=side, show='fast', **{**k, 'still': False})
        return self

    def puff(self, kind, a, b=None, way=(0, 1, 0), rate=3, by='load', beat=0, at=0):
        """What leaves it, in block pixels."""
        self.air.append({'kind': kind, 'from': list(a), 'to': list(b or a), 'way': list(way), 'rate': rate, 'by': by, **({'beat': beat, 'at': at} if beat else {})})
        return self

    def body(self, up=1.2, down=2.4, warm=6, cool=14):
        """Seconds to full speed, to rest, to working heat, back to cold."""
        self.spin = (up, down, warm, cool)
        return self


class Anim:
    """A texture that plays by itself (the game's own texture animation costs nothing for each machine)."""
    all = {}

    def __init__(self, name, frames, ticks=2, blend=False):
        self.name, self.frames, self.ticks, self.blend = name, frames, ticks, blend
        self.w, self.h = frames[0].w, frames[0].h
        Anim.all[name] = self


# ------------------------------------------------------------------------------------------------ things on the front (north)
def nbox(u0, v0, u1, v1, z0, z1, tex, r=None):
    """A box placed by the pixels of the front: (u, v) from its top left, z from the front into the block."""
    tex = tex if isinstance(tex, dict) else {'north': tex}
    return Box((16 - u1, 16 - v1, z0), (16 - u0, 16 - v0, z1), tex, r)


def on_side(d, what):
    """Turns boxes (or a point) made for the front to another side. On the top the picture's upper edge is north."""
    ring = ['north', 'east', 'south', 'west']
    if d in ('up', 'down'):
        up = d == 'up'

        def pt(p): return (16 - p[0], 16 - p[2], 16 - p[1]) if up else (16 - p[0], p[2], p[1])
        name = {'north': d, 'south': OTHER[d], 'up': 'north' if up else 'south', 'down': 'south' if up else 'north', 'west': 'east', 'east': 'west'}
        axis = {'x': ('x', -1), 'y': ('z', -1 if up else 1), 'z': ('y', -1 if up else 1)}
    else:
        k = ring.index(d)

        def pt(p):
            x, y, z = p
            for _ in range(k):
                x, z = 16 - z, x
            return x, y, z
        name = {q: ring[(ring.index(q) + k) % 4] if q in ring else q for q in FACES}
        axis = {'x': (('x', 1), ('z', 1), ('x', -1), ('z', -1))[k], 'y': ('y', 1), 'z': (('z', 1), ('x', -1), ('z', -1), ('x', 1))[k]}
    if not isinstance(what, list):
        return pt(what)
    out = []
    for b in what:
        p, q = pt(b.f), pt(b.t)
        n = Box([min(i, j) for i, j in zip(p, q)], [max(i, j) for i, j in zip(p, q)], {name[t]: f for t, f in b.tex.items()})
        if b.r:
            n.r = (axis[b.r[0]][0], b.r[1] * axis[b.r[0]][1], pt(b.r[2]))
        out.append(n)
    return out


OTHER = {'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west', 'up': 'down', 'down': 'up'}


def metal(w, h, l='1', m='2', d='4'):
    """A machined bar for a box: all its sides."""
    f = shaded(w, h, l, m, d) if h > 1 else Face(w, h, m)
    return {'north': f, 'south': f, 'east': Face(1, 1, '3'), 'west': Face(1, 1, '3'), 'up': Face(1, 1, l), 'down': Face(1, 1, d)}


def glass(w, h, c='l', shine='a'):
    """A sight glass: only its frame and a reflection are there, the rest is clear."""
    f = Face(w, h)
    f.v_line(1, 1, max(2, h // 2), shine)
    return f


def disc(size, paint):
    """A round picture: paint(radius 0..1, angle in turns, x, y) gives a letter or None."""
    import math
    f = Face(size, size)
    c = (size - 1) / 2
    for y in range(size):
        for x in range(size):
            r = math.hypot(x - c, y - c) / (size / 2)
            k = paint(r, math.atan2(y - c, x - c) / math.tau % 1, x, y)
            if k:
                f.put(x, y, k)
    return f


def gear(size, teeth, body='2', edge='4', hub='1', hole='5', inner=0.74, shift=0.0):
    import math

    def paint(r, a, x, y):
        tooth = math.cos((a + shift) * math.tau * teeth) > -0.1
        if r > (1.02 if tooth else inner + 0.1):
            return None
        if r < 0.2:
            return hole
        if r < 0.42:
            return hub
        return edge if r > inner else body
    return disc(size, paint)


def flame_frames(w=16, h=16, n=12, seed=3, hot=1.0):
    """Fire that rises: a heat field that is fed below, drifts up and cools. It closes on itself after n frames."""
    rng = np.random.default_rng(seed)
    src = rng.random((n, w))
    src = (src + np.roll(src, 1, 1) + np.roll(src, -1, 1)) / 3
    src = 0.62 + (src - src.mean()) * 2.2
    field = np.zeros((h + 1, w))
    frames = []
    for i in range(n * 4):
        field[h] = src[i % n]
        up = np.roll(field, -1, 0)
        up[h] = field[h]
        side = (np.roll(up, 1, 1) + np.roll(up, -1, 1)) / 2
        cool = 0.9 / h * (0.75 + 0.5 * src[(i * 5) % n][None, :])
        field = np.clip(up * 0.62 + side * 0.38 - cool, 0, 2)
        field[:, 0] *= 0.8
        field[:, -1] *= 0.8
        if i >= n * 3:
            f = Face(w, h)
            for y in range(h):
                for x in range(w):
                    q = field[y, x] * hot
                    c = 'V' if q > .78 else 'v' if q > .62 else 'u' if q > .46 else 't' if q > .3 else 's' if q > .17 else None
                    if c:
                        f.put(x, y, c)
            frames.append(f)
    return frames


# ------------------------------------------------------------------------------------------------ round things
HEAT = ['4b4543', '6e2f22', 'b03a1a', 'f0701e', 'ffb648', 'ffe9b0']


def smear(f, letters=None):
    """What the eye sees of a wheel at speed: the mean of each ring."""
    import math
    out = Face(f.w, f.h)
    c = (f.w - 1) / 2
    rings = {}
    for y in range(f.h):
        for x in range(f.w):
            rings.setdefault(round(math.hypot(x - c, y - c) * 1.0), []).append((x, y))
    for spots in rings.values():
        px = np.array([f.a[y, x] for x, y in spots], float)
        full = px[:, 3] > 0
        if full.mean() < 0.35:
            continue
        col = px[full][:, :3].mean(0)
        for x, y in spots:
            out.a[y, x] = (*np.round(col).astype(int), 255)
    return out


def drum(x0, x1, y, z, r, tex, axis='x', ends=None):
    """An eight-sided roller along x (or y): tex is wrapped around, one strip for all sides, or a list of up to eight strips."""
    h = r * 0.41421356
    strips_ = tex if isinstance(tex, list) else [tex]
    get = lambda i: strips_[i % len(strips_)]
    out = []
    for k, ang in enumerate((0, 45)):
        for j in (0, 1):
            i = k + 2 * j       # sides i and i + 4 are opposite
            r_ = None
            if axis == 'x':
                a, b = ((x0, y - h, z - r), (x1, y + h, z + r)) if j == 0 else ((x0, y - r, z - h), (x1, y + r, z + h))
                sides = ('north', 'south') if j == 0 else ('up', 'down')
            else:
                a, b = ((z - h, x0, y - r), (z + h, x1, y + r)) if j == 0 else ((z - r, x0, y - h), (z + r, x1, y + h))
                sides = ('north', 'south') if j == 0 else ('west', 'east')
            if ang:
                r_ = (axis, 45, ((x0 + x1) / 2, y, z) if axis == 'x' else (z, (x0 + x1) / 2, y))
            t = {sides[0]: get(i), sides[1]: get(i + 4)}
            if ends and k == 0 and j == 0:
                pass
            out.append(Box(a, b, t, r_))
    return out


def porthole(u0, v0, n, ring='4', lit='1', face='c', rim=0.86):
    """The plate in front of a square opening that makes it round: enamel outside, a machined ring, nothing inside."""
    import math
    f = Face(n * 2, n * 2)
    c = n - 0.5
    for y in range(n * 2):
        for x in range(n * 2):
            r = math.hypot(x - c, y - c) / n
            if r > 1.0:     # as the face around it, a single letter or a whole picture
                if isinstance(face, Face):
                    f.a[y, x] = face.a[int(v0 + y / 2), int(u0 + x / 2)]
                else:
                    f.put(x, y, face)
            elif r > rim:
                f.put(x, y, lit if (x - c) + (y - c) > n * 0.35 else ring)
    return nbox(u0 - .04, v0 - .04, u0 + n + .04, v0 + n + .04, 0.004, 0.03, f)


def arch(u0, v0, u1, v1, r=None, face='c', edge='f', lit='a'):
    """The plate in front of an opening with a round top."""
    w, h = (u1 - u0) * 2, (v1 - v0) * 2
    f = Face(w, h)
    r = r or w / 2
    for y in range(h):
        for x in range(w):
            dx = max(r - x - .5, x + .5 - (w - r), 0)
            dy = max(r - y - .5, 0)
            d = (dx * dx + dy * dy) ** .5 / r if dy > 0 else 0
            if d > 1:
                f.put(x, y, face)
            elif d > 1 - 2 / r:
                f.put(x, y, edge)
    return nbox(u0 - .04, v0 - .04, u1 + .04, v1 + .04, 0.004, 0.03, f)


def lines(w, h, text):
    """A small picture from text."""
    return Face(w, h).art(0, 0, text)


def decal(u, v, f, z=0.0, px=2):
    """A picture on the front with 2 texels to a pixel."""
    return nbox(u, v, u + f.w / px, v + f.h / px, z - 0.01, z, f)


def dial(n=5, zones='VVVVAX', ink='h', ring='3'):
    """A round instrument of n pixels, at double density. The scale runs from the lower left over the top to the lower right."""
    import math
    s = n * 2

    def paint(r, a, x, y):
        if r > 1.03: return None
        if r > .82: return ring if (x + y) < s - 1 else '1'
        k = ((a - .375) % 1) / .75      # 0 lower left .. 1 lower right
        if r > .5 and k <= 1:
            return zones[min(len(zones) - 1, int(k * len(zones)))]
        return 'V'
    return disc(s, paint)


def needle(dev, name, u, v, n, by='load', side='north', c='X'):
    """The hand of a dial whose middle is (u, v): it points to the lower left at 0 and to the lower right at full."""
    b = [nbox(u - .25, v - n * .36, u + .25, v + .25, -0.05, -0.03, solid(c))]
    p = (16 - u, 16 - v, 0)
    if side != 'north':
        b, p = on_side(side, b), on_side(side, p)
    dev.part(name, b, pivot=p, moves=[{'do': 'needle', 'axis': 'z' if side in ('north', 'south') else 'x', 'by': by,
                                       'from': 135 if side in ('south', 'east') else -135, 'to': -135 if side in ('south', 'east') else 135}], side=side)


def screw(turns=2.0, h=16, land='1', groove='4', edge='3'):
    """Eight strips of a worm: turned about its axis its thread climbs."""
    out = []
    for i in range(8):
        f = Face(2, h)
        for y in range(h):
            p = (y / h * turns + i / 8) % 1
            f.h_line(0, 2, y, land if p < .3 else edge if p < .45 else groove)
        out.append(f)
    return out


def bubbles(name, base, light, dark, top=None, w=16, h=16, n=16, seed=1, count=7, ticks=3):
    """A liquid in which bubbles rise."""
    rng = np.random.default_rng(seed)
    b = [(int(rng.integers(0, w)), rng.random(), 1 + int(rng.random() < .4)) for _ in range(count)]
    fr = []
    for i in range(n):
        f = Face(w, h, base)
        for y in range(h * 2 // 3, h):
            for x in range(w):
                if (x * 7 + y * 3) % 5 == 0:
                    f.put(x, y, dark)
        for x, p, s in b:
            y = int((1 - (p + i / n) % 1) * (h + 2)) - 1
            f.put(x, y, light)
            if s > 1:
                f.put(x + 1, y, light)
        if top:
            f.h_line(0, w, 0, top)
        fr.append(f)
    return Anim(name, fr, ticks)


#: casings that the blocks of a bank share: name -> picture(top, open edges)
JOINTS = {'bank': lambda top, edges: joint(1, top, edges)}


# ------------------------------------------------------------------------------------------------ tops and backs
def round_top(n=8, ring='4', lit='1', fill='j', tier=1, depth=3, dev=None, rim=.8):
    """A round opening in the top: a flue, a filler neck, a fan well."""
    a = 8 - n // 2
    t = enamel(tier, top=True)
    base = t.copy()
    t.rect(a, a, a + n, a + n, fill)
    dev.face('up', t).recess('up', a, a, a + n, a + n, depth)
    dev.fix(*on_side('up', [porthole(a, a, n, ring, lit, base, rim)]), side='up')
    return dev


def hopper(dev, a=3, b=5, depth=4, tier=1):
    t = enamel(tier, top=True)
    sunk(t, a, a, 16 - a, 16 - a, 'h', 'i')
    t.rect(b, b, 16 - b, 16 - b, 'j').h_line(b, 16 - b, b, 'k').v_line(b, b, 16 - b, 'k')
    dev.face('up', t).recess('up', a, a, 16 - a, 16 - a, 1).recess('up', b, b, 16 - b, 16 - b, depth)
    return dev


def grille(dev, x0=4, x1=12, ys=(4, 6, 8, 10), tier=1, side='up'):
    t = enamel(tier, top=side == 'up')
    slots(t, x0, x1, ys, 'g', 'b')
    dev.face(side, t)
    return dev


def fan(dev, n=8, blades=5, rate=2.4, side='up', tier=1, blade='3', dark='4', u=None, v=None, hub='1', depth=3, ring='4'):
    """A fan behind a round opening; it blurs at speed."""
    import math
    u, v = (8 - n / 2 if u is None else u), (8 - n / 2 if v is None else v)

    def paint(r, a, x, y):
        if r > 1.0: return None
        if r < .26: return hub
        k = (a * blades + r * .55) % 1
        return blade if k < .42 else dark if k < .58 else None
    f = disc(n * 2 - 2, paint)
    base = dev.faces[side]
    t = base.copy()
    iu, iv = int(u), int(v)
    t.rect(iu, iv, iu + n, iv + n, 'j')
    dev.face(side, t).recess(side, iu, iv, iu + n, iv + n, depth)
    dev.fix(*on_side(side, [porthole(iu, iv, n, ring, '1', base, .82)]), side=side)
    c = on_side(side, (16 - u - n / 2, 16 - v - n / 2, 1.6))
    b = lambda q: on_side(side, [nbox(u + .5, v + .5, u + n - .5, v + n - .5, 1.6, 1.8, q)])
    axis = {'up': 'y', 'down': 'y', 'north': 'z', 'south': 'z', 'west': 'x', 'east': 'x'}[side]
    dev.turn('fan_' + side, b(f), c, axis, rate, same=blades, blur=b(smear(f)), side=side)
    return dev


def bolts(f, *spots, c='f'):
    for x, y in spots:
        f.put(x, y, c)
    return f


def back(tier=1):
    """The service panel: everything has one, always the same."""
    f = enamel(tier)
    f.h_line(3, 13, 3, 'e').v_line(3, 3, 11, 'e').h_line(3, 13, 10, 'a').v_line(12, 3, 11, 'a').put(12, 3, 'd').put(3, 10, 'd')
    return slots(f, 5, 11, (5, 7), 'f', 'b')
