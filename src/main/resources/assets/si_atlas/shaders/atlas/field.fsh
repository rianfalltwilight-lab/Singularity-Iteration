//#include lib.glsl
// The mirror of light around the star: what 24 coherent waves make together on a ball. Part 0: the ball. Part 1: a beam. Part 2: the front of the ignition.
in vec3 vPlace; uniform vec4 Ball; uniform int Part; uniform float Clock; uniform float Size; uniform vec4 Mood; uniform float Exposure;
uniform vec3 Source[24]; uniform float Held[6]; uniform vec3 Origin; uniform mat3 Back;
out vec4 Color;
void main() {
    vec3 ray = normalize(vPlace), n = normalize(vPlace - Ball.xyz); float mu = abs(dot(n, ray)); vec3 b = Back * (vPlace - Ball.xyz); // the building's own directions, from the middle
    if (Part == 2) { float e = pow(1.0 - mu, 3.0); Color = vec4(vec3(1.0, 0.85, 0.62) * e * Mood.w * Exposure, 0.0); return; }
    vec2 sum = vec2(0.0); float on = 0.0;
    for (int i = 0; i < 24; i++) { float h = Held[(i / 2) % 6]; if (h < 0.01) continue; float d = length(b - Source[i]), wild = (1.0 - h) * (sin(Clock * (2.0 + float(i % 5))) * 3.0 + float(i) * 2.4), a = d * 3.4 - Clock * 2.0 * (1.0 - h) + wild, w = h * (0.35 + 0.65 * sat(dot(normalize(Source[i]), normalize(b)) * 0.5 + 0.5)); sum += w * vec2(cos(a), sin(a)); on += w; }
    float field = on > 0.0 ? dot(sum, sum) / (on * on) : 0.0, all = on / 15.0;
    float fringe = smoothstep(0.05, 0.9, field * 3.0), edge = pow(1.0 - mu, 2.5);
    // knots: where the corners of blocks lie on the ball, small crosses, as the lattice sight draws them
    vec3 corner = floor(b + 0.5), off = abs(b - corner); float far = length(vPlace), m = max(off.x, max(off.y, off.z)), mid = off.x + off.y + off.z - m - min(off.x, min(off.y, off.z)), least = min(off.x, min(off.y, off.z));
    float thick = 0.035 + far * 0.0006, cross_ = step(mid, thick) * step(m, 0.24) * step(abs(length(corner) - Size), 0.5) * sat(1.6 - far / 90.0), pulse = 0.55 + 0.45 * sin(Clock * 2.2 - length(corner.xz) * 0.35 + corner.y * 0.2);
    vec3 c = vec3(0.30, 0.55, 1.0) * (fringe * 0.16 + edge * 0.20) + vec3(0.78, 0.92, 1.0) * cross_ * (0.35 + 0.65 * sat(field * 4.0)) * pulse;
    Color = vec4(c * sat(all * 1.25) * Mood.x * Exposure, 0.0);
}
