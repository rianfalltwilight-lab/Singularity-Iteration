"""Heat and steam, and the second generation of the processing machines. The second generation parts housing and base by a seam and
carries a slit of light where the first has its plate; its mechanisms are closer and do more in one stroke."""
import math

from kit import *
from designs.classic import FIRE
from designs.process import classic, modern, slide, spin, saw

# ------------------------------------------------------------------------------------------------ advanced macerator: planets
d, f = modern('powder_advanced_elc', 'Advanced Macerator', up=1.8, down=4)
f.rect(3, 1, 13, 11, 'j')
d.recess('north', 3, 1, 13, 11, 4).lamp(13, 14)
d.fix(porthole(3, 1, 10, 'g', '4', 'c', .84))
d.fix(nbox(3, 1, 13, 11, 3.6, 3.8, disc(20, lambda r, a, x, y: '4' if r > .72 and (a * 24) % 1 < .5 else 'h' if r > .62 else 'i')))
STONE = disc(9, lambda r, a, x, y: None if r > 1.05 else 'B' if r < .25 else '1' if (a * 5 + r * .5) % 1 < .4 else '4' if r > .75 else '3')
for i in range(3):
    a = math.tau * (i / 3 + .25)
    cx, cy = 8 + 2.7 * math.cos(a), 10 + 2.7 * math.sin(a)
    d.part(f'planet_{i}', [Box((cx - 2.1, cy - 2.1, 1.6), (cx + 2.1, cy + 2.1, 2.6), {'north': STONE})], pivot=(cx, cy, 2),
           moves=[spin(-1.5, same=5), {**spin(.5, same=3), 'pivot': [8, 10, 2]}])
d.turn('sun', [nbox(6.6, 4.6, 9.4, 7.4, 1.2, 3, gear(6, 6, 'B', 'N', 'Y', 'h'))], (8, 10, 2), 'z', .5, same=3)
hopper(d, tier=2)

# ------------------------------------------------------------------------------------------------ advanced compressor: from four sides
d, f = modern('compressor_advanced_elc', 'Advanced Compressor', up=.6, down=1.2)
sunk(f, 3, 1, 13, 11)
d.recess('north', 3, 1, 13, 11, 4).lamp(13, 14)
JAW = Face(8, 4).art(0, 0, '11111111\n12222223\n.122223.\n.444444.')
for name, box, axis, amount in (('top', (6, 1, 10, 3.6), 'y', -1.4), ('low', (6, 8.4, 10, 11), 'y', 1.4), ('left', (3, 4, 5.6, 8), 'x', -1.4), ('right', (10.4, 4, 13, 8), 'x', 1.4)):
    face = {'top': JAW, 'low': JAW.turn(2), 'left': JAW.turn(3), 'right': JAW.turn(1)}[name]
    side = {'top': 'down', 'low': 'up', 'left': 'west', 'right': 'east'}[name]
    d.part('jaw_' + name, [nbox(*box, 1, 3, {'north': face, side: solid('5')})], moves=[slide(axis, 'press', amount, .6)])
d.fix(nbox(4.4, 2.4, 5.4, 3.4, 1.6, 3, solid('B')), nbox(10.6, 2.4, 11.6, 3.4, 1.6, 3, solid('B')), nbox(4.4, 8.6, 5.4, 9.6, 1.6, 3, solid('B')), nbox(10.6, 8.6, 11.6, 9.6, 1.6, 3, solid('B')))
d.part('core', [nbox(7, 5, 9, 7, 1.4, 2.8, {'north': lines(4, 4, 'aoon\nonnn\nonnm\nnnmm')})], show='run', still=False, light={'glow': 1, 'beat': .6, 'curve': 'press', 'floor': .35})

# ------------------------------------------------------------------------------------------------ advanced metal former: four rolls
d, f = modern('metal_former_advanced', 'Advanced Metal Former', up=1, down=2.2)
sunk(f, 2, 1, 14, 11)
d.recess('north', 2, 1, 14, 11, 5).lamp(13, 14)
BIG = [Face(24, 3, c).v_line(0, 0, 3, '5').v_line(23, 0, 3, '5') for c in '34453445']
FINE = [Face(24, 2, c).v_line(0, 0, 2, 'N').v_line(23, 0, 2, 'N') for c in '1a213121']
for name, v, r, way, tex in (('big_a', 2.4, 1.6, 1, BIG), ('fine_a', 4.7, .9, -1, FINE), ('fine_b', 7.3, .9, 1, FINE), ('big_b', 9.6, 1.6, -1, BIG)):
    d.turn(name, drum(2.7, 13.3, 16 - v, 2.6, r, tex), (8, 16 - v, 2.6), 'x', .5 * way * (2 if r < 1 else 1), same=2)
d.part('sheet', [nbox(3, 5.7, 13, 6.3, .2, 5, {'north': solid('a'), 'up': solid('a'), 'down': solid('a')})], show='run', still=False, light={'by': 'speed', 'ramp': ['8a4a2a', 'ffb648', 'ffe9b0'], 'glow': .8})
d.fix(*[nbox(u, 1, u + .8, 11, .8, 5, metal(2, 20, '3', '4', '5')) for u in (2, 13.2)])

# ------------------------------------------------------------------------------------------------ induction furnace: a billet in a coil
d, f = modern('induction_elc', 'Induction Furnace', up=.6, down=1, warm=4, cool=12)
sunk(f, 3, 1, 13, 11)
d.recess('north', 3, 1, 13, 11, 5).lamp(13, 14)
d.part('billet', [nbox(6, 1.8, 10, 10.4, 2, 4, {'north': shaded(8, 17, 'b', 'a', 'c'), 'up': solid('a')})], light={'by': 'heat', 'ramp': HEAT, 'glow': .9})
d.fix(*[nbox(4.4, v, 11.6, v + .9, 1, 1.8, {'north': Face(14, 2).art(0, 0, 'ECCCCCCCCDDDDE\nFEEEEEEEEEEFFF'), 'up': solid('C'), 'down': solid('F')}) for v in (2, 4, 6, 8, 10)])
d.fix(nbox(3.4, 1, 4.4, 11, 1.8, 2.8, metal(2, 20, 'D', 'E', 'F')), nbox(11.6, 1, 12.6, 11, 1.8, 2.8, metal(2, 20, 'D', 'E', 'F')))
d.part('halo', [nbox(3, 1, 13, 11, 4.8, 4.9, disc(20, lambda r, a, x, y: 't' if r < .55 else 's' if r < .8 else 'r' if r < 1 else 'q'))], show='hot', light={'by': 'heat', 'glow': .7})
grille(d, 4, 12, (4, 6, 8, 10), tier=2)


# ------------------------------------------------------------------------------------------------ blast furnaces
def pool(d, u0, u1, v, z0=.6, z1=3.8, still=True):
    n = int(u1 - u0)
    w = Face(n, 1)
    t = Face(n, 3)
    for x in range(n):
        w.put(x, 0, 'uvtu'[x % 4])
        for y in range(3): t.put(x, y, 'uvVutv'[(x * 2 + y * 3) % 6])
    d.part('iron', [nbox(u0, v, u1, v + .9, z0, z1, {'north': w, 'up': t})], show='hot', still=still, light={'by': 'heat', 'ramp': HEAT, 'glow': 1})


d, f = classic('blast_furnace', 'Blast Furnace', up=2.5, down=5, warm=9, cool=20)
f.rect(3, 2, 13, 14, 'j').h_line(3, 13, 14, 'a')
f.rect(2, 13, 3, 14, 'c').put(3, 13, 'j')
d.face('north', f).recess('north', 3, 2, 13, 14, 5).lamp(14, 13)
BRICK = Face(20, 24, 'E')
for y in range(24):
    for x in range(20):
        BRICK.put(x, y, 'F' if y % 4 == 3 or (x + (y // 4 % 2) * 3) % 6 == 5 else 'D' if (x // 6 + y // 4 * 2) % 5 == 0 else 'E')
d.fix(arch(3, 2, 13, 14, 9), nbox(3, 2, 13, 14, 4.7, 4.9, BRICK))
d.fix(nbox(3, 12.8, 13, 14, .4, 4.6, {'north': solid('4'), 'up': solid('h')}))
d.part('fire', [nbox(3, 4, 13, 12.8, 4, 4.1, FIRE), nbox(4, 7, 12, 12.8, 2.6, 2.7, FIRE)], show='run', light={'glow': 1})
pool(d, 4, 12, 11.9)
round_top(8, '4', '1', 'j', dev=d, depth=4)
d.puff('smoke', (6, 16.2, 6), (10, 16.2, 10), rate=5)

d, f = modern('blast_furnace_advanced', 'Advanced Blast Furnace', up=2, down=4.5, warm=7, cool=18)
f.rect(2, 1, 10, 11, 'j')
f.h_line(2, 10, 11, 'a')
f.rect(12, 2, 14, 11, 'h').v_line(14, 2, 12, 'a').h_line(12, 14, 11, 'a').v_line(11, 2, 11, 'f').h_line(12, 14, 1, 'f')
d.recess('north', 2, 1, 10, 11, 5).recess('north', 12, 2, 14, 11, 1).lamp(13, 14)
d.fix(arch(2, 1, 10, 11, 8), nbox(2, 1, 10, 11, 4.7, 4.9, BRICK))
d.fix(nbox(2, 5.4, 4, 6.6, 1.4, 3, metal(3, 2, 'C', 'D', 'F')), nbox(8, 5.4, 10, 6.6, 1.4, 3, metal(3, 2, 'C', 'D', 'F')), nbox(2, 10.2, 10, 11, .4, 4.6, {'north': solid('4'), 'up': solid('h')}))
d.part('fire', [nbox(2, 3, 10, 10.2, 4, 4.1, FIRE), nbox(3, 5, 9, 10.2, 2.2, 2.3, FIRE)], show='run', light={'glow': 1})
pool(d, 3, 9, 9.4)
d.part('mercury', [nbox(12.5, 2.5, 13.5, 10.5, .5, .9, {'north': Face(2, 1).art(0, 0, 'tX')})], pivot=(3, 5.5, 0), moves=[{'do': 'grow', 'axis': 'y', 'by': 'heat', 'from': .12, 'to': 1}])
round_top(8, '4', '1', 'j', tier=2, dev=d, depth=4)
d.puff('smoke', (6, 16.2, 6), (10, 16.2, 10), rate=3)

d, f = modern('blast_furnace_elc', 'Electric Arc Furnace', up=.8, down=1.4, warm=4, cool=14)
sunk(f, 2, 1, 14, 11)
d.recess('north', 2, 1, 14, 11, 5).lamp(13, 14)
POLE = Face(3, 12).art(0, 0, '\n'.join(['4gh'] * 9 + ['5gh', 'Egh', 'uth']))
for i, u in enumerate((4.2, 7.2, 10.2)):
    d.part(f'pole_{i}', [nbox(u, 1, u + 1.6, 7.2, 1.8, 3.4, {'north': POLE, 'down': solid('u'), 'west': solid('g'), 'east': solid('h')})], moves=[{**slide('y', 'sine', -.5, .5), 'phase': i / 3}])
    d.part(f'arc_{i}', [nbox(u + .3, 6.6 + .4, u + 1.3, 8.8, 2.3, 2.4, lines(3, 5, '.o.\n.ao\noa.\n.ao\noa.'))], show='run', still=False, light={'glow': 1, 'beat': 2 + i * .5, 'floor': .1}, moves=[{'do': 'shake', 'axis': 'x', 'amount': .25, 'rate': 7}])
d.fix(nbox(2, 1, 14, 2, .8, 4.4, metal(24, 2, 'D', 'E', 'F')), nbox(2.6, 8.8, 3.8, 11, .8, 4.6, metal(2, 4, '3', '4', '5')), nbox(12.2, 8.8, 13.4, 11, .8, 4.6, metal(2, 4, '3', '4', '5')), nbox(3.8, 9.8, 12.2, 11, .8, 4.6, {'north': shaded(16, 3, '3', '4', '5'), 'up': solid('h')}))
pool(d, 3.8, 12.2, 9, .9, 4.5)
d.puff('spark', (5, 8, 1), (11, 8, 1), way=(0, .6, -1), rate=2, by='speed')
grille(d, 4, 12, (4, 6, 8, 10), tier=2)

# ------------------------------------------------------------------------------------------------ oil refinery: a column and its fractions
d, f = classic('oil_refinery_elc', 'Oil Refinery', up=2, down=3, warm=6)
sunk(f, 3, 1, 8, 14, 'j')
d.recess('north', 3, 1, 8, 14, 3).lamp(13, 13)
f.rect(2, 13, 4, 14, 'c').v_line(3, 1, 14, 'k').v_line(2, 0, 15, 'e')
LAYERS = [('V', 'B', 'v'), ('u', 't', 'v'), ('F', 'z', 'E'), ('g', 'j', 'h')]
OIL = bubbles('crude', 'g', 'h', 'j', None, 16, 16, 12, 8, 4)
for fr in OIL.frames:
    for y in range(16):
        c = LAYERS[y // 4]
        for x in range(16):
            was = tuple(fr.a[y, x][:3])
            fr.put(x, y, c[2] if was == tuple(rgb('h')) else c[1] if was == tuple(rgb('j')) else c[0])
d.fix(nbox(3, 2, 8, 14, 2.2, 2.3, OIL))
d.fix(*[nbox(3, v, 8, v + .6, .8, 2.2, {'north': solid('3'), 'up': solid('2'), 'down': solid('5')}) for v in (4.7, 7.7, 10.7)])
for v, c in ((4, 'V'), (7, 'u'), (10, 'F')):
    d.fix(nbox(8, v, 11, v + 1, -.0, .5, {}), nbox(9.5, v, 12.5, v + 1, -.35, 0, {**metal(6, 2, 'D', 'E', 'F')}), nbox(12.5, v - .25, 13.5, v + 1.25, -.5, 0, metal(2, 3, 'Y', 'B', 'N')))
    d.fix(decal(10, v + .25, solid(c, 3, 1), -.35))
round_top(6, '4', '1', 'j', dev=d, depth=4)
d.puff('steam', (7, 16.2, 7), (9, 16.2, 9), rate=2)

# ------------------------------------------------------------------------------------------------ steam: boiler, engine, repressurizer
WATER = bubbles('boiler', '7', '9', '6', '8', 16, 16, 12, 2, 12, 2)
d, f = classic('steam_generator', 'Steam Boiler', up=2, down=4, warm=6)
f.rect(2, 4, 10, 12, 'j')
d.recess('north', 2, 4, 10, 12, 3).lamp(13, 13)
f.rect(2, 13, 4, 14, 'B')
d.fix(porthole(2, 4, 8, 'E', 'C', 'c', .8), nbox(2, 7, 10, 12, 2, 2.1, WATER), nbox(2, 4, 10, 12, 2.8, 2.9, solid('i')))
d.fix(decal(10.5, 1.5, dial(4, 'VVVAX')))
needle(d, 'needle', 12.5, 3.5, 4, by='heat')
f.v_line(12, 7, 12, '6').v_line(11, 6, 12, 'f').v_line(13, 6, 13, 'b').h_line(12, 13, 6, 'f').h_line(12, 13, 12, 'a')
f.h_line(3, 9, 2, 'E')
round_top(6, 'E', 'C', 'j', dev=d, depth=4)
d.puff('steam', (6.5, 16.2, 6.5), (9.5, 16.2, 9.5), rate=5)

WHEEL = disc(18, lambda r, a, x, y: None if r > 1 else '3' if r > .86 else '4' if r > .74 else ('B' if r < .2 else '2' if r < .32 else '3' if abs((a * 6) % 1 - .5) < .13 else None))
d, f = classic('steam_kinetic_generator', 'Steam Engine', up=2.2, down=5)
sunk(f, 1, 2, 15, 12)
d.recess('north', 1, 2, 15, 12, 5).lamp(13, 13)
d.turn('wheel', [nbox(5.5, 2.5, 14.5, 11.5, 2.4, 3.2, WHEEL), nbox(9.6, 3.6, 10.4, 4.4, 1.4, 2.4, solid('Y'))], (6, 9, 2.8), 'z', .75, blur=None)
d.fix(nbox(1, 5.6, 4.6, 8.4, .8, 3.6, {**metal(7, 6, 'C', 'D', 'F'), 'east': solid('E')}), nbox(1, 5, 2, 9, .6, 3.8, metal(2, 8, 'Y', 'B', 'N')))
d.part('rod', [nbox(4, 6.6, 7.4, 7.4, 1.6, 2.2, metal(7, 2, '1', '2', '4'))], pivot=(12, 9, 1.8), moves=[{**slide('x', 'sine', 1.4, .75), 'phase': .25}])
round_top(6, 'E', 'C', 'j', dev=d, depth=3)
d.puff('steam', (6.5, 16.2, 6.5), (9.5, 16.2, 9.5), rate=4)

d, f = classic('steam_repressurizer', 'Steam Repressurizer', up=1, down=2)
sunk(f, 2, 7, 14, 12)
d.recess('north', 2, 7, 14, 12, 4).lamp(13, 13)
d.fix(decal(5, 1, dial(6, 'VVVVVAXX')))
needle(d, 'needle', 8, 4, 6)
for i, u in enumerate((3, 6.4, 9.8)):
    d.fix(nbox(u, 9.6, u + 3, 12, .8, 3.6, {**metal(6, 5, 'C', 'D', 'F'), 'up': solid('E')}))
    d.part(f'piston_{i}', [nbox(u + .3, 8, u + 2.7, 9, 1, 3.4, {**metal(5, 2, '1', '2', '4')}), nbox(u + 1, 9, u + 2, 11, 1.6, 2.6, metal(2, 4, '1', '2', '3'))], moves=[{**slide('y', 'sine', -.7, .9), 'phase': i / 3}])
round_top(6, 'E', 'C', 'j', dev=d, depth=3)
d.puff('steam', (6.5, 16.2, 6.5), (9.5, 16.2, 9.5), rate=3)
