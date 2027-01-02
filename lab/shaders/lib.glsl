// Shared by every program of ATLAS, in the game (GLSL 150) and in the laboratory (GLSL ES 300).
float sat(float x) { return clamp(x, 0.0, 1.0); }
float hash1(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float hash3(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
vec3 hash33(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yxz + 33.33); return fract((p.xxy + p.yxx) * p.zyx); }
float noise(vec3 p) {
    vec3 i = floor(p), f = p - i; f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash3(i), hash3(i + vec3(1, 0, 0)), f.x), mix(hash3(i + vec3(0, 1, 0)), hash3(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash3(i + vec3(0, 0, 1)), hash3(i + vec3(1, 0, 1)), f.x), mix(hash3(i + vec3(0, 1, 1)), hash3(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
// the colour of something that glows, from dark red (0.2) over orange (1) to white (3)
vec3 glowing(float t) { return vec3(sat(t * 1.3), sat(t * t * 0.52), sat(t * t * t * 0.16)) * t; }
vec3 film(vec3 c) { c = max(c, 0.0); return clamp((c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14), 0.0, 1.0); }

// ---- HELIOS: how much light of the star gets past the basin and the twelve arms. way: from the star. shut: 1 closed, 0 open.
float armHalf(float a) { float t = sat((a - 64.0) / 101.0); return 2.5 + 3.1 * pow(max(0.0, sin(3.14159 * min(1.0, t * 1.15 + 0.02))), 0.9) * (1.0 - 0.35 * t) - 1.1 * t; }
float between(vec3 way, float soft, float shut) {
    vec3 d = normalize(way); float a = degrees(acos(clamp(-d.y, -1.0, 1.0)));
    float past = smoothstep(59.0 - soft * 4.0, 63.0 + soft * 4.0, a);
    float az = degrees(atan(-d.z, d.x)), off = abs(mod(az - 15.0 + 15.0, 30.0) - 15.0); // from the middle of the nearest arm
    float side = radians(off) * sin(radians(a)) * 38.0 - armHalf(a);
    float arm = (1.0 - smoothstep(-soft * 3.0, soft * 3.0 + 0.01, side)) * step(a, 168.0) * shut;
    return past * (1.0 - arm);
}
