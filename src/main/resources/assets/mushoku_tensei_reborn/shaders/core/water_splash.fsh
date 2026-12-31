#version 150
// Orbital Laser: pcg (strike.wgsl), ts_web and ts_lace (tsunami.wgsl).
// Adapted for two scales of foam at spell distances. See META-INF/licenses/orbital-laser.txt.
in vec2 flow;
in vec4 surface;
out vec4 fragColor;

uint pcg(uint x) {
    uint s = x * 747796405u + 2891336453u;
    uint w = ((s >> ((s >> 28u) + 4u)) ^ s) * 277803737u;
    return (w >> 22u) ^ w;
}

float web(vec2 p) {
    ivec2 cell = ivec2(floor(p));
    vec2 f = fract(p);
    float d1 = 9.0, d2 = 9.0;
    for (int y = -1; y <= 1; ++y) for (int x = -1; x <= 1; ++x) {
        ivec2 c = cell + ivec2(x, y);
        uint h = pcg(uint(c.x) * 0x9E3779B1u ^ uint(c.y) * 0x85EBCA6Bu);
        vec2 r = vec2(x, y) + vec2(float(h & 65535u), float(h >> 16u)) / 65536.0 - f;
        float d = dot(r, r);
        d2 = min(d2, max(d, d1));
        d1 = min(d1, d);
    }
    return sqrt(d2) - sqrt(d1);
}

float lace(vec2 q, float cov, float px) {
    float farMix = smoothstep(1.2, 3.5, px);
    if (farMix >= 1.0 || cov <= 0.002) return cov;
    float w1 = web(q / 13.0 + vec2(31.7, 11.1));
    float w2 = web(q / 4.3 + vec2(7.3, 3.9));
    float f = max(1.0 - smoothstep(0.0, 1.5 * px / 13.0 + 0.03, w1 - cov * 0.72 + 0.03),
                  1.0 - smoothstep(0.0, 1.5 * px / 4.3 + 0.05, w2 - cov * 0.95 + 0.28));
    return mix(f, cov, farMix);
}

void main() {
    // Small suspended drops and the sliding beads share a rounded, glassy silhouette.
    if (surface.r > 0.5) {
        float r2 = dot(flow, flow);
        if (r2 > 1.0) discard;
        float rim = smoothstep(0.48, 0.98, r2);
        float shine = 1.0 - smoothstep(0.06, 0.33, length(flow - vec2(-0.30, 0.42)));
        vec3 water = mix(vec3(0.06, 0.47, 0.66), vec3(0.51, 0.96, 1.0), 0.42 - 0.44 * flow.y + 0.56 * rim);
        fragColor = vec4(mix(water, vec3(1.0), shine), surface.a * (0.72 + 0.28 * max(shine, rim)));
        return;
    }
    vec2 q = flow + 1.5 * sin(flow.yx * 0.39 + sin(flow * 0.21));
    float px = max(length(dFdx(q)), length(dFdy(q)));
    float glint = 0.5 + 0.5 * sin(0.54 * q.y + 1.8 * sin(0.18 * q.x));
    float foam = lace(q, surface.g * (0.65 + 0.35 * glint), px);
    vec3 water = mix(vec3(0.025, 0.27, 0.44), vec3(0.29, 0.83, 0.90),
                     clamp(0.76 * surface.b + 0.25 * glint, 0.0, 1.0));
    vec3 crest = mix(vec3(0.60, 0.94, 0.98), vec3(1.0), glint);
    fragColor = vec4(mix(water, crest, foam), surface.a * (0.57 + 0.43 * foam));
}
