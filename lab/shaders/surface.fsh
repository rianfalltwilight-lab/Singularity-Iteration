//#include lib.glsl
//#include light.glsl
in vec3 vPlace; in vec3 vNormal; in vec2 vSkin; in vec4 vBake; flat in int vStuff; in vec3 vLocal;
uniform float Lamps; uniform float Heat; uniform vec4 Glow; uniform float Clear; uniform float Exposure; uniform float Clock; uniform vec4 Ghost;
out vec4 Color;
// one line of w texels every s blocks, in texels of 1/32 block
float line(float x, float s, float w) { float t = mod(x, s) * 32.0; return step(t, w); }
void main() {
    bool glass = vStuff == 6; if (glass != (Clear > 0.5)) discard;
    vec3 n = normalize(vNormal); if (!gl_FrontFacing) n = -n;
    vec2 wide = fwidth(vSkin); float blur = max(wide.x, wide.y) * 32.0, fine = sat(1.6 - blur * 0.8), middle = sat(1.5 - blur * 0.12);
    vec2 t = (floor(vSkin * 32.0) + 0.5) / 32.0, q = floor(vSkin * 32.0), h = floor(vSkin * 16.0);
    float g1 = (hash1(q) - 0.5) * fine, g2 = (hash1(floor(q / vec2(6.0, 1.0)) + 7.0) - 0.5) * fine, g3 = (hash1(floor(vSkin / vec2(2.0, 2.0)) + 3.0) - 0.5) * middle;
    vec3 base = vec3(0.5), glow = vec3(0.0); float metal = 0.0, rough = 0.6, ao = vBake.x; ao *= ao * 0.35 + 0.65;
    if (vStuff == 0) {              // rolled sheet, 2 x 2 blocks, with a seam and four rivets
        base = vec3(0.83, 0.845, 0.865) * (1.0 + g2 * 0.045 + g3 * 0.05); metal = 0.35; rough = 0.42 + g3 * 0.1;
        float seam = max(line(vSkin.x, 2.0, 1.0), line(vSkin.y, 2.0, 1.0)), lip = max(line(vSkin.x - 1.0 / 32.0, 2.0, 1.0), line(vSkin.y - 1.0 / 32.0, 2.0, 1.0));
        base *= 1.0 - seam * 0.42 * fine; base += lip * 0.05 * fine * (1.0 - seam);
        vec2 r = mod(q, 64.0); r = min(r, 64.0 - r) - 5.0; float rivet = step(abs(r.x), 1.0) * step(abs(r.y), 1.0) * fine; base *= 1.0 - rivet * 0.16; base += rivet * step(0.5, r.y + 0.1) * 0.13;
    } else if (vStuff == 1) {       // graphite steel
        base = vec3(0.105, 0.112, 0.128) * (1.0 + g1 * 0.25 + g2 * 0.15); metal = 0.55; rough = 0.5; base += line(vSkin.y, 4.0, 1.0) * 0.05 * fine;
    } else if (vStuff == 2) {       // turned steel
        base = vec3(0.56, 0.575, 0.60) * (1.0 + (hash1(vec2(q.y, 3.0)) - 0.5) * 0.18 * fine); metal = 0.85; rough = 0.3;
    } else if (vStuff == 3) {       // concrete: pours of four blocks, some pores
        base = vec3(0.47, 0.465, 0.45) * (1.0 + g1 * 0.10 + (hash1(h * 0.25) - 0.5) * 0.05 * fine + g3 * 0.04); rough = 0.9;
        base *= 1.0 - max(line(vSkin.x, 4.0, 1.0), line(vSkin.y, 4.0, 1.0)) * 0.3 * fine; base *= 1.0 - step(0.985, hash1(h)) * 0.25 * fine;
    } else if (vStuff == 4) {       // chequer plate
        vec2 c = mod(q, 16.0); float a = mod(floor(q.x / 8.0) + floor(q.y / 8.0), 2.0); vec2 e = mod(q, 8.0) - 3.5; float s = a < 0.5 ? abs(e.x - e.y) : abs(e.x + e.y); float bar = step(s, 1.1) * step(abs(e.x), 2.6);
        base = vec3(0.235, 0.245, 0.265) * (1.0 + g1 * 0.08); base += bar * 0.09 * fine; base *= 1.0 - max(line(vSkin.x, 2.0, 1.0), line(vSkin.y, 2.0, 1.0)) * 0.35 * fine; metal = 0.5; rough = 0.55;
    } else if (vStuff == 5) { base = vec3(0.78, 0.43, 0.26) * (1.0 + (hash1(vec2(q.y, 9.0)) - 0.5) * 0.12 * fine); metal = 0.9; rough = 0.34;
    } else if (vStuff == 6) {       // glass: dark, and a mirror when seen from the side
        vec3 v = normalize(-vPlace); float f = 0.06 + 0.6 * pow(1.0 - sat(abs(dot(n, v))), 4.0); vec3 c = heaven(reflect(-v, n)) * f + vec3(0.01, 0.02, 0.03);
        c += SunLight * pow(sat(dot(reflect(-v, n), SunWay)), 900.0) * 8.0; if (Star.w > 0.0) { vec3 l = normalize(Star.xyz - vPlace); c += StarLight.rgb * Star.w * pow(sat(dot(reflect(-v, n), l)), 160.0) * vBake.y * 1.2; }
        Color = vec4(film(hazed(c, vPlace) * Exposure), sat(0.20 + f)); return;
    } else if (vStuff == 7) { base = vec3(0.6, 0.58, 0.54); glow = vec3(1.0, 0.86, 0.64) * (0.06 + 2.3 * Lamps);
    } else if (vStuff == 8) { base = vec3(0.93, 0.45, 0.07); rough = 0.5; glow = base * 0.25 * Lamps;
    } else if (vStuff == 9) { base = vec3(0.95, 0.97, 0.98); metal = 1.0; rough = 0.04;
    } else if (vStuff == 10) {      // cells: dark blue squares of half a block between fine silver lines
        vec2 c = mod(q, 16.0); float net = max(step(c.x, 0.5), step(c.y, 0.5)), bus = step(abs(c.x - 8.0), 0.5); vec2 id = floor(q / 16.0);
        base = mix(vec3(0.018, 0.03, 0.085), vec3(0.03, 0.035, 0.11), hash1(id)) ; base = mix(base, vec3(0.45, 0.47, 0.5), (net * 0.8 + bus * 0.35) * middle); metal = 0.3; rough = 0.16;
    } else if (vStuff == 11) {      // tubes that glow with the heat in the basin
        base = vec3(0.16, 0.13, 0.12); metal = 0.7; rough = 0.45; float w = Heat * (0.93 + 0.14 * noise(vLocal * 0.35 + vec3(0.0, Clock * 0.25, 0.0))); glow = glowing(w * 1.5) * smoothstep(0.03, 0.2, w) * 1.3;
    } else if (vStuff == 12) { base = vec3(0.1); glow = mix(vec3(1.0, 0.45, 0.05), vec3(0.15, 1.0, 0.45), step(0.5, Glow.y)) * 1.6 * Lamps;
    } else if (vStuff == 13) { base = vec3(0.045); rough = 0.85;
    } else if (vStuff == 14) { base = vec3(0.05, 0.05, 0.12); rough = 0.1; metal = 0.3; glow = mix(vec3(0.28, 0.5, 1.0), vec3(0.75, 0.95, 1.0), Glow.x) * Glow.x * 3.2;
    } else { base = vec3(0.88, 0.63, 0.27) * (1.0 + g2 * 0.08) * 0.9; metal = 0.95; rough = 0.36; base *= 1.0 - max(line(vSkin.x, 1.0, 1.0), line(vSkin.y, 1.0, 1.0)) * 0.25 * fine; }
    vec3 c = lit(vPlace, n, base, metal, rough, ao, vBake.y) + glow;
    // lamps light the walls near them: a soft warm light from above inside the buildings
    c += base * vec3(1.0, 0.83, 0.60) * Lamps * (vBake.z * vBake.z * 4.0 + (1.0 - vBake.x) * 0.10) * (1.0 - metal * 0.35);
    c = film(hazed(c, vPlace) * Exposure);
    if (Ghost.a > 0.0) { float e = pow(1.0 - sat(abs(dot(n, normalize(-vPlace)))), 1.5); Color = vec4(Ghost.rgb * (0.25 + e), Ghost.a * (0.2 + 0.8 * e)); return; }
    Color = vec4(c, 1.0);
}
