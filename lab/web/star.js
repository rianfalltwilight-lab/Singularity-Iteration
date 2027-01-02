// SPDX-License-Identifier: Apache-2.0
// The star as Star.java made it: blocks that shine, a glow around them, and the light that falls on everything else.
const {program, LIGHT, maths} = window, {sub, norm, cross, dot} = maths, stars = {};
const index = f => stars[f] ??= (async () => new Float32Array(await (await fetch(f + '.star')).arrayBuffer()))();
// the picture nearest to a moment; each lies in a file of its own, because a whole ignition would not fit into memory
const load = async (f, t) => { const a = await index(f); let b = 0; for (let i = 1; i < a.length; i++) if (Math.abs(a[i] - t) < Math.abs(a[b] - t)) b = i; if (Math.abs(a[b] - t) > 1) return null; return new Uint8Array(await (await fetch(f + '.stars/' + b, {cache: 'no-store'})).arrayBuffer()); };
const gl = document.getElementById('c').getContext('webgl2');
const body = program(`layout(location=6) in vec4 Cell;layout(location=7) in vec4 Hue;uniform mat4 View;uniform vec3 Mid;out vec3 vC;out vec2 vU;out float vF;out float vE;
void main(){int f=gl_VertexID/6,k=gl_VertexID%6;vec2 q=vec2((k==1||k==2||k==4)?1.0:-1.0,(k==2||k==4||k==5)?1.0:-1.0);int a=f/2;float s=(f&1)==0?1.0:-1.0;vec3 c=a==0?vec3(s,q.x,q.y):a==1?vec3(q.x,s,q.y):vec3(q.x,q.y,s);float e=Cell.w/4096.0;vec3 p=Mid+Cell.xyz/256.0+c*e*0.5;gl_Position=View*vec4(p,1.0);vC=Hue.rgb;vU=q;vF=a==1?(s>0.0?1.0:0.84):a==0?0.95:0.90;vE=e;}`,
  LIGHT + `in vec3 vC;in vec2 vU;in float vF;in float vE;out vec4 C;void main(){float m=max(abs(vU.x),abs(vU.y));float edge=m>1.0-0.06/max(vE,0.05)?0.90:1.0;vec3 c=vC*vF*edge;if(Fancy==1){c=c*c;c*=2.6*(0.35+dot(vC,vec3(0.33)));}C=vec4(Fancy==0?c:done(c),1.0);}`);
const glow = program(`uniform mat4 View;uniform vec3 Mid;uniform vec3 Right;uniform vec3 Up;uniform float Far;out vec2 v;void main(){vec2 q=vec2(gl_VertexID&1,gl_VertexID>>1)*2.0-1.0;v=q;gl_Position=View*vec4(Mid+(Right*q.x+Up*q.y)*Far,1.0);}`,
  LIGHT + `in vec2 v;uniform float Core;uniform float Amount;out vec4 C;void main(){float d=length(v);float r=max(0.0,d-Core)/(1.0-Core);float g=pow(max(0.0,1.0-r),3.2)*0.55+pow(max(0.0,1.0-r),11.0)*0.5;if(Fancy==0)g=floor(g*14.0+0.5)/14.0;vec3 c=StarColour*g*Amount;C=vec4(Fancy==0?c*0.8:c,1.0);}`);
const vao = gl.createVertexArray(), buf = gl.createBuffer(); let room = 0;
const spec = X => X.star && X.M && X.ch.radius !== undefined;
const hue = t => { const R = [[0.55, 0.10, 0.02], [1, 0.42, 0.12], [1, 0.70, 0.36], [1, 0.84, 0.62], [1, 0.95, 0.86]], x = Math.min(3.99, Math.max(0, t * 3.1)), i = Math.floor(x), u = x - i; return R[i].map((a, k) => a + (R[i + 1][k] - a) * u); };
await (window.starReady = Promise.resolve());
const shoot = window.paint; window.paint = async s => { if (s.star) window.now = await load(s.star, window.clock(s, s.t ?? 0)); else window.now = null; return shoot(s); };
window.extras.push({
  before(X) { if (!spec(X)) return; const {radius: r, temp, flash, gas} = X.ch, boom = flash < 3 ? 2.6 * (1 - flash / 3) : 0, p = [X.star.at[0] - X.eye[0], X.star.at[1] - X.eye[1], X.star.at[2] - X.eye[2]]; X.power = Math.min(1.3, r * r * 1.05) * Math.min(1.2, temp) ** 2 * (X.s.glare ?? 1) + boom; X.hue = hue(temp + boom * 0.3); X.mid = p; X.star0 = {Star: [...p, X.power], StarColour: X.hue}; },
  solid(X) { if (!spec(X) || !window.now) return; const d = window.now, n = d.length / 12; if (!n) return; gl.bindVertexArray(vao); gl.bindBuffer(gl.ARRAY_BUFFER, buf); if (d.length > room) gl.bufferData(gl.ARRAY_BUFFER, room = Math.max(d.length, 480000), gl.DYNAMIC_DRAW); gl.bufferSubData(gl.ARRAY_BUFFER, 0, d); gl.enableVertexAttribArray(6); gl.vertexAttribPointer(6, 4, gl.SHORT, false, 12, 0); gl.vertexAttribDivisor(6, 1); gl.enableVertexAttribArray(7); gl.vertexAttribPointer(7, 4, gl.UNSIGNED_BYTE, true, 12, 8); gl.vertexAttribDivisor(7, 1); body.set({...X.common, Mid: X.mid}); gl.drawArraysInstanced(gl.TRIANGLES, 0, 36, n); },
  after(X) { if (!spec(X) || X.power < 0.01) return; const r = 17 * X.ch.radius, t = X.turn; gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE); gl.depthMask(false); gl.bindVertexArray(vao); const far = Math.max(8, r * 3.4); glow.set({...X.common, Mid: X.mid, Right: [t[0], t[4], t[8]], Up: [t[1], t[5], t[9]], Far: far, Core: r * 0.96 / far, Amount: Math.min(1.6, X.power) * (X.s.halo ?? 0.8)}); gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4); gl.depthMask(true); gl.disable(gl.BLEND); }
});
