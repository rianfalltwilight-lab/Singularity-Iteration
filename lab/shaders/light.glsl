// Light: the sky, the sun with its shadow, and the star of HELIOS. All places are relative to the eye.
uniform vec3 SunWay; uniform vec3 SunLight; uniform vec3 SkyLight; uniform vec3 GroundLight; uniform vec3 Haze; uniform vec2 HazeAt;
uniform vec4 Star;       // place, and its power (0: none)
uniform vec4 StarLight;  // colour, and how far the arms are closed
uniform mat4 ShadowView; uniform sampler2D ShadowMap; uniform float Shadows;
vec3 heaven(vec3 d) { float up = sat(d.y * 1.4 + 0.08); vec3 c = mix(Haze, SkyLight * 1.05, pow(up, 0.6)); return d.y < 0.0 ? mix(mix(Haze, SkyLight * 1.05, 0.22), GroundLight, sat(-d.y * 2.0)) : c; }
float sunSeen(vec3 p, vec3 n) {
    if (Shadows < 0.5) return 1.0;
    vec4 s = ShadowView * vec4(p + n * 0.22, 1.0); vec3 q = s.xyz * 0.5 + 0.5; if (any(lessThan(q, vec3(0.0))) || any(greaterThan(q, vec3(1.0)))) return 1.0;
    vec2 px = 1.0 / vec2(textureSize(ShadowMap, 0)); float lit = 0.0;
    for (int y = -1; y < 2; y++) for (int x = -1; x < 2; x++) lit += q.z - 0.0007 < texture(ShadowMap, q.xy + vec2(x, y) * px * 1.1).r ? 1.0 : 0.0;
    return lit / 9.0;
}
// diffuse and shine of one light
vec3 shine(vec3 n, vec3 v, vec3 l, vec3 base, float metal, float rough) {
    float nl = sat(dot(n, l)); vec3 h = normalize(l + v); float nh = sat(dot(n, h)), a = rough * rough, d = nh * nh * (a * a - 1.0) + 1.0, g = a * a / (3.14159 * d * d + 1e-4);
    vec3 f0 = mix(vec3(0.04), base, metal), f = f0 + (1.0 - f0) * pow(1.0 - sat(dot(h, v)), 5.0);
    return (base * (1.0 - metal * 0.75) + min(g, 40.0) * f * 0.25 * (1.0 - rough * 0.3)) * nl;
}
vec3 lit(vec3 p, vec3 n, vec3 base, float metal, float rough, float ao, float seen) {
    vec3 v = normalize(-p), r = reflect(-v, n); float up = n.y * 0.5 + 0.5;
    vec3 c = base * mix(GroundLight * 0.75, SkyLight, up) * (0.30 + 0.70 * ao) * ao * (1.0 - metal * 0.45);
    vec3 f = mix(vec3(0.04), base, metal) + (1.0 - rough) * 0.5 * pow(1.0 - sat(dot(n, v)), 5.0);
    c += heaven(r) * f * ao * (1.0 - rough * 0.65);
    float front = dot(n, SunWay); if (front > 0.0) c += SunLight * shine(n, v, SunWay, base, metal, rough) * sunSeen(p, n);
    if (Star.w > 0.0) { vec3 to = Star.xyz - p; float d2 = dot(to, to); vec3 l = to / sqrt(d2); float wrap = sat(dot(n, l) * 0.9 + 0.1);
        c += StarLight.rgb * Star.w * seen * (shine(n, v, l, base, metal, max(rough, 0.35)) + base * 0.15 * wrap) * 9000.0 / (d2 + 2600.0) * (0.35 + 0.65 * ao); }
    return c;
}
vec3 hazed(vec3 c, vec3 p) { float d = length(p), t = sat((d - HazeAt.x) / (HazeAt.y - HazeAt.x)); return mix(c, Haze, t * t); }
