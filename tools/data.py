#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Writes all data files of ATLAS: block states, models, languages, recipes, loot, tags, and the small pictures of the five building goods.
Run it again after a change; --check says whether the files are as they would be written, and whether code, texts and ids fit each other."""
import json, os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from words import WORDS
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'); RES = os.path.join(ROOT, 'src/main/resources'); A, D = 'assets/si_atlas/', 'data/si_atlas/'
OUT = {}
def put(path, what): OUT[path] = json.dumps(what, ensure_ascii=False, indent=2) + '\n'
WORTH = {k: int(w) for k, w in re.findall(r'\b([A-Z]+)\([^;]*?Good\.[A-Z]+, (\d)\)', open(os.path.join(ROOT, 'src/engine/java/com/miophas/atlas/engine/geom/Kind.java'), encoding='utf-8').read())}
GOOD = {k.lower(): g.lower() for k, g in re.findall(r'\b([A-Z]+)\([^;]*?Good\.([A-Z]+), \d\)', open(os.path.join(ROOT, 'src/engine/java/com/miophas/atlas/engine/geom/Kind.java'), encoding='utf-8').read())}
MODULES = list(GOOD); WORKS = ['array', 'combine', 'garden', 'pillar', 'prometheus', 'daedalus', 'hyperion', 'helios', 'vulcan', 'hermes', 'tethys', 'argus', 'volta', 'achelous', 'alpheus', 'nereus']; CORES = [w + '_core' for w in WORKS]; GOODS = ['panel', 'beam', 'concrete', 'wire', 'pane']
assert len(MODULES) == 16, MODULES

# what the game needs to see; the real look is worked out in the client (ModuleModel)
for b in MODULES + CORES + ['power_battery']:
    put(A + f'blockstates/{b}.json', {'variants': {'': {'model': f'si_atlas:block/{b}'}}})
    put(A + f'models/block/{b}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'si_atlas:block/hull_0', 'particle': 'si_atlas:block/' + {'base': 'base_0', 'frame': 'frame_plate', 'window': 'window', 'lamp': 'lamp', 'mass': 'mass_0'}.get(b, 'hull_0')}})
    if b != 'power_battery': put(A + f'models/item/{b}.json', {'parent': f'si_atlas:block/{b}'})
for g in GOODS: put(A + f'models/item/{g}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'si_atlas:item/{g}'}})

LANG = {'zh_cn': {}, 'en_us': {}, 'ja_jp': {}, 'ru_ru': {}}; pre = ''
for n, line in enumerate(WORDS.strip().split('\n')):
    if line.startswith('@'): pre = line[1:]; continue
    p = line.split('|'); assert len(p) == 5 and all(p), f'words line {n}: {line}'
    for l, w in zip(LANG, p[1:]): assert pre + '.' + p[0] not in LANG[l], p[0]; LANG[l][pre + '.' + p[0]] = w
for l, w in LANG.items(): put(A + f'lang/{l}.json', w)

# ---- recipes
def tag(t): return {'tag': t}
def item(i): return {'item': i}
def shaped(name, rows, key, makes, n=1): put(D + f'recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': rows, 'key': key, 'result': {'id': 'si_atlas:' + makes, 'count': n}})
STEEL, COPPER, CARBON, IRIDIUM = (tag('c:plates/' + p) for p in ('steel', 'copper', 'carbon', 'iridium')); BASIC, ADV, ELITE, ULT = (tag('c:circuits/' + c) for c in ('basic', 'advanced', 'elite', 'ultimate'))
HULL, MOTOR = item('mio_icif:producer/block_machine_hull_advanced'), item('mio_icif:resource/item_motor')
shaped('panel', ['SSS', 'I I', 'SSS'], {'S': STEEL, 'I': tag('c:plates/iron')}, 'panel', 4)
shaped('beam', ['SSS', ' S ', 'SSS'], {'S': STEEL}, 'beam', 4)
shaped('concrete', ['GSG', 'SBS', 'GSG'], {'G': item('minecraft:gravel'), 'S': item('minecraft:sand'), 'B': item('minecraft:iron_bars')}, 'concrete', 8)
shaped('wire', ['CCC', 'CAC', 'CCC'], {'C': COPPER, 'A': BASIC}, 'wire', 4)
shaped('pane', ['GGG', 'GSG', 'GGG'], {'G': tag('c:glass_blocks'), 'S': STEEL}, 'pane', 4)
for k in MODULES:
    if k != 'piston': put(D + f'recipe/module/{k}.json', {'type': 'minecraft:stonecutting', 'ingredient': item('si_atlas:' + GOOD[k]), 'result': {'id': 'si_atlas:' + k, 'count': 16 // WORTH[k.upper()]}})
shaped('piston', ['SGS', 'MFM', 'SCS'], {'S': STEEL, 'G': tag('c:glass_blocks'), 'M': MOTOR, 'F': item('minecraft:blast_furnace'), 'C': ADV}, 'piston')
CORE = {
    'array': (['SAS', 'MHM', 'SAS'], {'A': ADV, 'M': MOTOR, 'H': HULL, 'S': STEEL}),
    'combine': (['SAS', 'FHM', 'SAS'], {'A': ADV, 'F': item('minecraft:blast_furnace'), 'M': MOTOR, 'H': HULL, 'S': STEEL}),
    'garden': (['GAG', 'CHC', 'SAS'], {'A': ADV, 'G': tag('c:glass_blocks'), 'C': CARBON, 'H': HULL, 'S': STEEL}),
    'pillar': (['CEC', 'MHM', 'CEC'], {'E': ELITE, 'M': MOTOR, 'H': HULL, 'C': CARBON}),
    'prometheus': (['CAC', 'MHM', 'DAD'], {'A': ADV, 'M': MOTOR, 'H': HULL, 'C': CARBON, 'D': item('mio_icif:resource/item_drill_bit')}),
    'daedalus': (['CEC', 'THT', 'CEC'], {'E': ELITE, 'T': item('minecraft:crafting_table'), 'H': HULL, 'C': CARBON}),
    'hyperion': (['CUC', 'TWT', 'CUC'], {'U': ULT, 'T': item('mio_icif:fusion/block_fusion_toroidal_coil'), 'W': HULL, 'C': CARBON}),
    'vulcan': (['CAC', 'GHM', 'DAD'], {'A': ADV, 'M': MOTOR, 'H': HULL, 'C': CARBON, 'G': item('minecraft:magma_block'), 'D': item('mio_icif:resource/item_drill_bit')}),
    'hermes': (['CAC', 'RHR', 'CMC'], {'A': ADV, 'M': MOTOR, 'H': HULL, 'C': CARBON, 'R': item('minecraft:powered_rail')}),
    'tethys': (['SAS', 'MHM', 'SWS'], {'A': ADV, 'M': MOTOR, 'H': HULL, 'S': STEEL, 'W': item('minecraft:cauldron')}),
    'achelous': (['SWS', 'MHM', 'SAS'], {'A': ADV, 'M': MOTOR, 'H': HULL, 'S': STEEL, 'W': item('minecraft:water_bucket')}),
    'alpheus': (['CAC', 'MHM', 'CWC'], {'A': ADV, 'M': MOTOR, 'H': HULL, 'C': CARBON, 'W': item('minecraft:cauldron')}),
    'nereus': (['CEC', 'MHM', 'CKC'], {'E': ELITE, 'M': MOTOR, 'H': HULL, 'C': CARBON, 'K': item('minecraft:dried_kelp_block')}),
    'argus': (['CSC', 'EHE', 'CSC'], {'E': ELITE, 'S': item('mio_icif:wiring/block_substation'), 'H': HULL, 'C': CARBON}),
    'volta': (['CLC', 'EHE', 'CLC'], {'E': ELITE, 'L': item('mio_icif:resource/item_lithium_dust'), 'H': HULL, 'C': CARBON}),
    'helios': (['IUI', 'TST', 'IUI'], {'U': ULT, 'T': item('mio_icif:fusion/block_fusion_toroidal_coil'), 'S': item('mio_icif:wiring/block_smes'), 'I': IRIDIUM})}
for w, (rows, key) in CORE.items(): shaped(w + '_core', rows, key, w + '_core')
# ---- what a beam makes of a target. Each loses a few protons (or catches neutrons, as thorium does); the price lies well below that of making the same from UU
BEAM = {'gold': ('c:ingots/lead', 'minecraft:gold_ingot', 1, 400_000), 'iridium': ('c:ingots/gold', 'mio_icif:resource/item_iridium', 1, 8_000_000), 'silver': ('c:ingots/tin', 'mio_icif:resource/item_silver_ingot', 1, 3_000_000), 'titanium': ('c:ingots/iron', 'mio_icif:resource/item_titanium_ingot', 1, 200_000),
    'uranium': ('c:dusts/thorium', 'mio_icif:resource/item_uranium_ingot', 1, 4_000_000), 'lithium': ('minecraft:coals', 'mio_icif:resource/item_lithium_dust_small', 1, 1_000_000)}
BEAMS = {n: {'type': 'si_atlas:transmute', 'ingredient': tag(t), 'result': {'id': i, 'count': c}, 'eu': eu} for n, (t, i, c, eu) in BEAM.items()}
# the recipe book shows a recipe as soon as its first ingredient is in a pocket
for path in [p for p in OUT if p.startswith(D + 'recipe/')]:
    name = path[len(D + 'recipe/'):-5]; r = json.loads(OUT[path]); first = r['ingredient'] if 'ingredient' in r else list(r['key'].values())[1 if name.endswith('_core') else 0]; cond = {'items': '#' + first['tag'] if 'tag' in first else first['item']}
    put(D + f'advancement/recipes/{name}.json', {'parent': 'minecraft:recipes/root', 'criteria': {'has': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [cond]}}, 'known': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipe': 'si_atlas:' + name}}}, 'requirements': [['has', 'known']], 'rewards': {'recipes': ['si_atlas:' + name]}})

for n, r in BEAMS.items(): put(D + f'recipe/transmute/{n}.json', r)
# ---- loot: a module gives itself; a core gives itself with all that it holds, from its own code
for k in MODULES + ['power_battery']: put(D + f'loot_table/blocks/{k}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'si_atlas:' + k.replace('_battery', '')}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
ORES = [('minecraft:deepslate_iron_ore', 30), ('minecraft:deepslate_copper_ore', 24), ('minecraft:deepslate_coal_ore', 16), ('minecraft:deepslate_redstone_ore', 14), ('minecraft:deepslate_gold_ore', 10), ('minecraft:deepslate_lapis_ore', 8), ('minecraft:deepslate_diamond_ore', 4), ('minecraft:deepslate_emerald_ore', 1)]
TAGS = [('tin', 20), ('lead', 12), ('silver', 6), ('uranium', 6), ('titanium', 5), ('niobium', 3), ('iridium', 1)]
put(D + 'loot_table/deep_ore.json', {'type': 'minecraft:empty', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': i, 'weight': w * 2} for i, w in ORES] + [{'type': 'minecraft:tag', 'name': 'c:ores/' + t, 'expand': True, 'weight': w if t != 'iridium' else 2} for t, w in TAGS]}]})
put('data/minecraft/tags/block/mineable/pickaxe.json', {'values': ['si_atlas:' + b for b in MODULES + CORES + ['power_battery']]})
put(D + 'tags/block/natural.json', {'values': ['#minecraft:dirt', '#minecraft:sand', '#minecraft:base_stone_overworld', '#minecraft:base_stone_nether', '#minecraft:terracotta', '#minecraft:leaves', '#minecraft:snow', '#minecraft:ice', 'minecraft:gravel', 'minecraft:clay', 'minecraft:sandstone', 'minecraft:red_sandstone', 'minecraft:calcite', 'minecraft:dripstone_block', 'minecraft:end_stone', 'minecraft:soul_sand', 'minecraft:soul_soil', 'minecraft:magma_block', '#c:ores', '#minecraft:flowers', '#minecraft:saplings', 'minecraft:brown_mushroom', 'minecraft:red_mushroom', 'minecraft:sugar_cane', 'minecraft:bamboo', 'minecraft:cactus', 'minecraft:pumpkin', 'minecraft:melon', 'minecraft:moss_block', 'minecraft:amethyst_block', 'minecraft:kelp', 'minecraft:kelp_plant', 'minecraft:sea_pickle', '#minecraft:corals', '#minecraft:wall_corals', '#minecraft:coral_blocks']})

# ---- small pictures of the goods, 16 x 16 as the game's own
def pictures():
    from PIL import Image
    def pic(f):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = im.load()
        def box(x0, y0, x1, y1, c):
            for y in range(y0, y1 + 1):
                for x in range(x0, x1 + 1): p[x, y] = tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
        f(box); return im
    def panel(b): b(1, 3, 14, 13, '7d868f'); b(1, 2, 14, 12, 'e4e8eb'); b(1, 2, 14, 2, 'fafbfc'); b(1, 2, 1, 12, 'fafbfc'); b(14, 3, 14, 12, 'b3bbc3'); b(2, 12, 14, 12, 'b3bbc3'); b(7, 3, 7, 11, 'c2c9cf'); b(8, 3, 8, 11, 'f6f8f9'); [b(x, y, x, y, '8b949d') for x in (3, 5, 10, 12) for y in (4, 10)]
    def beam(b):
        for i in range(12): x, y = 1 + i, 12 - i; b(x, y - 1 if y > 0 else 0, x + 2, y + 2, '30363d')
        for i in range(12): x, y = 1 + i, 12 - i; b(x, max(0, y - 1), x, max(0, y - 1), '77818b'); b(x + 2, y + 2, x + 2, y + 2, '1b1f24'); b(x + 1, y + (i % 3 == 0), x + 1, y + (i % 3 == 0), '59626c' if i % 3 else '171a1e')
    def concrete(b): b(1, 4, 14, 13, 'a2a6a7'); b(1, 3, 14, 5, '8c9397'); b(1, 3, 14, 3, 'c0c6c9'); [b(x, 4, x, 4, '6b747e') for x in range(2, 14, 2)]; b(1, 6, 14, 6, 'bfc2c2'); b(1, 13, 14, 13, '7c8081'); b(14, 6, 14, 13, '8c9091'); [b(x, y, x, y, '8f9394') for x, y in ((4, 9), (9, 11), (11, 8), (6, 12))]
    def wire(b): b(2, 1, 13, 3, '59636e'); b(2, 1, 13, 1, '8b949d'); b(2, 12, 13, 14, '3a4149'); b(2, 12, 13, 12, '59636e'); [b(4, y, 11, y, 'c9733f' if y % 2 else '9a5229') for y in range(4, 12)]; [b(5, y, 6, y, 'e9a271') for y in range(5, 12, 2)]; b(12, 9, 14, 9, 'c9733f'); b(14, 9, 14, 11, 'c9733f')
    def pane(b): b(2, 1, 13, 14, '59636e'); b(2, 1, 13, 1, 'a7b0b8'); b(2, 1, 2, 14, '8b949d'); b(3, 2, 12, 13, '1d2a33'); [b(4 + i, 9 - i, 5 + i, 9 - i, '5c8296') for i in range(6)]; [b(7 + i, 11 - i, 7 + i, 11 - i, '41616f') for i in range(5)]
    return {A + f'textures/item/{f.__name__}.png': pic(f) for f in (panel, beam, concrete, wire, pane)}

def check():
    bad = []; java = ''; mods = '/private/none'
    for base, _, fs in os.walk(os.path.join(ROOT, 'src')):
        if '/test/' in base or '/lab/' in base: continue
        for f in fs:
            if f.endswith('.java'): java += open(os.path.join(base, f), encoding='utf-8').read()
    keys = set(LANG['en_us']); flat = {k[len('si_atlas.'):] for k in keys if k.startswith('si_atlas.')}
    # every key that the code names as a whole; those that it puts together are checked by their beginning
    for k in re.findall(r'\bt\("([a-z_.]+)"', java) + re.findall(r'translatable\("si_atlas\.([a-z_.]+)"', java):
        if k.endswith('.'): bad += [] if any(f.startswith(k) for f in flat) else [f'no text begins with {k}']
        elif k not in flat and k not in ('next.now', 'phase'): bad.append(f'no text for {k}')
    for l, w in LANG.items():
        for k, v in w.items():
            n = len(re.findall(r'%(?:\d\$)?s', v)); m = len(re.findall(r'%(?:\d\$)?s', LANG['en_us'][k]))
            if n != m: bad.append(f'{l} {k}: {n} places for values, English has {m}')
    sheet = {f[:-4] for f in os.listdir(os.path.join(RES, A, 'textures/block'))}; told = open(os.path.join(ROOT, 'src/engine/java/com/miophas/atlas/engine/geom/Skins.java'), encoding='utf-8').read()
    # the ids of the main mod, when its sources are at hand
    si = os.environ.get('SI_SOURCE')
    if si:
        r = os.path.join(si, 'src/main/resources'); j = ''.join(OUT.values()) + java; known = ''
        for base, _, fs in os.walk(os.path.join(r, 'data/mio_icif/recipe')): known += ''.join(open(os.path.join(base, f), encoding='utf-8').read() for f in fs if f.endswith('.json'))
        for i in sorted(set(re.findall(r'"#?(mio_icif:[a-z0-9_]+/[a-z0-9_./]+)"', j))): bad += [] if f'"{i}"' in known else [f'the main mod has no {i}']
        for t in sorted(set(re.findall(r'"#?(c:[a-z0-9_./]+)"', j))): n = t.split(':')[1]; bad += [] if os.path.exists(os.path.join(r, 'data/c/tags/item', n + '.json')) or n in ('glass_blocks', 'plates/iron', 'ingots/iron', 'ingots/gold') else [f'no tag {t} in the main mod']
    return bad

if __name__ == '__main__':
    import io; files = {k: v.encode('utf-8') for k, v in OUT.items()}
    for k, im in pictures().items(): b = io.BytesIO(); im.save(b, 'PNG'); files[k] = b.getvalue()
    bad = check(); old = 0
    for k, v in files.items():
        p = os.path.join(RES, k); had = open(p, 'rb').read() if os.path.exists(p) else None
        if had == v: continue
        old += 1
        if '--check' in sys.argv: bad.append('not as it would be written: ' + k)
        else: os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'wb').write(v)
    print(f'{len(files)} files, {old} changed, {len(LANG["en_us"])} texts in {len(LANG)} languages'); [print('  ' + b) for b in bad]; sys.exit(1 if bad else 0)
