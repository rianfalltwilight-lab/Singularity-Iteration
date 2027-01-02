in vec3 Place; uniform mat4 View; uniform vec4 Ball; uniform vec3 Across; uniform vec3 Up; uniform float Flat; out vec3 vPlace;
void main() { vec3 p = Flat > 0.5 ? Ball.xyz + (Across * Place.x + Up * Place.y) * Ball.w : Ball.xyz + Place * Ball.w; vPlace = p; gl_Position = View * vec4(p, 1.0); }
