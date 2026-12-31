"""Processing. Each machine shows its own work: what goes in, what acts on it. Classic ones in the rolled casing, the later ones with a seam
above the base."""
from kit import *


def spin(rate, axis='z', **k): return {'do': 'spin', 'axis': axis, 'rate': rate, **k}
def slide(axis, curve, amount, rate, **k): return {'do': 'slide', 'axis': axis, 'curve': curve, 'amount': amount, 'rate': rate, **k}


def classic(id, name, **body):
    d = Device('producer/block_' + id, 1, name=name).body(**body)
    f = enamel()
    plate(f, 2, 13, 2)
    d.face('north', f)
    return d, f


def modern(id, name, **body):
    """Second generation: a base below a seam, a slit of light in it instead of the brass plate."""
    d = Device('producer/block_' + id, 2, name=name).body(**body)
    f = enamel(2)
    f.h_line(2, 6, 14, 'h')
    d.face('north', f)
    d.part('slit', [nbox(2, 14, 6, 15, -.02, 0, solid('n'))], show='run', light={'by': 'speed', 'glow': 1, 'beat': .5, 'floor': .55})
    return d, f


# ------------------------------------------------------------------------------------------------ extractor: a worm in a glass tube, a tap
d, f = classic('extractor_elc', 'Extractor', up=1.2, down=2)
sunk(f, 5, 1, 11, 9, 'i')
f.rect(4, 11, 12, 15, 'j').h_line(4, 12, 11, 'k').h_line(4, 12, 10, 'f').v_line(12, 11, 15, 'b')
d.recess('north', 5, 1, 11, 9, 4).recess('north', 4, 11, 12, 15, 4).lamp(13, 13)
d.fix(nbox(5, 1, 11, 2, .6, 3.6, {**metal(12, 2, 'Y', 'B', 'N')}), nbox(5, 8, 11, 9, .6, 3.6, {**metal(12, 2, 'Y', 'B', 'N')}))
d.turn('worm', drum(8, 14, 2.2, 8, 1.9, screw(2.0, 12), 'y'), (8, 11, 2.2), 'y', .6)
d.fix(nbox(7, 9.5, 9, 12, 1.4, 3, {**metal(4, 5, 'D', 'E', 'F'), 'down': solid('k')}), nbox(6.5, 10.6, 9.5, 11.4, .8, 3.2, {**metal(6, 2, 'C', 'D', 'F')}))
d.part('drop', [nbox(7.6, 11.6, 8.4, 12.4, 1.8, 2.4, {'north': solid('v')})], show='run', still=False, moves=[slide('y', 'saw', -2.8, 1.2)])
d.fix(nbox(5.5, 14.2, 10.5, 15, .8, 3.4, {'north': solid('2'), 'up': Face(10, 5, '3').rect(1, 1, 9, 4, 'N')}))
round_top(6, 'B', 'Y', 'j', dev=d)

# ------------------------------------------------------------------------------------------------ recycler: a mouth full of teeth
d, f = classic('recycler_elc', 'Recycler', up=1, down=2.2)
sunk(f, 2, 2, 14, 8)
d.recess('north', 2, 2, 14, 8, 5).lamp(13, 13)


def teeth(k, w=24):
    s = Face(w, 3, '5')
    for x in range(0, w, 4):
        on = (x // 4 * 2 + k) % 4
        s.rect(x, 0, x + 3, 3, '1' if on == 0 else '3')
        s.v_line(x + 2, 0, 3, '2' if on == 0 else '4').v_line(x + 3, 0, 3, 'i')
    return s


for name, y, z, way in (('upper', 3.4, 2.6, 1), ('lower', 6.7, 2.2, -1)):
    d.turn(name, drum(2, 14, 16 - y, z, 1.75, [teeth(k if way > 0 else -k) for k in range(8)]), (8, 16 - y, z), 'x', .5 * way, same=2)
ARROWS = Face(12, 10).art(0, 0, """
....HHH.....
...HHHHH.H..
...HH.HHHH..
......HHHH..
.H.....HHH..
HHHH........
HHH..H...HH.
.HH.HHHHHHH.
.HHHHHHHHH..
....HH......""")
d.fix(decal(5, 9, ARROWS))
hopper(d)

# ------------------------------------------------------------------------------------------------ canner: tins go by below a nozzle
d, f = classic('canner_elc', 'Canning Machine', up=.8, down=1.2)
sunk(f, 2, 2, 14, 11)
d.recess('north', 2, 2, 14, 11, 9).lamp(13, 13)
TIN = lines(6, 6, """
122223
499895
898887
988887
788776
233334""")
d.part('tins', [nbox(8 + x - 1.3, 7, 8 + x + 1.3, 10, z - 1.3, z + 1.3, {'north': TIN, 'south': TIN, 'up': Face(6, 6, '3').rect(1, 1, 5, 5, '7'), 'west': TIN, 'east': TIN})
                for x, z in ((0, 1.6), (3, 4.6), (0, 7.6), (-3, 4.6))], pivot=(8, 7, 4.6), moves=[{'do': 'spin', 'axis': 'y', 'curve': 'index', 'amount': .25, 'rate': .6}])
d.fix(nbox(2, 10, 14, 11, .3, 8.8, {'north': Face(24, 2).art(0, 0, '333333333333333333333333\n5h5h5h5h5h5h5h5h5h5h5h5h'), 'up': solid('4')}), nbox(6.4, 2, 9.6, 3.4, .5, 2.7, metal(6, 3, 'D', 'E', 'F')))
d.part('nozzle', [nbox(7.2, 2.6, 8.8, 4.8, .8, 2.4, metal(3, 4, 'C', 'D', 'E')), nbox(7.6, 4.8, 8.4, 5.5, 1.2, 2, {'north': solid('F')})], moves=[slide('y', 'dip', -1.2, .6)])
round_top(6, 'E', 'C', '7', dev=d, depth=1)

# ------------------------------------------------------------------------------------------------ metal former: a sheet between two rolls
ROLLER = [Face(24, 3, c).v_line(0, 0, 3, '5').v_line(23, 0, 3, '5').v_line(1, 0, 3, '4').v_line(22, 0, 3, '4') for c in '12321232']


def mill(d, rows, z, rate=.6, x0=2, x1=14):
    for i, (v, r, way) in enumerate(rows):
        d.turn('roll_%d' % i, drum(16 - x1 + .7, 16 - x0 - .7, 16 - v, z, r, ROLLER), (8, 16 - v, z), 'x', rate * way * 1.0, same=2)


d, f = classic('metal_former', 'Metal Former', up=1, down=1.8)
sunk(f, 2, 2, 14, 11)
d.recess('north', 2, 2, 14, 11, 5).lamp(13, 13)
mill(d, ((4.1, 2, -1), (8.9, 2, 1)), 2.8)
d.part('sheet', [nbox(4, 6.2, 12, 6.8, .2, 5, {'north': solid('C'), 'up': Face(8, 5).art(0, 0, 'DDDCDDDD\nDCDDDDCD\nDDDDCDDD\nDDCDDDDD\nCCCCCCCC'), 'down': solid('E')})], show='run', still=False)
d.fix(*[nbox(u, 2, u + 1, 11, .8, 5, metal(2, 18, '3', '4', '5')) for u in (2, 13)])


# ------------------------------------------------------------------------------------------------ ore washer: a drum with water in it
d, f = classic('washer_elc', 'Ore Washing Plant', up=1.4, down=2.6)
f.rect(3, 1, 13, 11, 'j')
slots(f, 6, 10, (12,), 'g')
d.recess('north', 3, 1, 13, 11, 4).lamp(13, 13)
d.fix(porthole(3, 1, 10, '4', '1', 'c', .8))
SIEVE = disc(18, lambda r, a, x, y: None if r > 1.03 else '4' if r > .9 else ('i' if (x % 3 == 1 and y % 3 == 1) else '3' if abs((a * 3) % 1 - .5) < .07 else '5') if r > .25 else '2')
d.turn('drum', [nbox(3.5, 1.5, 12.5, 10.5, 3.2, 3.6, SIEVE)], (8, 10, 3), 'z', .55, same=3)
WAVE = Face(28, 9, '7')
for x in range(28):
    t = [1, 0, 0, 1, 2, 2, 2][x % 7]
    for y in range(9):
        WAVE.put(x, y, None if y < t else '9' if y == t else '8' if y == t + 1 else '7' if (x + y * 3) % 9 else '6')
d.part('water', [nbox(1, 6.4, 15, 10.9, 1.4, 1.5, WAVE)], moves=[slide('x', 'wave', 1.6, .55), slide('y', 'sine', .7, 1.1)])
round_top(6, '4', '1', '7', dev=d, depth=2)

# ------------------------------------------------------------------------------------------------ centrifuge: six tubes and a thermometer
d, f = classic('centrifuge_elc', 'Thermal Centrifuge', up=3.5, down=6, warm=8, cool=16)
f.rect(1, 1, 11, 11, 'j')
f.rect(12, 2, 14, 11, 'h').v_line(14, 2, 12, 'a').h_line(12, 14, 11, 'a').v_line(11, 2, 11, 'f').h_line(12, 14, 1, 'f')
d.recess('north', 1, 1, 11, 11, 4).recess('north', 12, 2, 14, 11, 1).lamp(13, 13)
d.fix(porthole(1, 1, 10, 'g', '4', 'c', .8))


def rotor(r, a, x, y):
    k = (a * 6) % 1
    if r > .98: return None
    if r < .18: return '1'
    if r < .34: return 'B' if (x + y) < 17 else 'N'
    if abs(k - .5) < (.2 if r > .6 else .1): return ('C' if r > .84 else 'D' if r > .72 else 'E') if r > .6 else '2'
    return '5' if r < .52 else None


TUBES = disc(18, rotor)
d.turn('rotor', [nbox(1.5, 1.5, 10.5, 10.5, 1.8, 2.4, TUBES)], (10, 10, 2), 'z', 3.2, same=6, blur=[nbox(1.5, 1.5, 10.5, 10.5, 1.8, 2.4, smear(TUBES))])
d.fix(nbox(1, 1, 11, 11, 3.8, 3.9, disc(20, lambda r, a, x, y: 'i' if r < .5 else 'h' if r < .8 else 'i')))
d.part('mercury', [nbox(12.5, 2.5, 13.5, 10.5, .5, .9, {'north': Face(2, 1).art(0, 0, 'tX')})], pivot=(3, 5.5, 0), moves=[{'do': 'grow', 'axis': 'y', 'by': 'heat', 'from': .12, 'to': 1}])
grille(d)

# ------------------------------------------------------------------------------------------------ fermenter: a green vessel
GREEN = bubbles('brew', 'H', 'J', 'G', 'I', 16, 16, 16, 4, 8)
d, f = classic('fermenter_elc', 'Fermenter', up=2, down=3)
sunk(f, 4, 1, 12, 12, 'j')
d.recess('north', 4, 1, 12, 12, 4).lamp(13, 13)
d.fix(nbox(4, 1, 12, 12, 3.9, 3.95, Face(8, 11, 'i')), nbox(4, 1, 12, 2.2, .4, 3.8, metal(16, 2, 'Y', 'B', 'N')), nbox(4, 11, 12, 12, .4, 3.8, metal(16, 2, 'D', 'E', 'F')))
d.fix(nbox(4, 4.4, 12, 11, 2.6, 2.7, GREEN))
d.turn('paddle', [nbox(7.6, 2, 8.4, 11, 2.0, 2.4, metal(1, 9)), nbox(5.4, 7.6, 10.6, 8.6, 2, 2.4, metal(10, 2)), nbox(5.4, 9.6, 10.6, 10.4, 2, 2.4, metal(10, 2))], (8, 8, 2.2), 'y', .35, same=2)
round_top(8, 'E', 'C', 'G', dev=d, depth=2)

# ------------------------------------------------------------------------------------------------ electrolyzer: two tubes, two poles
BLUE = bubbles('electrolyte', '7', '9', '6', '8', 8, 16, 14, 9, 6)
d, f = classic('electrolyzer_elc', 'Electrolyzer', up=.5, down=.8)
for u in (2, 10):
    sunk(f, u, 2, u + 4, 11, 'j')
    d.recess('north', u, 2, u + 4, 11, 3)
f.rect(7, 4, 9, 5, 'X').rect(7, 9, 9, 10, '7')
d.fix(decal(7, 3, lines(4, 4, '.XX.\nXXXX\nXXXX\n.XX.')), decal(7, 8, lines(4, 4, '....\n7777\n7777\n....')))
f.rect(7, 4, 9, 5, 'c').rect(7, 9, 9, 10, 'c')
d.lamp(13, 13)
for u in (2, 10):
    d.fix(nbox(u, 4, u + 4, 11, 2, 2.1, BLUE), nbox(u + 1.6, 2, u + 2.4, 10, 1.4, 1.8, metal(1, 8, 'C', 'D', 'E') if u == 2 else metal(1, 8, '3', '4', '5')), nbox(u, 2, u + 4, 3, .4, 2.9, metal(8, 2, 'Y', 'B', 'N')))
d.part('arc', [nbox(u + 1.2, 4.4, u + 2.8, 10.4, 1.9, 1.95, solid('9')) for u in (2, 10)], show='run', light={'glow': 1, 'beat': 1.5, 'floor': .3}, still=False)


# ------------------------------------------------------------------------------------------------ pump: an impeller, a valve wheel on top
d, f = classic('pump_elc', 'Pump', up=.8, down=2)
f.rect(4, 2, 12, 10, 'j')
f.rect(6, 12, 10, 14, 'h').h_line(6, 10, 11, 'f').h_line(6, 10, 14, 'a').v_line(5, 11, 14, 'e').v_line(10, 12, 15, 'b')
d.recess('north', 4, 2, 12, 10, 4).lamp(13, 13)
d.fix(porthole(4, 2, 8, 'E', 'C', 'c', .78), nbox(4, 2, 12, 10, 3.6, 3.8, bubbles('stream', '7', '9', '6', '8', 16, 16, 12, 7, 9, 2)))
IMP = disc(14, lambda r, a, x, y: None if r > 1 else 'C' if r < .2 else 'D' if r < .34 else ('1' if (a * 5 + r * .8) % 1 < .28 else '3' if (a * 5 + r * .8) % 1 < .42 else None))
d.turn('impeller', [nbox(4.5, 2.5, 11.5, 9.5, 2, 2.6, IMP)], (8, 10, 2.2), 'z', 1.6, same=5, blur=[nbox(4.5, 2.5, 11.5, 9.5, 2, 2.6, IMP)])
round_top(8, 'E', 'C', '6', dev=d, depth=3)

# ------------------------------------------------------------------------------------------------ condenser: a fan above cold fins
d, f = classic('condenser', 'Condenser', up=1, down=2.4)
sunk(f, 2, 10, 14, 13, 'l')
for x in range(3, 14, 2):
    f.v_line(x, 10, 13, '3')
f.rect(2, 13, 5, 14, 'a')
d.recess('north', 2, 10, 14, 13, 2).lamp(14, 14)
fan(d, 8, 5, 2.2, 'north', u=4, v=1, blade='2', dark='3')
d.fix(*[nbox(u, 10, u + .5, 13, .2, 2, {'north': Face(1, 6).art(0, 0, '1\n1\n2\n2\n3\n3'), 'west': solid('3'), 'east': solid('5')}) for u in (3, 5, 7, 9, 11, 13)])
d.puff('drip', (4, 3.2, -.2), (12, 3.2, -.2), way=(0, -1, 0), rate=2)
grille(d, 3, 13, (3, 5, 7, 9, 11))

# ------------------------------------------------------------------------------------------------ cutter: half a saw blade above a table
d, f = classic('block_cutter', 'Block Cutting Machine', up=.7, down=2.2)
sunk(f, 2, 2, 14, 11)
d.recess('north', 2, 2, 14, 11, 5).lamp(13, 13)


def saw(r, a, x, y):
    k = (a * 14) % 1
    if r > (1.02 if k < .5 else .88): return None
    if r < .16: return 'h'
    if r < .3: return 'N'
    if r > .8: return 'a' if k < .5 else '3'
    return '2' if (a * 4) % 1 < .5 else '1'


SAW = disc(16, saw)
d.turn('blade', [nbox(4, 3.6, 12, 11.6, 2.2, 2.5, SAW)], (8, 8.4, 2.3), 'z', 2.6, same=2, blur=[nbox(4, 3.6, 12, 11.6, 2.2, 2.5, smear(SAW))])
d.fix(nbox(2, 8, 14, 11, .4, 2, {'north': Face(24, 6).rect(0, 0, 24, 1, '1').rect(0, 1, 24, 2, '3').rect(0, 2, 24, 6, '5'), 'up': solid('2')}), nbox(2, 8, 14, 9, 2.8, 5, {'up': solid('2')}))
d.part('work', [nbox(4, 6.4, 12, 8, .5, 1.9, {'north': Face(16, 3).art(0, 0, 'YYYYYYYYYYYYYYYY\nBBBBBBBBBBBBBBBB\nNNNNNNNNNNNNNNNN'), 'up': solid('Y'), 'east': solid('B'), 'west': solid('B')})], show='run', still=False, moves=[slide('x', 'cut', -1.6, .4)])
d.puff('spark', (6, 8.6, 0), (10, 9, 0), way=(0, 0, -1), rate=2, by='speed', beat=.4, at=.35)

# ------------------------------------------------------------------------------------------------ lathe: chuck, work, tool
d, f = classic('lathe', 'Lathe', up=.9, down=1.8)
sunk(f, 1, 3, 15, 11)
d.recess('north', 1, 3, 15, 11, 5).lamp(13, 13)
CHUCK = [Face(4, 3, c).v_line(0, 0, 3, '3') for c in ('4', '5', '1', '5', '4', '5', '1', '5')]
BAR = [Face(14, 2, c) for c in ('D', 'C', 'D', 'E', 'D', 'C', 'D', 'E')]
d.fix(nbox(1, 3, 4, 11, 1, 5, {'north': shaded(6, 16, '3', '4', '5'), 'east': solid('5'), 'west': solid('5')}), nbox(1, 10, 15, 11, .4, 4.8, {**metal(28, 2, '2', '3', '5'), 'up': solid('3')}))
d.turn('chuck', drum(10, 12, 9.4, 2.8, 2.4, CHUCK), (8, 9.4, 2.8), 'x', 1.5, same=2)
d.turn('bar', drum(3, 10, 9.4, 2.8, 1.1, BAR), (8, 9.4, 2.8), 'x', 1.5, same=2)
d.part('tool', [nbox(11, 7.9, 13.2, 10, .8, 2.6, {**metal(5, 4, '2', '3', '5'), 'up': solid('2')}), nbox(11, 7.2, 11.7, 8.2, 1.2, 2.2, {'north': solid('B'), 'west': solid('N'), 'up': solid('Y')})], moves=[slide('x', 'cut', 4.6, .3)])
