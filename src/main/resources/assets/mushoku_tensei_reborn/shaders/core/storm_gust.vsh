#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform sampler2D Surface;
uniform vec4 Center; // cloud base relative to eye, radius
uniform vec4 Gust;   // intensity, travelled distance, unit heading in XZ
uniform vec2 Ground, Layer; // height encoding and fallback, grid width and particle fraction
out vec2 uv;
flat out vec4 tint;
flat out float bend;

vec3 scatter(vec3 cell) {
    vec3 h = fract(cell * vec3(0.1031, 0.11369, 0.13787));
    h += dot(h, h.yzx + 19.19);
    return fract((h.xxy + h.yzz) * h.zyx);
}

float ground(ivec2 column) {
    ivec2 size = textureSize(Surface, 0);
    ivec2 ij = clamp(column + size / 2, ivec2(0), size - 1);
    vec2 h = texelFetch(Surface, ij, 0).rg;
    float encoded = dot(h, vec2(255.0, 65280.0));
    return encoded < 0.5 ? Ground.y : encoded - 1.0 - Ground.x;
}

// Ease over single steps. Fade into steeper obstacles rather than jumping up a wall.
float contour(vec2 xz) {
    ivec2 cell = ivec2(floor(xz));
    vec2 f = smoothstep(vec2(0.0), vec2(1.0), fract(xz));
    float a = mix(ground(cell), ground(cell + ivec2(1, 0)), f.x);
    float b = mix(ground(cell + ivec2(0, 1)), ground(cell + ivec2(1, 1)), f.x);
    return mix(a, b, f.y);
}

void main() {
    gl_Position = vec4(0, 0, 2, 1);
    vec2 wind = Gust.zw;
    vec2 side = vec2(-wind.y, wind.x);
    vec3 seed = scatter(vec3(Position.xz, dot(wind, vec2(29.0, 41.0))));
    if (seed.z > Layer.y) return;

    // Move the entire jittered lattice together. A blade cannot overtake its neighbours.
    // Wrap at the far edges of the square, outside the visible circular footprint.
    float diameter = 2.0 * Center.w;
    vec2 start = (Position.xz + 0.5 + (seed.xy - 0.5) * 0.60) * (diameter / Layer.x);
    float phase = Gust.y * 0.42 + seed.y * 6.283;
    vec2 drift = wind * Gust.y + side * (0.62 * sin(phase));
    vec2 xz = mod(start + drift + Center.w, diameter) - Center.w;
    float margin = Center.w - length(xz);
    vec2 offset = Center.xz + xz;
    const float reach = 28.0;
    if (margin <= 0.25 || dot(offset, offset) >= reach * reach) return;

    float floorY = ground(ivec2(floor(xz + 0.5)));
    float skip = 0.5 + 0.5 * sin(phase + 0.48 * sin(phase * 1.7));
    float height = contour(xz) + 0.16 + (0.32 + 0.46 * seed.x) * skip * skip;
    float clearance = height - floorY;
    if (height >= -0.2 || clearance <= 0.0 || clearance >= 1.4) return;
    vec3 eye = Center.xyz + vec3(xz.x, height, xz.y);
    float dist = length(eye);
    float opacity = Gust.x * smoothstep(0.25, 6.0, margin)
                  * smoothstep(0.0, 0.15, clearance) * (1.0 - smoothstep(0.98, 1.4, clearance))
                  * smoothstep(2.2, 4.2, dist) * (1.0 - smoothstep(14.0, reach, dist));
    if (opacity < 0.01) return;

    // A pointed, slightly folded blade rolls around its long axis in world space.
    float roll = phase * (1.2 + 0.42 * seed.x);
    float yaw = 0.72 * sin(phase * 0.71) + seed.x - 0.5;
    vec2 along = wind * cos(yaw) + side * sin(yaw);
    vec3 spine = normalize(vec3(along.x, 0.32 * cos(phase), along.y));
    vec3 across = vec3(-along.y, 0.0, along.x);
    vec3 wing = across * cos(roll) + cross(spine, across) * sin(roll);
    int corner = gl_VertexID & 3;
    uv = vec2(corner < 2 ? -1.0 : 1.0, corner == 1 || corner == 2 ? 1.0 : -1.0);
    float size = min(0.11 + 0.055 * seed.y, 0.041 * dist);
    vec3 point = eye + size * (spine * uv.y + wing * uv.x * 0.36);
    bend = 0.52 * (seed.x - 0.5);
    vec3 colour = mix(vec3(0.20, 0.31, 0.085), vec3(0.56, 0.65, 0.22), seed.y);
    tint = vec4(colour * (0.94 + 0.12 * sin(roll)), opacity);
    gl_Position = ProjMat * ModelViewMat * vec4(point, 1.0);
}
