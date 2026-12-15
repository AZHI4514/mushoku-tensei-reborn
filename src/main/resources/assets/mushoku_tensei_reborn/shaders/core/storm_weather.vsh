#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform sampler2D Surface;
uniform vec4 Center;  // cloud base relative to eye, radius
uniform vec4 Weather; // base above world minimum, fallback ground, intensity, seed
uniform vec4 Motion;  // cosine and sine of sampling angle, travel, speed (zero for vertical rain)
out vec2 uv;
out vec4 tint;

vec3 scatter(vec3 cell) {
    vec3 h = fract(cell * vec3(0.1031, 0.11369, 0.13787));
    h += dot(h, h.yzx + 19.19);
    return fract((h.xxy + h.yzz) * h.zyx);
}

float ground(vec2 xz) {
    // The height map stays centred on the locked column while the spray expands.
    ivec2 ij = ivec2(floor(xz + 0.5)) + textureSize(Surface, 0) / 2;
    vec2 h = texelFetch(Surface, ij, 0).rg;
    float encoded = dot(h, vec2(255.0, 65280.0));
    return encoded < 0.5 ? Weather.y : encoded - 1.0 - Weather.x;
}

void main() {
    gl_Position = vec4(0, 0, 2, 1);
    bool spray = Motion.w > 0.0;
    float lod = floor((Position.z + 8.0) / 16.0);
    float spacing = (spray ? 2.4 : 1.25) * exp2(lod);
    // Find nearby cells in the rotating grid, then transform their centres back to world space.
    // Rain keeps its own vertical grid and never receives the horizontal rotation.
    mat2 rotation = mat2(Motion.x, Motion.y, -Motion.y, Motion.x);
    vec3 observer = -Center.xyz;
    if (spray) observer.xz = rotation * observer.xz;
    else observer.y += Motion.z;
    vec3 cell = floor(observer / spacing) + Position - vec3(0, 0, lod * 16.0);
    vec3 r = scatter(cell + vec3(Weather.w, lod * 137.0, spray ? 79.0 : 11.0));
    vec3 p = (cell + r) * spacing;
    if (spray) p.xz = transpose(rotation) * p.xz;
    else p.y -= Motion.z;
    if (p.y >= 0.0 || dot(p.xz, p.xz) >= Center.w * Center.w) return;
    vec3 eye = p + Center.xyz;
    float d = length(eye);
    float level = d / spacing;
    if (level >= 7.0 || (lod > 0.0 && level <= 2.5)) return;
    float fade = (lod > 0.0 ? smoothstep(2.5, 3.5, level) : smoothstep(0.6, 2.2, d))
               * (1.0 - smoothstep(5.0, 7.0, level));
    if (fade < 0.001 || p.y <= ground(p.xz)) return;

    vec3 tail;
    float width, opacity;
    if (spray) {
        float gust = smoothstep(5.0, 21.0, Motion.w);
        float span = (0.45 + 0.9 * gust) * (0.5 + r.y) * (1.0 + 0.033 * d);
        // The tail ends at an earlier point on this orbit. Limit its angle near the eye.
        float arc = min(0.45, span / max(0.01, length(p.xz)));
        vec2 previous = cos(arc) * p.xz + sin(arc) * vec2(-p.z, p.x);
        tail = vec3(previous.x - p.x, 0.055 * sin(cell.x + Motion.z * 0.23) * span, previous.y - p.z);
        vec3 tip = p + tail;
        if (tip.y >= 0.0 || length(tip.xz) >= Center.w || tip.y <= ground(tip.xz)) return;
        width = 0.015 + 0.0038 * d;
        opacity = (0.055 + 0.15 * gust) / (1.0 + d * 0.019);
    } else {
        // Every drop travels straight down at the same rate. No wind term enters this branch.
        tail = vec3(0, min(-p.y, (0.12 + 0.24 * r.x) * (1.0 + 0.042 * d)), 0);
        width = 0.005 + 0.00155 * d;
        opacity = (0.32 + r.z * 0.18) / (1.0 + d * 0.022);
    }
    vec3 side = cross(tail, eye);
    if (dot(side, side) < 0.000001) return;
    int corner = gl_VertexID & 3;
    uv = vec2(corner < 2 ? -1.0 : 1.0, corner == 1 || corner == 2 ? 1.0 : 0.0);
    tint = vec4(spray ? vec3(0.77, 0.88, 0.87) : vec3(0.79, 0.86, 0.91), Weather.z * opacity * fade);
    vec3 point = eye + tail * uv.y + normalize(side) * width * uv.x;
    gl_Position = ProjMat * ModelViewMat * vec4(point, 1.0);
}
