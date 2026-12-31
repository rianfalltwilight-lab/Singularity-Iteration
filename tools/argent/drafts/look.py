"""Casing studies on three machines. Writes a private tree, never the repository. usage: look.py <A|B|C> <output folder outside the repository>"""
import os, shutil, sys
REPO = os.path.abspath(__file__).rsplit('/tools/argent/', 1)[0]
HERE = os.path.abspath(sys.argv[2])
sys.path.insert(0, REPO + '/tools/argent')
look = sys.argv[1]
import palette
# silver: cool, light, with a real distance between highlight and shade
palette.HEX.update({'a': 'FBFDFE', 'b': 'EDF2F6', 'c': 'DEE5EC', 'd': 'C8D1DB', 'e': 'A5B1BE', 'f': '7C8998',
                    '1': 'E3E9EF', '2': 'BFC9D3', '3': '98A4B1', '4': '707D8B', '5': '4F5A67'})
import kit
from kit import Face, solid, nbox, on_side, disc
BRUSH = ['F6F9FB', 'F0F4F7', 'EAEFF4', 'E3E9EF', 'DCE3EA', 'D5DDE5', 'CFD8E1', 'D3DBE4', 'DAE2E9', 'E0E7ED', 'DAE1E9', 'D1DAE2', 'C7D1DB', 'BCC7D2']


def brushed(f, x0, y0, x1, y1, top=False):
    """Steps of light as on a sheet of steel: bright above, a darker middle, a second glance below. On top it runs across."""
    n = y1 - y0
    for y in range(y0, y1):
        for x in range(x0, x1):
            if top:
                k = abs(((x + y) % 32) - 11) / 21
                c = ['F6F9FB', 'EFF3F7', 'E9EEF3', 'E3E9EF', 'DEE5EB'][min(4, int(k * 5))]
            else:
                c = BRUSH[min(13, (y - y0) * 14 // n)]
            f.put(x, y, c)
    return f


def frame(f, top=False):
    f.h_line(0, 16, 0, 'a').v_line(0, 0, 16, 'b').h_line(0, 16, 15, 'f').v_line(15, 0, 16, 'e')
    f.put(15, 0, 'b').put(0, 15, 'e')
    if top: f.h_line(0, 16, 15, 'd').v_line(15, 0, 16, 'd')
    return f


def enamel(tier=1, top=False):
    f = Face(fill='c')
    brushed(f, 0, 0, 16, 16, top)
    frame(f, top)
    if look == 'B':    # a raised rim, the sheet lies inside
        f.h_line(1, 15, 1, 'b').v_line(1, 1, 15, 'b').h_line(1, 15, 14, 'd').v_line(14, 1, 15, 'd')
    return f


def sunk(f, x0, y0, x1, y1, fill='j', deep='k'):
    """A machined opening: a dark line cut into the sheet, then a polished lip."""
    f.h_line(x0 - 1, x1 + 1, y0 - 1, 'e').v_line(x0 - 1, y0 - 1, y1 + 1, 'e')
    f.h_line(x0 - 1, x1 + 1, y1, 'a').v_line(x1, y0 - 1, y1 + 1, 'a')
    f.put(x0 - 1, y1, 'c').put(x1, y0 - 1, 'c')
    f.rect(x0, y0, x1, y1, fill)
    if deep: f.h_line(x0, x1, y0, deep).v_line(x0, y0, y1, deep)
    return f


def joint(tier, top, edges):
    f, whole = brushed(Face(fill='c'), 0, 0, 16, 16, top), enamel(tier, top)
    up, right, low, left = (bool(edges & b) for b in (1, 2, 4, 8))
    for y in range(16):
        for x in range(16):
            if up and y < 1 or low and y > 14 or left and x < 1 or right and x > 14: f.a[y, x] = whole.a[y, x]
    return f


kit.enamel, kit.sunk, kit.joint = enamel, sunk, joint
kit.back = lambda tier=1: enamel(tier)
kit.plate = lambda f, *a, **k: f                      # no plate, no lamp: the mechanism says whether it runs
kit.Device.lamp = lambda self, *a, **k: self
import build
from kit import Device
build.OUT = os.path.join(HERE, look, 'src/main/resources/assets/mio_icif')
shutil.rmtree(os.path.join(HERE, look), ignore_errors=True)
for r in ('main', 'generated'):
    shutil.copytree(f'{REPO}/src/{r}/resources/assets/mio_icif/blockstates', build.OUT + '/blockstates', dirs_exist_ok=True)
build.designs()
D = Device.all
mac, gen, mfsu = D['producer/block_powder_elc'], D['generator/block_thermal_generator'], D['wiring/block_mfsu']


def relief(d, sides, x0, y0, x1, y1, depth, boxes, floor=None):
    for s in sides:
        q = d.faces[s].copy()
        sunk(q, x0, y0, x1, y1, floor or 'e', 'f')
        d.face(s, q).recess(s, x0, y0, x1, y1, depth)
        d.fix(*on_side(s, boxes), side=s)


if look == 'B':       # every free side is a pressed panel
    rib = Face(1, 12).art(0, 0, '\n'.join('a' + 'b' * 10 + 'c'))
    ribs = [nbox(u, 2, u + 1.6, 14, .35, 1, {'north': rib, 'west': solid('a'), 'east': solid('f')}) for u in (3.4, 7.2, 11)]
    for d in (mac, gen):
        relief(d, ('west', 'east', 'south'), 2, 2, 14, 14, 1, ribs, 'd')
if look == 'C':       # every free side does something, in the same silver
    def rings(r, a, x, y):
        if r > 1: return None
        lit = x + y < 17
        return ('b' if lit else 'e') if r > .86 else 'f' if r > .76 else ('c' if lit else 'd') if r > .42 else '3' if r > .32 else ('a' if lit else 'c')
    for s in ('west', 'east'):      # the motor: a round housing let into the sheet
        base = mac.faces[s]
        q = base.copy().rect(3, 3, 13, 13, '4')
        mac.face(s, q).recess(s, 3, 3, 13, 13, 2)
        mac.fix(*on_side(s, [kit.porthole(3, 3, 10, 'f', 'a', base, .9), nbox(4, 4, 12, 12, .5, 2, disc(16, rings)), nbox(7, 7, 9, 9, .1, .5, {'north': Face(2, 2).art(0, 0, 'ab\nbd'), 'up': solid('a'), 'down': solid('4'), 'west': solid('b'), 'east': solid('3')})]), side=s)
    fins = [nbox(3, v, 13, v + 1.1, .1, 2, {'north': Face(1, 2).art(0, 0, 'a\nd'), 'up': solid('c'), 'down': solid('f')}) for v in (3.5, 5.4, 7.3, 9.2, 11.1)]
    relief(gen, ('west', 'east'), 3, 3, 13, 13, 2, fins, '5')
    door = [nbox(3.5, 3.5, 12.5, 12.5, .3, 1, {'north': frame(brushed(Face(18, 18), 0, 0, 18, 18).h_line(0, 18, 17, 'e').v_line(17, 0, 18, 'e').h_line(0, 18, 0, 'a').v_line(0, 0, 18, 'b')) if False else brushed(Face(9, 9), 0, 0, 9, 9).h_line(0, 9, 0, 'a').h_line(0, 9, 8, 'e').v_line(8, 1, 9, 'e'), 'up': solid('a'), 'down': solid('f'), 'west': solid('b'), 'east': solid('e')}),
            nbox(4.5, 6.5, 5.5, 9.5, -.2, .3, {'north': Face(1, 3).art(0, 0, 'b\n2\n3'), 'up': solid('a'), 'down': solid('5'), 'west': solid('2'), 'east': solid('4')})]
    for d in (mac, gen): relief(d, ('south',), 3, 3, 13, 13, 1, door, '4')
only = {k: D[k] for k in (mac.id, gen.id, mfsu.id)}
Device.all.clear(); Device.all.update(only)
build.designs = lambda: Device.all
sys.argv = ['build.py']
build.main()
