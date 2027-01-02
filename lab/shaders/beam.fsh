//#include lib.glsl
in vec2 vAt; in vec3 vPlace; uniform vec4 Tone; uniform float Clock; uniform float Exposure; out vec4 Color;
void main() { float e = 1.0 - abs(vAt.x), a = e * e * (0.35 + 0.65 * smoothstep(0.0, 0.08, vAt.y)) * (1.0 - smoothstep(0.75, 1.0, vAt.y)) * (0.85 + 0.15 * sin(vAt.y * 60.0 - Clock * 14.0)); Color = vec4(Tone.rgb * Tone.a * a * Exposure, 0.0); }
