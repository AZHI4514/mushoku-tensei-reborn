#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform sampler2D Surface;
uniform vec4 Center; // storm centre relative to eye, radius
uniform vec4 Gust;   // intensity, seed, travelled distance, wind angle
uniform float BaseHeight;
out vec2 uv;
out vec4 tint;

vec3 scatter(vec3 cell) {
    vec3 h = fract(cell * vec3(0.1031, 0.11369, 0.13787));
    h += dot(h, h.yzx + 19.19);
    return fract((h.xxy + h.yzz) * h.zyx);
}

float ground(vec2 xz) {
    ivec2 ij = ivec2(floor(xz + 0.5)) + textureSize(Surface, 0) / 2;
    vec2 h = texelFetch(Surface, ij, 0).rg;
    float encoded = dot(h, vec2(255.0, 65280.0));
    return encoded < 0.5 ? 0.0 : encoded - 1.0 - BaseHeight;
}

void main() {
    gl_Position = vec4(0, 0, 2, 1);
    const float spacing = 2.5;
    vec2 cell = floor(-Center.xz / spacing) + Position.xz;
    vec3 r = scatter(vec3(cell, Gust.y));
    vec2 direction = vec2(cos(Gust.w), -sin(Gust.w));
    float phase = fract(Gust.z / 16.0 + r.z);
    vec2 xz = (cell + r.xy) * spacing + direction * (phase - 0.5) * 20.0;
    float radius = length(xz);
    if (radius >= Center.w) return;

    float floorY = ground(xz);
    if (floorY >= 0.0) return;
    float lift = 0.45 + 2.8 * r.y + 0.6 * sin(phase * 3.14159);
    vec3 eye = vec3(xz.x, floorY + lift, xz.y) + Center.xyz;
    float distanceToEye = length(eye);
    float detailFade = smoothstep(2.0, 5.0, distanceToEye) * (1.0 - smoothstep(18.0, 28.0, distanceToEye));
    float edgeFade = 1.0 - smoothstep(Center.w - 12.0, Center.w, radius);
    float cycleFade = smoothstep(0.0, 0.14, min(phase, 1.0 - phase));
    float opacity = Gust.x * detailFade * edgeFade * cycleFade * (0.16 + 0.20 * r.z);
    if (opacity < 0.001) return;

    float lengthAlongWind = min(2.0 + 3.5 * r.x, Center.w - radius);
    vec3 tail = vec3(direction.x, 0.12 * cos(phase * 3.14159), direction.y) * lengthAlongWind;
    vec3 side = cross(tail, eye);
    if (dot(side, side) < 0.000001) return;
    float width = r.z < 0.32 ? 0.32 + 0.24 * r.x : 0.035 + 0.045 * r.y;
    int corner = gl_VertexID & 3;
    uv = vec2(corner < 2 ? -1.0 : 1.0, corner == 1 || corner == 2 ? 1.0 : 0.0);
    tint = vec4(vec3(0.68, 0.78, 0.82), opacity);
    vec3 point = eye + tail * (uv.y - 0.5) + normalize(side) * width * uv.x;
    gl_Position = ProjMat * ModelViewMat * vec4(point, 1.0);
}
