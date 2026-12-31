#version 150
in vec3 Position;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 Center; // camera-relative centre and scale
uniform vec4 Motion; // seconds, rise, opacity, light
uniform vec3 Shape;  // yaw, radius and height of the sphere centre
uniform vec4 Impact; // local hit and seconds since interception
out vec3 local;
out vec3 grid;
out float height;

void main() {
    float t = Motion.x;
    float u = Position.x;
    float az = u * 1.57079633 + Shape.x;
    // Individual jets race upwards along the shell. The last sheet rolls over the crest.
    float jet = .56 * sin(29.0*u + 7.0*t) + .29 * sin(53.0*u - 11.0*t) + .15 * cos(81.0*u + t);
    float rise = clamp(Motion.y + (.20 * jet - .12 * abs(u))*sin(3.14159265*Motion.y), 0.0, 1.0);
    float bottom = -asin(Shape.z / Shape.y);
    float angle = mix(bottom, 1.57079633, Position.y * rise);
    vec3 normal = vec3(-sin(az)*cos(angle), sin(angle), cos(az)*cos(angle));
    float run = 16.0*angle - t*11.0;
    float wave = .046*sin(17.0*u + .74*run) + .025*sin(41.0*u - run) + .02*jet;
    float dist = distance(normal*Shape.y, Impact.xyz);
    float ring = dist - Impact.w*4.2;
    wave += .18 * exp(-6.0*ring*ring - 2.4*Impact.w) * cos(8.0*ring);
    local = normal * (Shape.y + wave * smoothstep(.0, .14, Position.y) * cos(angle));
    local.xz += vec2(-sin(az), cos(az)) * Position.z * (.48 + .18*jet);
    local.y += .026*abs(Position.z) + .014;
    grid = Position;
    height = angle - bottom;
    gl_Position = ProjMat * ModelViewMat * vec4(Center.xyz + Center.w * local, 1.0);
}
