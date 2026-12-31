"""First generation: the machines everybody remembers. White enamel, one window that shows the work, one lamp, one plate."""
from kit import *

FIRE = Anim('fire', flame_frames(), 2)


# ------------------------------------------------------------------------------------------------ macerator
f = sunk(enamel(), 3, 2, 13, 9)
f.h_line(5, 11, 11, 'f').h_line(5, 11, 12, 'k').h_line(5, 11, 13, 'a')
plate(f, 2, 13, 2)
m = Device('producer/block_powder_elc', name='Macerator').body(1.6, 3.2)
m.face('north', f).recess('north', 3, 2, 13, 9, 3).lamp(13, 13)


def roll(size=12, teeth=6, shift=0.0):
    import math

    def paint(r, a, x, y):
        t = math.cos((a + shift) * math.tau * teeth)
        if r > (1.04 if t > 0.1 else 0.78):
            return None
        if r < 0.2: return 'k'
        if r < 0.36: return 'B'
        if r > 0.8: return '1' if (x + y) < size - 1 else '3'
        return '3' if r > 0.62 else '4'
    return disc(size, paint)


for i, (u, way) in enumerate(((5.6, 1), (10.4, -1))):
    r = roll(shift=0 if i == 0 else 1 / 12)
    m.turn('roll_' + 'ab'[i], [nbox(u - 3, 2.6, u + 3, 8.6, 1.0, 2.2, {'north': r})], (16 - u, 16 - 5.6, 1.6), 'z', 0.5 * way, same=6)
t = enamel(1, top=True)
sunk(t, 3, 3, 13, 13, 'h', 'i')
t.rect(5, 5, 11, 11, 'j').h_line(5, 11, 5, 'k').v_line(5, 5, 11, 'k')
t.h_line(6, 10, 7, '4').h_line(6, 10, 9, '4')
m.face('up', t).recess('up', 5, 5, 11, 11, 4).recess('up', 3, 3, 13, 13, 1)

# ------------------------------------------------------------------------------------------------ compressor
f = sunk(enamel(), 4, 2, 12, 11)
plate(f, 2, 13, 2)
c = Device('producer/block_compressor_elc', name='Compressor').body(0.8, 1.4)
c.face('north', f).recess('north', 4, 2, 12, 11, 4).lamp(13, 13)
POST = metal(1, 9, 'Y', 'B', 'N')
c.fix(nbox(4.4, 2, 5.4, 11, 1.6, 2.6, POST), nbox(10.6, 2, 11.6, 11, 1.6, 2.6, POST),
      nbox(4, 9.6, 12, 11, .5, 3.8, {**metal(16, 3, '1', '2', '4'), 'up': solid('1')}), nbox(6, 9.1, 10, 9.6, 1, 3.2, {'north': solid('4'), 'up': solid('3')}))
HEAD = Face(16, 5).art(0, 0, """
.11111111111111.
1222222222222223
1222222222222223
1ZZhhZZhhZZhhZZ3
.44444444444444.""")
HEAD = Face(14, 5).art(0, 0, """
.111111111111.
12222222222223
12222222222223
12222222222223
.444444444444.""")
c.fix(nbox(6, 2, 10, 3.6, 1, 3.4, {'north': Face(8, 3).art(0, 0, '34433455\n34433455\n55555555'), 'down': solid('j')}))
c.part('ram', [nbox(4.5, 4, 11.5, 6.5, .7, 3.6, {'north': HEAD, 'down': solid('5'), 'up': solid('1')}),
               nbox(7, .8, 9, 4, 1.3, 2.9, {'north': Face(4, 1).art(0, 0, 'a123')})], pivot=(8, 11, 2),
       moves=[{'do': 'slide', 'axis': 'y', 'curve': 'press', 'amount': -2.6, 'rate': 0.5}])
c.part('work', [nbox(6.5, 8.1, 9.5, 9.1, 1.2, 3, {'north': shaded(6, 2, 'Y', 'B', 'N'), 'up': solid('Y')})], show='run', still=False)

# ------------------------------------------------------------------------------------------------ electric furnace
f = sunk(enamel(), 2, 3, 14, 10)
slots(f, 5, 11, (12,), 'g')
plate(f, 2, 13, 2)
e = Device('producer/block_furnace_elc', name='Electric Furnace').body(1, 1, 5, 14)
e.face('north', f).recess('north', 2, 3, 14, 10, 4).lamp(13, 13)
WIRE = Face(24, 3).art(0, 0, """
.aa..aa..aa..aa..aa..aa.
a..aa..aa..aa..aa..aa..a
a..aa..aa..aa..aa..aa..a""")
BACK = Face(12, 7, 'a')
for i in range(12):
    BACK.put(i, 0, 'b').put(i, 6, 'b')
e.part('coils', [nbox(2, 3.3, 14, 4.8, 2.2, 2.4, WIRE), nbox(2, 8.3, 14, 9.8, 2.2, 2.4, WIRE.copy())], light={'by': 'heat', 'ramp': HEAT})
e.fix(nbox(2, 7.2, 14, 7.6, .4, 3.8, {'north': Face(24, 1).art(0, 0, '112112112112112112112112'), 'up': solid('2')}))
e.part('glow', [nbox(2, 3, 14, 10, 3.9, 3.95, Face(12, 7).art(0, 0, """
rrrrrrrrrrrr
qrrrrrrrrrrq
qqqqqqqqqqqq
qqqqqqqqqqqq
qqqqqqqqqqqq
qrrrrrrrrrrq
rrrrrrrrrrrr"""))], show='hot', light={'by': 'heat', 'glow': .8})
e.part('work', [nbox(6, 5.7, 10, 7.2, 1.2, 3, {'north': shaded(8, 3, 'b', 'a', 'c'), 'up': solid('a')})], show='run', still=False, light={'by': 'heat', 'ramp': HEAT, 'glow': .7})
t = enamel(1, top=True)
slots(t, 5, 11, (5, 7, 9), 'g', 'b')
e.face('up', t)

# ------------------------------------------------------------------------------------------------ generator
f = enamel()
f.rect(2, 8, 12, 14, 'j').h_line(2, 12, 14, 'a')
slots(f, 9, 13, (3, 5), 'g')
plate(f, 13, 11, 1)
g = Device('generator/block_thermal_generator', name='Generator').body(1.5, 3, 5, 12)
g.face('north', f).recess('north', 2, 8, 12, 14, 4).lamp(13, 13)
g.fix(arch(2, 8, 12, 14, 7), decal(2.5, 1.5, dial(5)))
g.fix(*[nbox(u, 8, u + .7, 14, .5, 1.2, {'north': Face(1, 6).art(0, 0, '4\n4\n5\n5\n5\ng'), 'west': solid('g'), 'east': solid('g')}) for u in (3.9, 6.65, 9.4)])
g.fix(nbox(2, 13.2, 12, 14, .4, 3.9, {'north': solid('4'), 'up': Face(10, 4).art(0, 0, 'hihhihhhih\nihhihhihhh\nhhihhihhih\nihhhihhihh')}))
needle(g, 'needle', 5, 4, 5)
g.part('fire', [nbox(2, 7.8, 12, 13.6, 3.0, 3.1, FIRE), nbox(3, 9.6, 11, 13.6, 1.9, 2.0, FIRE)], show='run', light={'glow': 1})
g.part('embers', [nbox(3, 12.6, 11, 13.25, 1.4, 3.6, {'north': Face(8, 1).art(0, 0, 'stsutsts'), 'up': Face(8, 2).art(0, 0, 'suttsuts\ntstusstu')})], show='hot', light={'by': 'heat', 'ramp': HEAT})
t = enamel(1, top=True)
sunk(t, 5, 5, 11, 11, 'j')
g.face('up', t).recess('up', 5, 5, 11, 11, 3)
g.puff('soot', (6, 16.2, 6), (10, 16.2, 10), rate=4)
