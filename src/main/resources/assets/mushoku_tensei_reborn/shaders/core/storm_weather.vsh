#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform sampler2D Surface;
uniform vec4 Center;  // cloud base relative to eye, radius
uniform vec4 Weather; // base above world minimum, fallback ground, intensity, seed
uniform float RainFall;
uniform float Squall;
out vec2 uv;
out vec4 tint;

vec3 scatter(vec3 cell) {
    vec3 h = fract(cell * vec3(0.1031, 0.11369, 0.13787));
    h += dot(h, h.yzx + 19.19);
    return fract((h.xxy + h.yzz) * h.zyx);
}

float ground(vec2 xz) {
    // The height map stays centred on the column locked when the chant begins.
    ivec2 ij = ivec2(floor(xz + 0.5)) + textureSize(Surface, 0) / 2;
    vec2 h = texelFetch(Surface, ij, 0).rg;
    float encoded = dot(h, vec2(255.0, 65280.0));
    return encoded < 0.5 ? Weather.y : encoded - 1.0 - Weather.x;
}

void main() {
    gl_Position = vec4(0, 0, 2, 1);
    float lod = floor((Position.z + 8.0) / 16.0);
    float spacing = 1.25 * exp2(lod);
    vec3 observer = -Center.xyz;
    observer.y += RainFall;
    vec3 cell = floor(observer / spacing) + Position - vec3(0, 0, lod * 16.0);
    vec3 r = scatter(cell + vec3(Weather.w, lod * 137.0, 11.0));
    vec3 p = (cell + r) * spacing;
    p.y -= RainFall;
    if (p.y >= 0.0 || dot(p.xz, p.xz) >= Center.w * Center.w) return;
    vec3 eye = p + Center.xyz;
    float d = length(eye);
    float level = d / spacing;
    if (level >= 7.0 || (lod > 0.0 && level <= 2.5)) return;
    float fade = (lod > 0.0 ? smoothstep(2.5, 3.5, level) : smoothstep(0.6, 2.2, d))
               * (1.0 - smoothstep(5.0, 7.0, level));
    float floorY = ground(p.xz);
    if (fade < 0.001 || p.y <= floorY) return;

    // The rain follows the same broad drift as the cloud. Far layers lean more and
    // form broken curtains, while close drops stay readable as individual streaks.
    float exterior = 1.0 + smoothstep(0.0, 0.25 * Center.w, length(Center.xz) - Center.w);
    float heading = Weather.w * 0.00017;
    vec2 wind = vec2(cos(heading), -sin(heading));
    float lean = (0.12 + 0.24 * r.x) * (1.0 + 0.042 * d) * exterior;
    vec2 sheet = wind * (RainFall * (0.14 + 0.06 * lod) + r.y * (0.8 + 0.35 * lod));
    p.xz += sheet;
    vec3 tail = vec3(wind * lean, -min(-p.y, (0.12 + 0.24 * r.x) * (1.0 + 0.042 * d) * exterior));
    // Keep both ends of each Squall streak in the same exposed column.
    if (Squall > 0.5) tail = vec3(0.0, -min(lean, p.y - floorY), 0.0);
    float width = (0.005 + 0.00155 * d) * exterior;
    float curtain = 0.68 + 0.32 * smoothstep(0.18, 0.82, sin((cell.x + cell.z) * 0.37 + RainFall * 0.045) * 0.5 + 0.5);
    float opacity = curtain * (0.32 + r.z * 0.18) / (1.0 + d * 0.022 / exterior);
    if (Squall > 0.5) {
        width *= 1.55;
        opacity *= 1.65;
    }
    vec3 side = cross(tail, eye);
    if (dot(side, side) < 0.000001) return;
    int corner = gl_VertexID & 3;
    uv = vec2(corner < 2 ? -1.0 : 1.0, corner == 1 || corner == 2 ? 1.0 : 0.0);
    tint = vec4(vec3(0.79, 0.86, 0.91), Weather.z * opacity * fade);
    vec3 point = eye + tail * uv.y + normalize(side) * width * uv.x;
    gl_Position = ProjMat * ModelViewMat * vec4(point, 1.0);
}
