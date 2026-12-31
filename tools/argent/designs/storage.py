"""What holds energy. Two rows of cells that fill with light, a socket on every side, the output framed by the colour of its class.
Boxes of a bank share one casing."""
from kit import *


def planks(top):
    """Oak in a copper frame: the first box anybody builds."""
    f = Face(fill='x')
    for y in range(16):
        for x in range(16):
            k = (x * 5 + (y // 4) * 3 + (y % 4) * 11) % 13
            f.put(x, y, 'y' if y % 4 == 3 else 'w' if k in (0, 5) else 'y' if k == 8 else 'x')
    for y in range(0, 16, 4):
        f.put((y * 3 + 5) % 16, y, 'y').put((y * 3 + 5) % 16, y + 1, 'y').put((y * 3 + 5) % 16, y + 2, 'y')
    return f


def oak(top, edges):
    f = planks(top)
    up, right, low, left = (bool(edges & b) for b in (1, 2, 4, 8))
    if up: f.h_line(0, 16, 0, 'D')
    if low: f.h_line(0, 16, 15, 'F')
    if left: f.v_line(0, 0, 16, 'D' if up or top else 'E')
    if right: f.v_line(15, 0, 16, 'E')
    if up and left: f.put(0, 0, 'C')
    if low and right: f.put(15, 15, 'F')
    if up and right: f.put(15, 0, 'D')
    if low and left: f.put(0, 15, 'E')
    return f


JOINTS['oak'] = oak

# class: (block, casing, face the pictures start from, light, light edge, dark, frame of the output, frame edge)
CLASSES = {
    'bat_box': ('oak', 'A', 'v', 'M', 'D', 'F'), 'cesu': ('bank', 't', 'v', 'r', 'D', 'E'), 'mfe': ('bank', 'Z', 'Y', 'M', 'B', 'N'),
    'mfsu': ('bank', 'n', 'o', 'l', 'n', 'm'), 'lesu': ('bank', 'I', 'J', 'G', '3', '5'), 'eesu': ('bank', 'R', 'S', 'P', 'R', 'Q')}
SLOTS = ((2, 5), (11, 14))


def contact(f):
    f.rect(6, 6, 10, 10, 'j').h_line(6, 10, 6, 'k').v_line(6, 6, 10, 'k')
    f.rect(7, 7, 9, 9, 'E').put(7, 7, 'C').put(8, 7, 'D').put(7, 8, 'D')
    f.h_line(5, 11, 5, 'f').v_line(5, 5, 11, 'e').h_line(5, 11, 10, 'a').v_line(10, 5, 11, 'b').put(10, 5, 'd').put(5, 10, 'd')
    f.rect(6, 6, 10, 10, 'j').h_line(6, 10, 6, 'k').v_line(6, 6, 10, 'k').rect(7, 7, 9, 9, 'E').put(7, 7, 'C').put(8, 7, 'D').put(7, 8, 'D')
    return f


def storage(id, casing, lit, edge, dark, ring, ring2, pad=False):
    d = Device('wiring/block_' + id, on='_on' if pad else '').body(.6, .9)
    d.joint, d.states = casing, ('facing4', 'lit') if pad else ('facing6',)
    base = JOINTS[casing](False, 0)
    plain = contact(base.copy())
    side = plain.copy()
    front = base.copy()
    for f in (side, front):
        for x0, x1 in SLOTS:
            sunk(f, x0, 3, x1, 13, dark, 'k')
            for y in range(3, 13, 2):
                f.h_line(x0, x1, y, 'k')
    # the output: a round throat in the colour of the class
    front.rect(5, 5, 11, 11, 'j').h_line(5, 11, 5, 'k')
    for x, y in ((7, 3), (8, 3), (7, 12), (8, 12)):
        front.put(x, y, ring)
    level = []
    for face, f in (('north', front), ('west', side), ('east', side)):
        d.face(face, f)
        for x0, x1 in SLOTS:
            d.recess(face, x0, 3, x1, 13, 1.5)
            d.fix(*on_side(face, [nbox(x0, y, x1, y + .5, .6, 1.4, {'north': solid('4'), 'up': solid('2')}) for y in (4.75, 6.75, 8.75, 10.75)]), side=face)
            level += on_side(face, [nbox(x0 + .5, 3, x1 - .5, 13, .9, 1.45, {'north': Face(4, 1).art(0, 0, edge + lit + lit + lit)})])
    d.part('level', level, pivot=(8, 3, 8), moves=[{'do': 'grow', 'axis': 'y', 'by': 'level', 'from': 0}], light={'glow': 1}, show='level', side='none')
    d.recess('north', 5, 5, 11, 11, 3)
    iris = porthole(5, 5, 6, ring2, ring, base, .72)
    d.fix(iris, nbox(7, 7, 9, 9, 1.2, 3, {'north': Face(2, 2).art(0, 0, 'CD\nDE'), 'up': solid('D'), 'down': solid('F'), 'west': solid('E'), 'east': solid('E')}))
    for face in ('south', 'down') + (() if pad else ('up',)):
        d.face(face, contact(JOINTS[casing](face != 'south', 0))).inset(face, 5, 5, 11, 11)
    for face in ('west', 'east'):
        d.inset(face, 5, 5, 11, 11)
    if pad:
        top = JOINTS[casing](True, 15).copy()
        sunk(top, 2, 2, 14, 14, 'h', 'i')
        for i, c in ((3, 'g'), (5, 'g'), (7, 'g')):
            top.h_line(i, 16 - i, i, c).h_line(i, 16 - i, 15 - i, c).v_line(i, i, 16 - i, c).v_line(15 - i, i, 16 - i, c)
        d.face('up', top).recess('up', 2, 2, 14, 14, 1)
        for i, a in enumerate((3, 5, 7)):
            q = Face(16, 16)
            q.h_line(a, 16 - a, a, lit).h_line(a, 16 - a, 15 - a, lit).v_line(a, a, 16 - a, lit).v_line(15 - a, a, 16 - a, lit)
            q.put(a, a, edge)
            d.part(f'ring_{i}', [Box((0, 15.05, 0), (16, 15.06, 16), {'up': q})], show='run', side='up', moves=[{'do': 'spin', 'axis': 'y', 'rate': .8, 'same': 4, 'curve': 'line'}][:0],
                   light={'glow': 1, 'beat': .8, 'floor': .25})
    return d


for id, (casing, lit, edge, dark, ring, ring2) in CLASSES.items():
    storage(id, casing, lit, edge, dark, ring, ring2)
    storage(('batbox' if id == 'bat_box' else id) + '_charger', casing, lit, edge, dark, ring, ring2, pad=True)
