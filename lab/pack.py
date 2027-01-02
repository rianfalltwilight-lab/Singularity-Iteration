#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Gathers what the page needs to show buildings in a browser: the meshes of the laboratory as they are, and the runs made small
(columns that never change are written once, the others as 16-bit steps between their least and greatest value), all of it packed with gzip and unpacked by the browser.   pack.py OUTDIR WORK..."""
import gzip, os, shutil, struct, sys
import array as A
HERE = os.path.dirname(os.path.abspath(__file__)); LAB = os.path.join(HERE, '../out/lab'); out = sys.argv[1]; os.makedirs(out, exist_ok=True)
def put(name, b): open(f'{out}/{name}', 'wb').write(gzip.compress(b, 9, mtime=0))
for p in os.listdir(out):   # buildings packed before there was gzip here
    if p.endswith('.bin') and (b := open(f'{out}/{p}', 'rb').read())[:2] != b'\x1f\x8b': put(p, b)
for w in sys.argv[2:]:
    b = open(f'{LAB}/{w}.run', 'rb').read(); n, nc, nj, _ = struct.unpack('4i', b[:16]); f = A.array('f'); f.frombytes(b[16:]); size = len(f) // n; cols = [f[k::size] for k in range(size)]
    head, body = A.array('f'), A.array('H')
    for c in cols:
        lo, hi = min(c), max(c); head.extend([lo, hi])
        if hi > lo: s = 65535 / (hi - lo); body.extend(int((v - lo) * s + 0.5) for v in c)
    put(f'{w}_run.bin', struct.pack('4i', n, nc, nj, size) + head.tobytes() + body.tobytes()); put(f'{w}_mesh.bin', open(f'{LAB}/{w}.mesh', 'rb').read()); shutil.copy(f'{LAB}/{w}.json', f'{out}/{w}.json'); print(w, n, size, sum(1 for i in range(size) if head[2 * i + 1] > head[2 * i]), os.path.getsize(f'{out}/{w}_run.bin') >> 10, 'KB')
from PIL import Image
pics = sorted((p[:-4], os.path.join(d, p)) for d in (os.path.join(HERE, 'web/land'), os.path.join(HERE, '../src/main/resources/assets/si_atlas/textures/block')) for p in os.listdir(d) if p.endswith('.png'))
all_ = Image.new('RGBA', (32, 32 * len(pics))); [all_.paste(Image.open(p).convert('RGBA'), (0, 32 * i)) for i, (_, p) in enumerate(pics)]; all_.save(f'{out}/skins.png')   # one file for all pictures
js = open(os.path.join(HERE, 'web/studio.js'), encoding='utf-8').read()
i, j = js.index('async function skins(list)'), js.index('// ---- faces made here')
body = js[i:j]; fast = body.replace('async function skins(list) { const more', 'const ALL = ' + repr([n for n, _ in pics]) + ';\nlet skinned; const skins = () => skinned ??= load(ALL); async function load(list) { const more').replace("const im = await createImageBitmap(await get(n + '.png', 'blob'), {", "const im = await createImageBitmap(sheet, 0, 32 * i, 32, 32, {").replace('if (TEX) gl.deleteTexture(TEX);', "const sheet = await get('skins.png', 'blob'); if (TEX) gl.deleteTexture(TEX);"); assert 'sheet, 0' in fast and 'load(ALL)' in fast; js = js[:i] + fast + js[j:]
js = js.replace('await fetch(f)', "await fetch('try/' + f)").replace("get(f + '.mesh', 'arrayBuffer')", "get(f + '_mesh.bin', 'arrayBuffer')").replace("const b = await get(f + '.run', 'arrayBuffer'), h = new Int32Array(b, 0, 4); return {n: h[0], nc: h[1], nj: h[2], f: new Float32Array(b, 16), size: 12 + 2 * h[1] + 12 * h[2]};", "const b = await get(f + '_run.bin', 'arrayBuffer'), h = new Int32Array(b, 0, 4), [n, nc, nj, size] = h, r = new Float32Array(b, 16, 2 * size), v = new Uint16Array(b, 16 + 8 * size), o = new Float32Array(n * size); for (let k = 0, q = 0; k < size; k++) { const lo = r[2 * k], w = (r[2 * k + 1] - lo) / 65535; for (let i = 0; i < n; i++) o[i * size + k] = w > 0 ? lo + w * v[q++] : lo; } return {n, nc, nj, f: o, size};")
js = js.replace("return r[k]();", "return f.endsWith('.bin') ? new Response(r.body.pipeThrough(new DecompressionStream('gzip')))[k]() : r[k]();"); assert "DecompressionStream" in js and "_mesh.bin" in js and "_run.bin" in js; open(f'{out}/studio.js', 'w', encoding='utf-8').write(js); shutil.copy(os.path.join(HERE, 'web/view.js'), out)
