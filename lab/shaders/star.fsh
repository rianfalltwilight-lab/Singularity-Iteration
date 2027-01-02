//#include lib.glsl
// The star. Part 0: its face (a ball, with depth). Part 1: corona and prominences (a flat piece that faces the eye, added to the picture).
in vec3 vPlace; uniform vec4 Ball; uniform int Part; uniform float Clock; uniform float Size; uniform vec4 Mood; uniform float Exposure; uniform float Quality;
// Mood: temperature (1: design), light (0..1), plasma (1: only a glow of thin gas), flash (1 at the moment of ignition)
out vec4 Color;
// activity: five pairs of spots, north and south in turn; each pair is two feet of a bundle of field lines
vec4 pairOf(int i) { float a = float(i) * 2.39996 + 0.4, b = (mod(float(i), 2.0) < 0.5 ? 1.0 : -1.0) * (0.24 + 0.09 * float(i % 3)); return vec4(cos(a) * cos(b), sin(b), sin(a) * cos(b), 0.13 + 0.035 * float((i * 7) % 4)); }
vec3 eastOf(vec3 c) { return normalize(cross(vec3(0.0, 1.0, 0.0), c) + c.yzx * 0.12); }
mat3 spin(float a) { float c = cos(a), s = sin(a); return mat3(c, 0.0, -s, 0.0, 1.0, 0.0, s, 0.0, c); }
vec2 cells(vec3 p) { // distance to the nearest middle and to the edge between two cells
    vec3 i = floor(p), f = p - i; float a = 9.0, b = 9.0;
    for (int z = -1; z < 2; z++) for (int y = -1; y < 2; y++) for (int x = -1; x < 2; x++) { vec3 o = vec3(x, y, z), r = o + 0.15 + 0.7 * hash33(i + o) - f; float d = dot(r, r); if (d < a) { b = a; a = d; } else if (d < b) b = d; }
    return vec2(sqrt(a), sqrt(b) - sqrt(a));
}
float granules(vec3 s, float k, float t) { vec2 c = cells(s * k + vec3(0.0, t, t * 0.7)); return smoothstep(0.0, 0.32, c.y) * (1.0 - 0.35 * c.x); }
vec3 tint(float x) { // colour by brightness of the surface
    vec3 a = vec3(0.30, 0.02, 0.0), b = vec3(1.0, 0.25, 0.03), c = vec3(1.0, 0.63, 0.16), d = vec3(1.0, 0.90, 0.62), e = vec3(1.0, 0.99, 0.95);
    return x < 0.25 ? mix(a, b, x * 4.0) : x < 0.55 ? mix(b, c, (x - 0.25) / 0.3) : x < 0.85 ? mix(c, d, (x - 0.55) / 0.3) : mix(d, e, sat((x - 0.85) / 0.35));
}
void main() {
    vec3 ray = normalize(vPlace); float r = Size;
    if (Part == 0) {
        vec3 n = normalize(vPlace - Ball.xyz); float mu = sat(dot(n, -ray));
        // texels of an eighth of a block: the surface belongs to the same world as the blocks
        float fineness = length(vPlace) * 0.0016; vec3 s0 = n; if (fineness < 0.10) s0 = normalize((floor(n * r * 8.0) + 0.5) / (r * 8.0));
        float lat = s0.y, turn = Clock * 0.035; vec3 s = spin(turn) * s0;
        // the equator runs ahead: two pictures that fade into each other, so nothing is ever wound up
        float u = fract(Clock / 40.0), w = fract(u + 0.5), g = 0.0, big = 0.0;
        for (int k = 0; k < 2; k++) { float q = k == 0 ? u : w, m = 1.0 - abs(2.0 * q - 1.0); vec3 e = spin((q - 0.5) * 0.5 * (0.6 - lat * lat)) * s; float size = clamp(r / 13.0, 0.25, 1.0);
            g += m * (granules(e, 15.0 * size, Clock * 0.05) * 0.62 + granules(e + 3.1, 34.0 * size, Clock * 0.11) * 0.38 * Quality + 0.19 * (1.0 - Quality)); big += m * (noise(e * 3.5 + Clock * 0.02) * 0.6 + noise(e * 8.0 - Clock * 0.03) * 0.4); }
        float dark = 0.0, bright = 0.0;
        for (int i = 0; i < 5; i++) { vec4 c = pairOf(i); vec3 e = eastOf(c.xyz); float rough = (noise(s * 26.0) - 0.5) * 0.05;
            for (int k = -1; k < 2; k += 2) { float f = float(k), d = length(s - normalize(c.xyz + e * c.w * 1.05 * f)) + rough, z = c.w * (k < 0 ? 0.42 : 0.30); dark = max(dark, smoothstep(z, z * 0.72, d) * 0.55 + smoothstep(z * 0.55, z * 0.42, d) * 0.45); }
            bright = max(bright, smoothstep(c.w * 2.6, c.w * 0.9, length(s - c.xyz) + rough * 3.0) * smoothstep(0.35, 0.75, noise(s * 17.0 + Clock * 0.04))); }
        float x = 0.66 + 0.55 * (g - 0.42) + 0.34 * (big - 0.5); x *= 1.0 - dark * 0.72; x += bright * 0.16 * (1.35 - mu);
        x *= 0.44 + 0.56 * pow(mu, 0.55); // the edge is seen higher up, where it is cooler
        x = x * (0.55 + 0.45 * Mood.x) + (Mood.x - 1.0) * 0.16 + Mood.w * 0.8; vec3 c = tint(x) * (0.25 + 1.05 * x) * (0.5 + 0.75 * Mood.y);
        float rim = pow(1.0 - mu, 6.0); c += vec3(1.0, 0.22, 0.10) * rim * 0.9 * Mood.y; // chromosphere
        vec3 thin = vec3(0.62, 0.20, 0.78) * (0.18 + 0.6 * pow(1.0 - mu, 1.5)) + vec3(0.95, 0.45, 0.65) * pow(mu, 2.0) * 0.35 * (0.6 + 0.8 * big);
        float veil = Mood.z; Color = vec4(film(mix(c, thin, veil) * Exposure), mix(1.0, pow(mu, 0.9) * (0.25 + 0.75 * sat(big * 1.5 - 0.25)) * 0.9, veil)); return;
    }
    if (Part == 2) { float d = length(vPlace - Ball.xyz) / Ball.w; Color = vec4(vec3(1.0, 0.70, 0.38) * (0.16 * exp(-d * 7.0) + 0.05 * exp(-d * 2.6)) * (1.0 - smoothstep(0.6, 1.0, d)) * Mood.y * Mood.x * Exposure, 0.0); return; } // dazzle, over everything
    // ---- around it
    vec3 o = -Ball.xyz / r; float b = dot(o, ray), c0 = dot(o, o) - 1.0, near2 = dot(o, o) - b * b, close = sqrt(near2); vec3 light = vec3(0.0);
    float edge = 1.0 - smoothstep(0.72, 1.0, length(vPlace - Ball.xyz) / Ball.w); if (edge <= 0.0) discard;
    bool face = near2 < 1.0 && Mood.z < 0.5; float over = max(close - 1.0, 0.0);
    // the glow of the eye and the air
    light += mix(vec3(1.0, 0.52, 0.16), vec3(1.0, 0.82, 0.55), Mood.y) * (0.20 * exp(-over * 2.6) + 0.55 * exp(-over * 11.0)) * Mood.y * (face ? 0.35 : 1.0) * (0.6 + 0.4 * Mood.x);
    light += vec3(1.0, 0.95, 0.85) * Mood.w * exp(-over * 1.1) * 2.2;
    light += vec3(0.7, 0.3, 0.9) * Mood.z * 0.12 * exp(-over * 4.0);
    if (Mood.y > 0.02 && Mood.z < 0.99) {
        float half_ = sqrt(max(0.0, 6.0 - near2)), from = -b - half_, to = face ? -b - sqrt(max(0.0, 1.0 - near2)) : -b + half_; int steps = Quality > 0.5 ? 30 : 14; float dt = (to - from) / float(steps), jitter = hash1(gl_FragCoord.xy); mat3 turn = spin(Clock * 0.035);
        for (int k = 0; k < steps; k++) {
            vec3 p = turn * (o + ray * (from + dt * (float(k) + jitter))); float d = length(p); vec3 n = p / d; if (d < 1.0) continue;
            // streamers: the gas follows the field, closed near the equator and open at the poles
            float flow = noise(n * 5.0 + vec3(0.0, 0.0, Clock * 0.03)) * 0.65 + noise(n * 13.0 - vec3(0.0, Clock * 0.05, d * 1.2)) * 0.35, belt = 0.55 + 0.45 * smoothstep(0.75, 0.2, abs(n.y)) + 0.35 * smoothstep(0.82, 1.0, abs(n.y));
            light += vec3(1.0, 0.80, 0.58) * pow(flow, 2.6) * belt * exp(-(d - 1.0) * 3.4) * dt * 1.15 * Mood.y;
            // prominences: arches from one spot of a pair to the other
            if (d < 1.55) for (int i = 0; i < 5; i++) { vec4 q = pairOf(i); if (dot(n, q.xyz) < 0.72) continue; vec3 e = eastOf(q.xyz), m = q.xyz * 0.985, v = p - m; float ex = dot(v, e), up = dot(v, q.xyz), no = dot(v, cross(e, q.xyz)), R = q.w * (1.15 + 0.12 * sin(Clock * 0.21 + float(i) * 1.7));
                float ring = length(vec2(ex, up * 0.8)) - R, tube = length(vec2(ring, no)), w = 0.022 + 0.016 * noise(vec3(atan(up, ex) * 5.0 - Clock * 0.35, float(i), ring * 30.0));
                light += vec3(1.0, 0.30, 0.13) * exp(-tube * tube / (w * w)) * step(0.0, up) * dt * 9.0 * Mood.y; }
        }
    }
    light *= Exposure; float a = max(light.r, max(light.g, light.b)); Color = vec4(light / (1.0 + a * 0.55) * edge, 0.0);
}
