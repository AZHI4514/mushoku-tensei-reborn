#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform sampler2D Surface;
uniform vec4 Center;  // cloud base relative to eye, radius
uniform vec4 Weather; // base above world minimum, fallback ground, intensity, seed
uniform float RainFall;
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
    if (fade < 0.001 || p.y <= ground(p.xz)) return;

    // Wind is expressed by the moving cloud volume, never by sideways rain particles.
    float exterior = 1.0 + smoothstep(0.0, 0.25 * Center.w, length(Center.xz) - Center.w);
    vec3 tail = vec3(0, min(-p.y, (0.12 + 0.24 * r.x) * (1.0 + 0.042 * d) * exterior), 0);
    float width = (0.005 + 0.00155 * d) * exterior;
    float opacity = (0.32 + r.z * 0.18) / (1.0 + d * 0.022 / exterior);
    vec3 side = cross(tail, eye);
    if (dot(side, side) < 0.000001) return;
    int corner = gl_VertexID & 3;
    uv = vec2(corner < 2 ? -1.0 : 1.0, corner == 1 || corner == 2 ? 1.0 : 0.0);
    tint = vec4(vec3(0.79, 0.86, 0.91), Weather.z * opacity * fade);
    vec3 point = eye + tail * uv.y + normalize(side) * width * uv.x;
    gl_Position = ProjMat * ModelViewMat * vec4(point, 1.0);
}
