"""The third and fourth generation: matter, patterns, fields. Fewer parts, nothing that wears, light only where the work is.
The casing has no rolled edge any more, only the joint to the next block; the opening is a thin graphite line."""
import math

from kit import *
from designs.process import slide, spin


def lab(id, name, tier=3, **body):
    d = Device('producer/block_' + id, tier, name=name).body(**body)
    f = enamel(tier)
    d.face('north', f).face('up', enamel(tier, top=True)).face('down', enamel(tier, top=True))
    return d, f


def reveal(f, x0, y0, x1, y1, fill='j'):
    """An opening without a lip: a hairline of silver, then the dark."""
    f.h_line(x0, x1, y0 - 1, 'e').v_line(x0 - 1, y0, y1, 'e').h_line(x0, x1, y1, 'a').v_line(x1, y0, y1, 'a')
    f.rect(x0, y0, x1, y1, fill)
    return f


def ring(n, inner, c, light=None, dash=0, gap=.5):
    """A ring of n pixels at double density."""
    def paint(r, a, x, y):
        if r > 1 or r < inner: return None
        if dash and (a * dash) % 1 > gap: return None
        return light if light and (x + y) < n - 2 else c
    return disc(n, paint)


# ------------------------------------------------------------------------------------------------ matter generator: a violet knot in rings
d, f = lab('matter_elc', 'Matter Generator', up=3.5, down=6, warm=8, cool=14)
reveal(f, 3, 2, 13, 12)
d.recess('north', 3, 2, 13, 12, 6).lamp(13, 14)
d.fix(nbox(3, 2, 13, 12, 5.8, 5.9, disc(20, lambda r, a, x, y: 'h' if .86 < r < .98 or .55 < r < .6 else 'i' if r < 1.3 else 'j')))
for i, (u, v) in enumerate(((3, 2), (11, 2), (3, 10), (11, 10))):
    d.fix(nbox(u, v, u + 2, v + 2, 1, 5, {'north': lines(4, 4, 'bccd\ncddd\ncddf\ndfff'), 'east': solid('d'), 'west': solid('d'), 'up': solid('b'), 'down': solid('f')}))
d.turn('outer', [nbox(3.6, 2.6, 12.4, 11.4, 2.6, 3, ring(18, .84, '3', '1', 6, .8))], (8, 9, 2.8), 'z', .25, same=6)
d.turn('inner', [nbox(5, 4, 11, 10, 2.0, 2.4, ring(12, .78, 'B', 'Y', 3, .7))], (8, 9, 2.2), 'z', -.75, same=3)
d.part('core', [nbox(6.5, 5.5, 9.5, 8.5, 1.8, 4.4, {'north': lines(6, 6, '.PSSP.\nPSaaSP\nSaaaaS\nSaaaaS\nPSaaSP\n.PSSP.'), 'west': solid('R'), 'east': solid('R'), 'up': solid('S'), 'down': solid('Q')})], show='run', still=False,
       pivot=(8, 9, 3), light={'glow': 1, 'beat': .5, 'floor': .6}, moves=[{'do': 'grow', 'axis': 'xyz', 'by': 'speed', 'from': .3, 'to': 1}])
d.part('seed', [nbox(7, 6, 9, 8, 2.4, 3.4, {'north': lines(4, 4, 'QPPQ\nPRRP\nPRRP\nQPPQ')})])

# ------------------------------------------------------------------------------------------------ replicator: a beam builds a cube
d, f = lab('replicator_elc', 'Replicator', up=1, down=2)
reveal(f, 3, 2, 13, 12)
d.recess('north', 3, 2, 13, 12, 7).lamp(13, 14)
d.fix(nbox(3, 10.6, 13, 12, .6, 6.6, {'north': shaded(20, 3, 'b', 'd', 'f'), 'up': disc(20, lambda r, a, x, y: 'l' if .5 < r < .6 else 'd' if r < 1.5 else 'd')}),
      nbox(3, 2, 13, 3, .6, 6.6, {'north': shaded(20, 2, 'c', 'e', 'f'), 'down': solid('5')}), nbox(6.4, 3, 9.6, 4, 2.2, 5.2, metal(6, 2, '3', '4', '5')))
CUBE = Face(8, 8)
for y in range(8):
    for x in range(8):
        CUBE.put(x, y, 'o' if x in (0, 7) or y in (0, 7) else 'n' if (x + y) % 3 else 'm')
d.part('cube', [nbox(6, 6.6, 10, 10.6, 1.8, 5.8, {'*': CUBE})], pivot=(8, 5.4, 3.8), show='run', still=False, light={'glow': 1, 'by': 'speed'},
       moves=[{'do': 'grow', 'axis': 'y', 'curve': 'saw', 'rate': .25, 'amount': 1, 'from': .05, 'to': 1}])
d.part('beam', [nbox(7.8, 4, 8.2, 10.6, 3.6, 4, solid('a')), nbox(7.4, 4, 8.6, 10.6, 3.79, 3.81, Face(6, 1).art(0, 0, 'mnaanm'))], show='run', still=False, light={'glow': 1, 'beat': 2, 'floor': .4},
       moves=[slide('x', 'sine', 1.6, 1.25)])
d.part('lens', [nbox(7.2, 4, 8.8, 4.6, 3, 4.6, {'north': solid('n'), 'down': solid('o')})], light={'by': 'speed', 'glow': 1, 'floor': .2}, moves=[slide('x', 'sine', 1.6, 1.25)])

# ------------------------------------------------------------------------------------------------ scanner: the sample on its plate, a curtain of light
d = Device('producer/block_scanner_elc', 3, name='UU Scanner', on='')
f = enamel(3)
reveal(f, 3, 3, 13, 11, 'l')
GRID = Face(20, 16, 'l')
for x in range(0, 20, 4): GRID.v_line(x, 0, 16, 'k')
for y in range(0, 16, 4): GRID.h_line(0, 20, y, 'k')
GRID.h_line(0, 20, 6, 'n').h_line(0, 20, 7, 'm')
f.h_line(6, 10, 13, 'e')
WAVE = lines(12, 5, '.....o......\n....ono..o..\n..o.n.n.ono.\nono.m.non.no\n.m....m.....')
for s in SIDES:
    d.face(s, f).recess(s, 3, 3, 13, 11, 2)
    d.fix(*on_side(s, [nbox(3, 3, 13, 11, 1.8, 1.9, GRID), nbox(5, 7.6, 11, 10.1, 1.4, 1.5, WAVE)]), side=s)
t = enamel(3, top=True)
t.rect(4, 4, 12, 12, 'j')
d.face('up', t).recess('up', 4, 4, 12, 12, 2)
d.fix(*on_side('up', [porthole(4, 4, 8, '4', '1', enamel(3, top=True), .84), nbox(4, 4, 12, 12, 1.8, 1.9, ring(16, .5, 'l', 'm'))]), side='up')

# ------------------------------------------------------------------------------------------------ pattern storage: a rack of crystal plates
d, f = lab('pattern_storage', 'Pattern Storage', up=.4, down=.8)
for y in (2, 5, 8, 11):
    reveal(f, 3, y, 13, y + 2)
    d.recess('north', 3, y, 13, y + 2, 3)
for y in (2, 5, 8, 11):
    f.h_line(3, 13, y + 2, 'd')
d.lamp(13, 14)
PLATE = lines(4, 3, 'onnm\nnmml\nmlll')
for i in range(20):
    u, v = 3.4 + (i % 5) * 1.9, 2.3 + i // 5 * 3
    d.fix(nbox(u, v, u + 1.3, v + 1.7, .7, 2.6, {'north': PLATE, 'up': solid('o'), 'west': solid('m'), 'east': solid('l')}))
d.part('reader', [nbox(3, 2, 4.6, 4, .3, .5, lines(3, 4, 'aoa\no.o\no.o\naoa'))], show='run', still=False, light={'glow': 1}, moves=[slide('x', 'wave', -3.8, .25), slide('x', 'line', 0, .25)][:1])

# ------------------------------------------------------------------------------------------------ neutron polymerizer: beads on a chain
d, f = lab('neutron_polymerizer', 'Neutron Polymerizer', up=1.4, down=2.6)
reveal(f, 3, 2, 13, 12)
d.recess('north', 3, 2, 13, 12, 5).lamp(13, 14)
HEX = Face(20, 20, 'j')
d.fix(nbox(3, 2, 13, 12, 4.6, 4.8, disc(20, lambda r, a, x, y: 'h' if .8 < r < .92 else 'i' if r < .8 else 'j')))
for k, (n, r, c, way) in enumerate(((12, 4.3, 'n', 1), (6, 2.5, 'S', -1))):
    beads = []
    for i in range(n):
        a = math.tau * i / n
        u, v = 8 + r * math.cos(a), 7 + r * math.sin(a)
        beads.append(nbox(u - .7, v - .7, u + .7, v + .7, 1.6 + k, 2.8 + k, {'north': lines(3, 3, '.a.\naxx\n.xx'.replace('x', c)), 'up': solid('a'), 'west': solid(c), 'east': solid(c)}))
    beads.append(nbox(8 - r - .1, 7 - r - .1, 8 + r + .1, 7 + r + .1, 2.4 + k, 2.5 + k, ring(int(r * 4), .88, '3')))
    d.turn(f'chain_{k}', beads, (8, 9, 2), 'z', .25 * way / (1 if k == 0 else 1), same=n)
d.part('source', [nbox(7.2, 6.2, 8.8, 7.8, 1.4, 4.4, {'north': lines(3, 3, 'oao\naaa\noao'), 'up': solid('o'), 'west': solid('n'), 'east': solid('n')})], light={'by': 'speed', 'glow': 1, 'beat': 1, 'floor': .35})

# ------------------------------------------------------------------------------------------------ teleporter: a gate of rings on every side
d = Device('producer/block_teleporter_elc', 4, name='Teleporter').body(1.2, 2.5)
f = enamel(4)
f.rect(2, 2, 14, 14, 'j')
G1, G2 = ring(22, .86, '1', 'a', 8, .72), ring(16, .82, 'm', 'n', 4, .6)
for s in ('north', 'east', 'south', 'west', 'up'):
    base = enamel(4, top=s == 'up')
    q = base.copy()
    q.rect(2, 2, 14, 14, 'j')
    d.face(s, q).recess(s, 2, 2, 14, 14, 3)
    axis = {'north': ('z', 1), 'south': ('z', -1), 'west': ('x', 1), 'east': ('x', -1), 'up': ('y', -1)}[s]
    c = on_side(s, (8, 8, 1.4))
    d.fix(*on_side(s, [porthole(2, 2, 12, '5', '3', base, .92), nbox(2, 2, 14, 14, 2.8, 2.9, disc(24, lambda r, a, x, y: 'i' if r < .62 else 'j'))]), side=s)
    d.turn('gate_' + s, on_side(s, [nbox(2.5, 2.5, 13.5, 13.5, .8, 1.4, G1)]), c, axis[0], .25 * axis[1], same=8, side=s)
    d.turn('field_' + s, on_side(s, [nbox(4, 4, 12, 12, 1.6, 1.8, G2)]), c, axis[0], -.5 * axis[1], same=4, side=s, light={'by': 'speed', 'glow': 1, 'floor': .15})
    d.part('eye_' + s, on_side(s, [nbox(5, 5, 11, 11, 2.4, 2.5, disc(12, lambda r, a, x, y: 'a' if r < .3 else 'o' if r < .55 else 'n' if r < .8 else 'm' if r < 1 else None))]), show='run', side=s, light={'glow': 1, 'beat': .5, 'floor': .4})

# ------------------------------------------------------------------------------------------------ chunk loader: the anchor
d = Device('producer/block_chunk_loader', 3, name='Chunk Loader').body(1.5, 3)
for s in ('north', 'east', 'south', 'west', 'up'):
    base = enamel(3, top=s == 'up')
    q = base.copy()
    q.rect(3, 3, 13, 13, 'l')
    d.face(s, q).recess(s, 3, 3, 13, 13, 2)
    axis = {'north': ('z', 1), 'south': ('z', -1), 'west': ('x', 1), 'east': ('x', -1), 'up': ('y', -1)}[s]
    MAP = Face(10, 10, 'l')
    for y in range(10):
        for x in range(10):
            MAP.put(x, y, 'B' if x in (0, 9) or y in (0, 9) else 'k' if x % 3 == 0 or y % 3 == 0 else 'n' if 3 < x < 6 and 3 < y < 6 else 'm' if (x // 3 + y // 3) % 2 else 'l')
    d.fix(*on_side(s, [nbox(3, 3, 13, 13, 1.8, 1.9, MAP)]), side=s)
    d.turn('frame_' + s, on_side(s, [nbox(4.5, 4.5, 11.5, 11.5, .9, 1.3, lines(14, 14, '\n'.join(['YYYY......YYYB', 'Y............B', 'Y............B', 'Y............B'] + ['.' * 14] * 6 + ['Y............B', 'Y............B', 'Y............B', 'BBBB......BBBN'])))]),
           on_side(s, (8, 8, 1.1)), axis[0], .125 * axis[1], same=4, side=s)
    d.part('here_' + s, on_side(s, [nbox(7, 7, 9, 9, .6, 1.8, {'north': lines(4, 4, 'aXXX\nXXXs\nXXXs\nXsss'), 'up': solid('X'), 'west': solid('s'), 'east': solid('s'), 'down': solid('r')})]), side=s, light={'by': 'speed', 'glow': 1, 'beat': .5, 'floor': .35})

# ------------------------------------------------------------------------------------------------ tesla coil: a copper winding under a dome
d = Device('producer/block_tesla', 1, name='Tesla Coil').body(.8, 1.4)
d.states = ('facing4', 'active')
f = enamel(1)
sunk(f, 2, 2, 14, 13)
WIND = Face(24, 2).art(0, 0, 'DCCCCCCCDDDDDDDDEEEEEEFF\nFEEEEEEEFFFFFFFFFFFFFFFF')
for s in SIDES:
    d.face(s, f).recess(s, 2, 2, 14, 13, 1)
    d.fix(*on_side(s, [nbox(2, v, 14, v + 1, .2, 1, {'north': WIND, 'up': solid('C'), 'down': solid('F')}) for v in (2.25, 3.75, 5.25, 6.75, 8.25, 9.75, 11.25)]), side=s)
t = enamel(1, top=True)
sunk(t, 3, 3, 13, 13, 'h', 'i')
d.face('up', t).recess('up', 3, 3, 13, 13, 2)
d.fix(*on_side('up', [nbox(5, 5, 11, 11, 0, 2, {'north': disc(12, lambda r, a, x, y: None if r > 1 else 'D' if r > .75 else 'C' if (x + y) < 9 else 'D'), 'up': solid('E'), 'west': solid('E'), 'east': solid('F'), 'down': solid('F')})]), side='up')
d.part('corona', on_side('up', [nbox(3.5, 3.5, 12.5, 12.5, 1.2, 1.3, ring(18, .7, 'n', 'o', 9, .45))]), show='run', still=False, side='up', light={'glow': 1, 'beat': 3, 'floor': 0}, moves=[{'do': 'spin', 'axis': 'y', 'rate': 1.5, 'same': 9}])
d.puff('glint', (4, 16.4, 4), (12, 16.8, 12), rate=2, by='speed')
