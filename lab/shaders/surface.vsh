in vec3 Place; in vec3 Facing; in float Stuff; in vec2 Skin; in vec4 Bake;
uniform mat4 View; uniform mat4 Joint; uniform mat4 World; uniform vec3 Eye;
out vec3 vPlace; out vec3 vNormal; out vec2 vSkin; out vec4 vBake; flat out int vStuff; out vec3 vLocal;
void main() {
    vec4 b = Joint * vec4(Place, 1.0), w = World * b;            // the building's own space, then the world around the eye
    vLocal = b.xyz; vPlace = w.xyz; vNormal = mat3(World) * mat3(Joint) * Facing; vSkin = Skin / 64.0; vBake = Bake; vStuff = int(Stuff + 0.5);
    gl_Position = View * w;
}
