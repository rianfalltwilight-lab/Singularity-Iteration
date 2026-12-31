"""What moves goods and fluids, what tends the fields, benches and hulls. Sides that do different things look different: a port is a
dark throat with the colour of what goes through it (blue in, green out for fluids; red in, yellow out for goods)."""
import math

from kit import *
from designs.classic import FIRE
from designs.process import classic, modern, slide, spin
from designs.quantum import reveal, ring


def many(id, name, tier=1, on='_on', kind='producer/block_', **body):
    d = Device(kind + id, tier, name=name, on=on)
    if body: d.body(**body)
    return d


def port(d, side, c, light, n=8, tier=1, depth=3, inner='j', cap=None):
    """A round throat with a coloured ring."""
    base = d.faces[side].copy() if side not in ('south',) else enamel(tier)
    a = 8 - n // 2
    q = base.copy()
    q.rect(a, a, a + n, a + n, inner)
    d.face(side, q).recess(side, a, a, a + n, a + n, depth)
    d.fix(*on_side(side, [porthole(a, a, n, c, light, base, .74)]), side=side)
    if cap:
        d.fix(*on_side(side, [cap]), side=side)


# ------------------------------------------------------------------------------------------------ fluids
CROSS = disc(10, lambda r, a, x, y: None if r > 1 else '1' if x in (4, 5) or y in (4, 5) else None)
for id, name, tier in (('fluid_distributor_elc', 'Fluid Distributor', 1), ('weighted_fluid_distributor_elc', 'Advanced Fluid Distributor', 2)):
    d = many(id, name, tier, up=.5, down=1)
    for s in FACES:
        port(d, s, '6' if s == 'north' else 'H', '9' if s == 'north' else 'I', tier=tier)
    d.turn('valve', [nbox(5.5, 5.5, 10.5, 10.5, 1.2, 1.6, CROSS)], (8, 8, 1.4), 'z', .5, same=4)
    if tier == 2:   # the weights: four beads around the throat
        f = d.faces['north']
        for x, y in ((2, 2), (13, 2)): f.put(x, y, 'I')
        f.put(2, 3, 'I').put(2, 4, 'I').put(13, 3, 'H')
        d.lamp(13, 14)
    else:
        d.lamp(13, 13)

d, f = classic('fluid_regulator_elc', 'Fluid Flow Regulator', up=.6, down=1)
d.fix(decal(4, 2, dial(8, 'VVVVVV99')))
needle(d, 'needle', 8, 6, 8, by='speed')
f.rect(4, 12, 12, 14, 'j').h_line(4, 12, 14, 'a').h_line(4, 12, 11, 'f')
d.recess('north', 4, 12, 12, 14, 1.5).lamp(13, 13)
f.rect(2, 13, 4, 14, 'B')
d.part('flow', [nbox(4, 12.3, 12, 13.7, .8, 1.4, {'north': Face(16, 3).art(0, 0, '7787778777877787\n8777877787778777\n7778777877787778')})], show='run', still=False)
for s in ('west', 'east'):
    port(d, s, '6', '9', 6)

# ------------------------------------------------------------------------------------------------ goods
CRATE = lines(8, 8, """
wwwwwwwy
wxyxxyxz
wxyxxyxz
wNBBBBNz
wxyxxyxz
wxyxxyxz
wxyxxyxz
yzzzzzzz""")
d = many('item_distributor_elc', 'Item Distributor', 1, on='')
for s in FACES:
    port(d, s, 's' if s == 'north' else 'B', 't' if s == 'north' else 'Y', depth=4)
    d.fix(*on_side(s, [nbox(6, 6, 10, 10, 1.5, 4, {'north': CRATE if s == 'north' else lines(8, 8, '\n'.join(['5' * 8, '4' * 8, 'h' * 8, 'g' * 8] * 2)), 'up': solid('w' if s == 'north' else '3'), 'west': solid('y' if s == 'north' else '5'), 'east': solid('y' if s == 'north' else '5'), 'down': solid('z' if s == 'north' else 'h')})]), side=s)

d = many('item_buffer_elc', 'Item Buffer', 1, up=.4, down=.6)
d.states = ('facing4', 'lit')
for s in SIDES:
    q = enamel(1)
    sunk(q, 3, 3, 13, 13)
    d.face(s, q).recess(s, 3, 3, 13, 13, 4)
    d.fix(*on_side(s, [nbox(3, 7.7, 13, 8.3, .5, 4, {'north': solid('2'), 'up': solid('1'), 'down': solid('5')})] +
                   [nbox(u, v, u + 3.6, v + 3.8, 1 + (i % 2) * .7, 4, {'north': CRATE, 'up': solid('w'), 'west': solid('y'), 'east': solid('z')}) for i, (u, v) in enumerate(((3.8, 3.9), (8.4, 3.9), (3.8, 9.2), (8.4, 9.2)))]), side=s)
hopper(d)

d = many('sorter_elc', 'Electric Sorter', 1, on='')
ARM = lines(16, 16, '\n'.join(['.' * 16] * 2 + ['..hhhhhh.hhhhh..', '..h....h.h...h..', '..h....h.h...h..'] + ['.' * 16] * 11))
COLORS = {'north': 'X', 'east': '7', 'south': 'H', 'west': 'A', 'up': 'M', 'down': 'R'}
for s in FACES:
    q = enamel(1, top=s in ('up', 'down'))
    sunk(q, 3, 3, 13, 13)
    c = COLORS[s]
    d.face(s, q).recess(s, 3, 3, 13, 13, 3)
    FLAP = Face(9, 9)
    for y in range(9):
        for x in range(9):
            FLAP.put(x, y, None if x + y > 8 else c if x + y == 8 or x + y == 7 else '3' if x == 0 or y == 0 else '4')
    d.fix(*on_side(s, [nbox(3, 3, 7.5, 7.5, .8, 1.2, FLAP), nbox(8.5, 3, 13, 7.5, .8, 1.2, FLAP.turn(1)), nbox(8.5, 8.5, 13, 13, .8, 1.2, FLAP.turn(2)), nbox(3, 8.5, 7.5, 13, .8, 1.2, FLAP.turn(3))]), side=s)

for id, name, c, light in (('lapis_reactor_coolant_injector', 'Reactor Coolant Injector (LZH)', '6', '8'), ('redstone_reactor_coolant_injector', 'Reactor Coolant Injector (RSH)', 's', 'X')):
    d = many(id, name, 2, up=.6, down=1)
    d.states = ('facing4', 'active')
    f = enamel(2)
    d.face('north', f)
    for u, v in ((3, 2), (9, 2), (3, 7), (9, 7)):
        sunk(f, u, v, u + 4, v + 4)
        d.recess('north', u, v, u + 4, v + 4, 3)
    f.rect(7, 2, 9, 11, 'c').rect(3, 6, 13, 7, 'c')
    for i, (u, v) in enumerate(((3, 2), (9, 2), (3, 7), (9, 7))):
        d.fix(nbox(u + .5, v + .5, u + 3.5, v + 3.5, 1.4, 3, {'north': lines(6, 6, f'.{c * 4}.\n{c}{light * 2}{c * 3}\n{c}{light}{c * 4}\n{c * 6}\n{c * 6}\n.{c * 4}.'), 'up': solid(c)}))
        d.part(f'needle_{i}', [nbox(u + 1.5, v + 1.5, u + 2.5, v + 2.5, 0, 1.6, {'north': solid('a'), 'up': solid('1'), 'west': solid('3'), 'east': solid('3'), 'down': solid('4')})], moves=[{**slide('z', 'sine', .8, 1), 'phase': (i % 2) / 2}])
    d.lamp(13, 14)

# ------------------------------------------------------------------------------------------------ fields
LEAF = lines(20, 8, """
....J.......I.......
...JI...J...HI...J..
.J..H..JI..IH...JI..
.HI.HIJH...HJI..H...
..HH.HH..I.HH.I.HI..
...HHH...HHHH.HHH...
....HG....GH...HG...
....GH....HG...GH...""")
SOIL = Face(20, 3).art(0, 0, 'yxyyxyyyxyyxyyxyyyxy\nzyzzyzzyzzzyzzyzzyzz\nzzzzzzzzzzzzzzzzzzzz')


def field(d, side, tool=None):
    q = enamel(1)
    sunk(q, 3, 3, 13, 11, 'i')
    d.face(side, q).recess(side, 3, 3, 13, 11, 5)
    d.fix(*on_side(side, [nbox(3, 9.5, 13, 11, 1, 5, {'north': SOIL, 'up': solid('y')}), nbox(3, 5.5, 13, 9.5, 2.4, 2.5, LEAF), nbox(3, 5, 13, 9, 3.8, 3.9, LEAF.flip())]), side=side)
    return q


d, _ = classic('matron_elc', 'Crop Manager', up=.8, down=1.4)
f = field(d, 'north')
f.rect(2, 13, 4, 14, 'B')
d.lamp(13, 13)
d.part('sprinkler', [nbox(6.5, 3, 9.5, 4, 1.2, 3.2, metal(6, 2, 'C', 'D', 'F')), nbox(7.4, 4, 8.6, 4.8, 1.6, 2.8, metal(2, 2, '1', '2', '4'))], moves=[slide('x', 'sine', 3, .3)])
d.puff('drip', (4, 11.6, 1), (12, 11.6, 3), way=(0, -1, 0), rate=3)
round_top(6, '6', '9', '7', dev=d, depth=2)

d = many('harvest_elc', 'Harvester', 1, up=.7, down=1.2)
SICKLE = disc(14, lambda r, a, x, y: None if r > 1 or r < .5 and r > .22 else '4' if r < .22 else (('a' if r > .85 else '2') if (a * 3) % 1 < .55 else None))
for s in SIDES:
    q = field(d, s)
    q.rect(2, 13, 4, 14, 'B')
    b = on_side(s, [nbox(4.5, 3.5, 11.5, 10.5, 1.0, 1.3, SICKLE)])
    c = on_side(s, (8, 9, 1.1))
    d.turn('sickle_' + s, b, c, 'z' if s in ('north', 'south') else 'x', .8 * (1 if s in ('north', 'west') else -1), same=3, side=s)
    d.lamp(13, 13, side=s)
hopper(d)

d, f = classic('terra_elc', 'Terraformer', up=2, down=4)
f.rect(3, 1, 13, 11, 'l')
d.recess('north', 3, 1, 13, 11, 4).lamp(13, 13)
d.fix(porthole(3, 1, 10, 'B', 'Y', 'c', .88), nbox(3, 1, 13, 11, 3.6, 3.7, Face(20, 20, 'k').art(3, 4, 'o').art(15, 6, 'm').art(5, 14, 'm').art(16, 15, 'o').art(10, 1, 'm')))
rng = np.random.default_rng(5)
STRIP = Face(32, 12, '7')
for cx, cy, r in ((5, 4, 3.2), (9, 7, 2.6), (18, 5, 3.6), (22, 8, 2.4), (28, 3, 2.2)):
    for y in range(12):
        for x in range(32):
            dx = min(abs(x - cx), 32 - abs(x - cx))
            if (dx * dx + (y - cy) ** 2) ** .5 < r + ((x * 7 + y * 5) % 3) * .35:
                STRIP.put(x, y, 'I' if (x + y) % 5 == 0 else 'H')
STRIP.h_line(0, 32, 0, 'a').h_line(0, 32, 11, 'a')
globe = [Face(4, 12) for _ in range(8)]
for i, g in enumerate(globe):
    g.a[:] = STRIP.a[:, i * 4:i * 4 + 4]
d.turn('globe', drum(16 - 9.0, 16 - 3.0, 8, 2.4 + .0, 2.0, [g for g in globe], 'y') , (8, 10, 2.4), 'y', .2)
d.fix(nbox(7.6, 2, 8.4, 3.2, 2, 2.8, metal(1, 2, 'Y', 'B', 'N')), nbox(6, 8.9, 10, 10.4, 1, 3.4, {**metal(8, 3, 'Y', 'B', 'N')}))

# ------------------------------------------------------------------------------------------------ futures machine: the ticker
d, _ = classic('future_elc', 'Futures Machine')
d.on_suffix = ''
f = d.faces['north']
sunk(f, 2, 2, 14, 9, 'l')
f.rect(2, 13, 4, 14, 'B')
d.recess('north', 2, 2, 14, 9, 1)
d.fix(nbox(2, 2, 14, 9, .8, .9, lines(24, 14, """
llllllllllllllllllllllll
lIlIIlIlllllXlXXlXllllol
lkkkkkkkkkkkkkkkkkkkkkkl
llllllllllllllllllllloll
llllllllllllllllllllonll
lkkkkkkkkkkkkoolkkkoknkl
llllllllllllonnollonlnll
llllllolllllnnnnoonnnnll
lkkkkonokkkonnnnnnnnnnkl
llllonnnollnnnnnnnnnnnll
llonnnnnnoonnnnnnnnnnnll
lonnnnnnnnnnnnnnnnnnnnml
lmmmmmmmmmmmmmmmmmmmmmml
llllllllllllllllllllllll""")))
f.h_line(5, 11, 11, 'k').h_line(5, 11, 12, 'a').h_line(5, 11, 10, 'f')
d.fix(nbox(6, 11.5, 10, 13.5, -.4, 0, {'north': lines(8, 4, 'VVVVVVVV\nVhhVhhhV\nVVVVVVVV\nVhhhhVVV'), 'up': solid('a'), 'west': solid('b'), 'east': solid('d'), 'down': solid('f')}))

# ------------------------------------------------------------------------------------------------ hulls, magnet, benches
for id, name, tier in (('machine_hull_basic', 'Basic Machine Hull', 1), ('machine_hull_advanced', 'Advanced Machine Hull', 2)):
    d = many(id, name, tier, on='')
    for s in FACES:
        q = enamel(tier, top=s in ('up', 'down'))
        sunk(q, 4, 3, 12, 11, 'i') if s in SIDES else sunk(q, 4, 4, 12, 12, 'i')
        for a in range(5, 12, 2):
            q.h_line(4, 12, a, 'h')
        if tier == 2 and s in SIDES: q.h_line(6, 10, 7, 'm').h_line(6, 10, 6, 'n')
        d.face(s, q)

d = many('magnetizer', 'Magnetizer', 1, on='')
MAG = Face(16, 16)
for s in SIDES:
    q = enamel(1)
    sunk(q, 4, 2, 12, 14)
    q.rect(3, 14, 13, 15, 'c').h_line(3, 13, 14, 'a')
    d.face(s, q).recess(s, 4, 2, 12, 14, 3)
    d.fix(*on_side(s, [nbox(4, 2, 12, 4.5, .8, 3, {'north': shaded(16, 5, 't', 's', 'r'), 'down': solid('r'), 'up': solid('t')}), nbox(4, 4.5, 6, 10, .8, 3, {'north': solid('s'), 'east': solid('r'), 'west': solid('t')}), nbox(10, 4.5, 12, 10, .8, 3, {'north': solid('s'), 'east': solid('r'), 'west': solid('t')}),
                       nbox(4, 10, 6, 12.5, .8, 3, metal(4, 5)), nbox(10, 10, 12, 12.5, .8, 3, metal(4, 5))] + [nbox(4, v, 12, v + .7, 1.6, 2.4, metal(16, 2, 'D', 'E', 'F')) for v in (5.4, 6.8, 8.2)]), side=s)

d = many('industrial_workbench', 'Industrial Workbench', 1, on='')
t = enamel(1, top=True)
t.rect(2, 2, 14, 14, 'x')
for i in (2, 5, 6, 9, 10, 13): t.h_line(2, 14, i, 'y') if i in (5, 9) else None
for i in (2, 6, 10): t.v_line(i, 2, 14, 'y').h_line(2, 14, i, 'y')
for y in range(3):
    for x in range(3): t.rect(3 + x * 4, 3 + y * 4, 6 + x * 4, 6 + y * 4, 'w' if (x + y) % 2 else 'x')
t.rect(14, 2, 15, 14, 'd').h_line(2, 14, 14, 'd')
d.face('up', t)
f = enamel(1)
sunk(f, 2, 2, 14, 6, 'j')
d.recess('north', 2, 2, 14, 6, 3)
for y in (8, 11):
    f.rect(2, y, 14, y + 3, 'b').h_line(2, 14, y + 2, 'e').v_line(13, y, y + 3, 'd').rect(6, y + 1, 10, y + 2, 'B')
d.face('north', f)
d.fix(nbox(3, 2.6, 4, 5.6, 1, 2, metal(2, 6, 'X', 's', 'r')), nbox(3.2, 2, 3.8, 2.6, 1.2, 1.8, solid('1')), nbox(5, 3, 8, 3.8, 1, 2, metal(6, 2)), nbox(6, 3.8, 7, 5.8, 1, 2, metal(2, 4, 'w', 'x', 'y')),
      nbox(9, 2.4, 10, 5.6, 1, 2, metal(2, 6)), nbox(11, 2.4, 12, 5.6, 1, 2, metal(2, 6, 'Y', 'B', 'N')))

d = many('batch_crafter', 'Batch Crafter', 2, up=.5, down=.9)
f = enamel(2)
sunk(f, 3, 1, 13, 11)
for s in SIDES:
    d.face(s, f).recess(s, 3, 1, 13, 11, 3)
    for i in range(9):
        u, v = 3.5 + (i % 3) * 3.2, 1.5 + i // 3 * 3.2
        d.fix(*on_side(s, [nbox(u, v, u + 2.6, v + 2.6, 2, 3, {'north': shaded(5, 5, 'x', 'w', 'y'), 'up': solid('w')})]), side=s)
    heads = [nbox(3.8 + (i % 3) * 3.2, 1.8 + i // 3 * 3.2, 5.8 + (i % 3) * 3.2, 3.8 + i // 3 * 3.2, .4, 1.2, {'north': lines(4, 4, 'a112\n1223\n1223\n2334'), 'up': solid('1'), 'west': solid('3'), 'east': solid('3'), 'down': solid('4')}) for i in range(9)]
    ax = {'north': ('z', 1), 'south': ('z', -1), 'west': ('x', 1), 'east': ('x', -1)}[s]
    d.part('press_' + s, on_side(s, heads), moves=[slide(ax[0], 'press', .8 * ax[1], .8)], side=s)
    d.lamp(13, 14, side=s)
t = enamel(2, top=True)
for y in range(3):
    for x in range(3): sunk(t, 4 + x * 3, 4 + y * 3, 6 + x * 3, 6 + y * 3, 'i', None)
d.face('up', t)
