in vec3 Place; uniform mat4 View; uniform vec3 From; uniform vec3 To; uniform vec2 Wide; out vec2 vAt; out vec3 vPlace;
void main() { float t = Place.y * 0.5 + 0.5; vec3 p = mix(From, To, t), side = normalize(cross(To - From, p)); p += side * Place.x * mix(Wide.x, Wide.y, t); vAt = vec2(Place.x, t); vPlace = p; gl_Position = View * vec4(p, 1.0); }
