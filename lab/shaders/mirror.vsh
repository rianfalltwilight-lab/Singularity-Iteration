// The mirrors of a field: one mesh, many places. Each finds for itself how it must stand (Garden.facing is the same rule in Java).
in vec3 Place; in vec3 Facing; in float Stuff; in vec2 Skin; in vec4 Bake; in vec3 Post;
uniform mat4 View; uniform mat4 World; uniform vec3 To; uniform vec3 Sun; uniform float Aim;
out vec3 vPlace; out vec3 vNormal; out vec2 vSkin; out vec4 vBake; flat out int vStuff; out vec3 vLocal;
void main() {
    vec3 way = normalize(To - Post), n = normalize(way + Sun), rest = normalize(vec3(way.x * 0.05, 1.0, way.z * 0.05 + 0.001)), miss = normalize(n + vec3(way.z, 0.15, -way.x) * 0.06);
    n = Aim > 0.72 ? normalize(mix(miss, n, smoothstep(0.72, 0.95, Aim))) : normalize(mix(rest, miss, smoothstep(0.0, 0.72, Aim)));
    vec3 x = normalize(cross(vec3(0.0, 1.0, 0.0), n)), y = cross(n, x); mat3 m = mat3(x, y, n); vec3 p = Post + m * Place;
    vec4 w = World * vec4(p, 1.0); vLocal = p; vPlace = w.xyz; vNormal = mat3(World) * m * Facing; vSkin = Skin / 64.0; vBake = vec4(1.0, 1.0, 0.0, 0.0); vStuff = int(Stuff + 0.5); gl_Position = View * w;
}
