// SPDX-License-Identifier: Apache-2.0
// The page where a person walks around a building: studio.js draws, this moves the eye and the clock.
const $ = i => document.getElementById(i), WORKS = {
  array: {name: '驱动阵列', t: 9, cam: [-9, 6.5, -13, 0.3, 3.6, 0.6, 46], plain: 30, size: 90, note: '194 块。风扇由中间 3×3 的驱动方块展开。'},
  combine: {name: '联合循环电站', t: 0, cam: [-52, 27, -46, 4, 6, 0, 44], plain: 52, size: 130, note: '6,662 块。燃机、锅炉、汽轮机依次启动，约 20 秒后开始供电。'},
  garden: {name: '葵园', t: 2, cam: [-58, 34, 62, 0, 14, 0, 50], plain: 52, size: 130, note: '镜子跟着太阳，光落在塔顶。'},
  pillar: {name: '擎天柱', t: 4, cam: [-44, 26, 50, 0, 28, 0, 56], plain: 40, size: 120, note: '用电把重物升上去，放下来再发电。'},
  prometheus: {name: '深层钻机', t: 2, cam: [40, 24, 40, 2, 16, -3, 54], plain: 40, size: 120, note: '钻杆一节一节接上去。'},
  daedalus: {name: '制造中心', t: 6, cam: [-52, 24, 42, -2, 7, 0, 48], plain: 44, size: 120, note: '行车取料，六台机器同时加工。'},
  hyperion: {name: '粒子加速器', t: 6, cam: [-64, 44, -66, 2, 0, 0, 48], plain: 60, size: 130, note: '磁体抬起顶盖，粒子转圈加速，再打到靶上。'},
  vulcan: {name: '地热电站', t: 8, cam: [-44, 30, -40, 4, 9, 6, 48], plain: 60, size: 130, note: '5,717 块。四片井盖滑开，铜色桅杆降进竖井，约 18 秒后汽轮机转起来。'},
  hermes: {name: '货运站', t: 2, cam: [40, 22, -52, 0, 17, -6, 56], plain: 60, size: 130, note: '5,359 块。塔像望远镜一样升起，先射出一个货舱，再接住一个。'},
  tethys: {name: '抽水蓄能电站', t: 20, cam: [-50, 38, -72, 0, 8, -14, 50], plain: 60, size: 130, note: '9,397 块。前 50 秒抽水，之后放水，水位就是存电量。'},
  argus: {name: '变电站', t: 6, cam: [-30, 24, -44, 9, 4, 0, 42], plain: 60, size: 120, note: '3,341 块，8 条线路。30 秒时手动断开一条，约 53 秒时电不够，自动断开次要的线路。'},
  volta: {name: '储能阵列', t: 4, cam: [-34, 24, -36, 1, 4, 4, 44], plain: 60, size: 120, note: '3,932 块，16 座电堆。前 32 秒充电，之后放电；光柱多高就存了多少。'},
  achelous: {name: '水坝', t: 20, cam: [-46, 26, -50, 0, 7, 12, 50], plain: 60, size: 120, note: '9,230 块。约 21 秒时水满，从坝面溢流；50 秒起水电站用水，池中央出现方形旋涡。'},
  alpheus: {name: '水电站', t: 12, cam: [-26, 12, -44, 1, 8, -2, 50], plain: 70, size: 120, note: '9,949 块，4 台水轮。先打隧洞，约 16 秒后开阀，水柱推着水轮转；60 秒停机。'},
  nereus: {name: '海上平台', t: 1, cam: [-38, 20, -54, 0, 7, 0, 50], plain: 60, size: 130, scene: {ground: '-15+soft(x,z,31)*6', sea: -0.11}, note: '6,074 块。约 13 秒展开；水轮随潮流转，吸附架浸海、提起、清洗。一分钟后潮水换向。'}};
let now, t = 0, play = true, hour = 'day', fancy = 0, eye = null, last = 0, busy = false, dirty = true, length = 60, open = false;
const polar = c => { const d = [c[0] - c[3], c[1] - c[4], c[2] - c[5]], r = Math.hypot(...d); return {r, a: Math.atan2(d[0], d[2]), e: Math.asin(d[1] / r), to: c.slice(3, 6), fov: c[6]}; };
const cam = () => { const {r, a, e, to, fov} = eye; return [to[0] + r * Math.cos(e) * Math.sin(a), Math.max(0.4, to[1] + r * Math.sin(e)), to[2] + r * Math.cos(e) * Math.cos(a), ...to, fov]; };
async function choose(k) { now = k; const w = WORKS[k]; $('say').textContent = '正在读取' + w.name + '…'; for (const b of $('works').children) b.setAttribute('aria-pressed', b.dataset.w == k); eye = polar(w.cam); t = w.t; dirty = true; try { await window.ready; const r = await run(k); if (now != k) return; length = r.n / 20 - 0.1; $('time').max = length; await paint(spec()); $('say').textContent = w.note; } catch (e) { $('say').textContent = '没能显示：' + e.message; } }
const spec = () => { const w = WORKS[now], c = $('c'), px = Math.min(devicePixelRatio || 1, 2); return {w: c.clientWidth, h: c.clientHeight, ss: px, work: now, run: now, t, cam: cam(), plain: w.plain, size: w.size, scene: w.scene, hour, fancy, shade: 50}; };
async function frame(ms) { requestAnimationFrame(frame); const dt = Math.min(0.1, (ms - last) / 1000); last = ms; if (!open || !now || busy || !runs[now]) return; if (play) { t += dt; if (t > length) t = 0; $('time').value = t; } if (!play && !dirty) return; busy = true; dirty = false; try { await paint(spec()); } finally { busy = false; } }
$('works').innerHTML = Object.entries(WORKS).map(([k, w]) => `<button type="button" data-w="${k}" aria-pressed="false">${w.name}</button>`).join('');
$('works').onclick = e => { const b = e.target.closest('button'); if (b) choose(b.dataset.w); };
$('play').onclick = () => { play = !play; $('play').textContent = play ? '暂停' : '播放'; }; $('time').oninput = e => { t = +e.target.value; dirty = true; };
$('hour').onchange = e => { hour = e.target.value; dirty = true; }; $('fancy').onchange = e => { fancy = e.target.checked ? 1 : 0; dirty = true; };
const hands = new Map(), c = $('c'); let far = 0;
c.onpointerdown = e => { c.setPointerCapture(e.pointerId); hands.set(e.pointerId, [e.clientX, e.clientY]); far = 0; };
c.onpointerup = c.onpointercancel = e => { hands.delete(e.pointerId); far = 0; };
c.onpointermove = e => { const p = hands.get(e.pointerId); if (!p || !eye) return; const dx = e.clientX - p[0], dy = e.clientY - p[1]; hands.set(e.pointerId, [e.clientX, e.clientY]); if (hands.size == 1 && !e.shiftKey && !(e.buttons & 2)) { eye.a -= dx * 0.006; eye.e = Math.max(-0.2, Math.min(1.5, eye.e + dy * 0.006)); } else if (hands.size == 1) shift(dx, dy); else { const [a, b] = [...hands.values()], d = Math.hypot(a[0] - b[0], a[1] - b[1]); if (far) zoom(far / d); far = d; shift(dx / 2, dy / 2); } dirty = true; };
const shift = (dx, dy) => { const k = eye.r * 0.0016, s = Math.sin(eye.a), q = Math.cos(eye.a); eye.to[0] -= dx * k * q; eye.to[2] += dx * k * s; eye.to[1] = Math.max(0, eye.to[1] + dy * k); }, zoom = f => { eye.r = Math.max(2, Math.min(140, eye.r * f)); dirty = true; };
c.addEventListener('wheel', e => { if (!eye) return; e.preventDefault(); zoom(Math.exp(e.deltaY * 0.0012)); }, {passive: false}); c.oncontextmenu = e => e.preventDefault();
c.onkeydown = e => { const k = {ArrowLeft: [0.08, 0], ArrowRight: [-0.08, 0], ArrowUp: [0, 0.06], ArrowDown: [0, -0.06]}[e.key]; if (k && eye) { e.preventDefault(); eye.a += k[0]; eye.e = Math.max(-0.2, Math.min(1.5, eye.e + k[1])); dirty = true; } else if (e.key == '+' || e.key == '=') zoom(0.9); else if (e.key == '-') zoom(1.1); };
new ResizeObserver(() => dirty = true).observe(c); new IntersectionObserver(l => { open = l[0].isIntersecting; if (open && !now) choose('array'); }, {rootMargin: '100px'}).observe(c); requestAnimationFrame(frame);
