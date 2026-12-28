#version 150
in vec3 Position;
uniform mat4 ModelViewMat, ProjMat;
uniform sampler2D Surface;
uniform vec4 Center; // cloud base relative to eye, radius
uniform vec4 Gust;   // intensity, travelled distance, unit heading in XZ
uniform vec2 Ground; // height encoding and fallback
uniform vec4 Layer;  // grid width, density, vertical layer count, activation blend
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
    vec2 wind = normalize(Gust.zw + vec2(0.0001));
    vec2 side = vec2(-wind.y, wind.x);
    float halfLayers = floor(Layer.z * 0.5);
    float loft = max(0.0, Position.y + halfLayers);
    // The chant only lifts a few grass blades. The mature storm carries fragments into the air.
    if (Layer.w <= 0.0 && loft > 0.5) return;
    vec3 seed = scatter(vec3(Position.xz + vec2(Position.y * 13.0, Position.y * -7.0),
                              dot(wind, vec2(29.0, 41.0)) + loft * 17.0));
    float density = Layer.y * mix(1.0, 0.42, smoothstep(0.0, max(1.0, Layer.z - 1.0), loft));
    if (seed.z > density) return;

    float diameter = 2.0 * Center.w;
    vec2 start = (Position.xz + 0.5 + (seed.xy - 0.5) * 0.60) * (diameter / Layer.x);
    float phase = Gust.y * (0.42 + 0.08 * loft) + seed.y * 6.283 + loft * 1.7;
    vec2 drift = wind * Gust.y * (0.78 + 0.08 * loft) + side * (0.62 * sin(phase));
    vec2 xz = mod(start + drift + Center.w, diameter) - Center.w;
    float margin = Center.w - length(xz);
    float reach = mix(30.0, 150.0, smoothstep(0.0, max(1.0, Layer.z - 1.0), loft));
    vec2 offset = Center.xz + xz;
    if (margin <= 0.25 || dot(offset, offset) >= reach * reach) return;

    float floorY = ground(ivec2(floor(xz + 0.5)));
    float skip = 0.5 + 0.5 * sin(phase + 0.48 * sin(phase * 1.7));
    float height = contour(xz) + 0.16 + (0.32 + 0.46 * seed.x) * skip * skip;
    if (loft > 0.5) {
        float orbit = 0.7 * sin(phase * 0.43 + seed.x * 6.0) + 0.35 * cos(phase * 0.91 + seed.z * 4.0);
        xz += side * orbit * (1.0 + loft * 0.55);
        height = contour(xz) + 1.1 + loft * (4.2 + 2.0 * seed.x)
               + 3.5 * sin(phase * 0.7 + seed.y * 5.0);
    }
    float clearance = height - floorY;
    if (loft <= 0.5 && (height >= -0.2 || clearance <= 0.0 || clearance >= 1.4)) return;
    vec3 eye = Center.xyz + vec3(xz.x, height, xz.y);
    float dist = length(eye);
    float fade = smoothstep(0.25, 6.0, margin) * smoothstep(2.2, 4.2, dist);
    if (loft <= 0.5) fade *= smoothstep(0.0, 0.15, clearance) * (1.0 - smoothstep(0.98, 1.4, clearance));
    else fade *= Layer.w * smoothstep(8.0, 30.0, margin) * (1.0 - smoothstep(reach * 0.82, reach, length(offset)));
    float opacity = Gust.x * fade * mix(1.0, 0.42, smoothstep(0.0, max(1.0, Layer.z - 1.0), loft));
    if (opacity < 0.008) return;

    // A pointed, folded blade or leaf fragment rolls around its long axis in world space.
    float roll = phase * (1.2 + 0.42 * seed.x) + loft * 0.9;
    float yaw = 0.72 * sin(phase * 0.71) + seed.x - 0.5;
    vec2 along = wind * cos(yaw) + side * sin(yaw);
    vec3 spine = normalize(vec3(along.x, 0.32 * cos(phase), along.y));
    vec3 across = vec3(-along.y, 0.0, along.x);
    vec3 wing = across * cos(roll) + cross(spine, across) * sin(roll);
    int corner = gl_VertexID & 3;
    uv = vec2(corner < 2 ? -1.0 : 1.0, corner == 1 || corner == 2 ? 1.0 : -1.0);
    float size = loft <= 0.5 ? min(0.11 + 0.055 * seed.y, 0.041 * dist)
                            : min(0.16 + 0.10 * seed.y + 0.06 * loft, 0.08 * max(dist, 2.0));
    vec3 point = eye + size * (spine * uv.y + wing * uv.x * (loft <= 0.5 ? 0.36 : 0.54));
    bend = 0.52 * (seed.x - 0.5) * (loft <= 0.5 ? 1.0 : 1.8);
    vec3 colour = loft <= 0.5
            ? mix(vec3(0.20, 0.31, 0.085), vec3(0.56, 0.65, 0.22), seed.y)
            : mix(vec3(0.18, 0.24, 0.08), vec3(0.40, 0.48, 0.16), seed.y);
    tint = vec4(colour * (0.94 + 0.12 * sin(roll)), opacity);
    gl_Position = ProjMat * ModelViewMat * vec4(point, 1.0);
}
