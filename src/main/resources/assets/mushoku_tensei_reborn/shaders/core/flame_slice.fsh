#version 150
// Adapted from Orbital Laser volcano.wgsl (vc_fire_c, vc_heat) and strike.wgsl
// (meteor_storm). See META-INF/licenses/orbital-laser.txt.
uniform vec4 Motion; // seconds, seed, opacity, cooling
in vec2 cut;
out vec4 fragColor;

vec4 hash4(vec4 t) {
    t = fract(t * 0.1031);
    t *= t + 33.33;
    return fract(t * (t + t));
}

float fireNoise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 keys = dot(i, vec3(1, 47, 113)) + vec4(0, 1, 47, 48);
    vec4 n = mix(hash4(keys), hash4(keys + 113.0), f.z);
    return mix(mix(n.x, n.y, f.x), mix(n.z, n.w, f.x), f.y);
}

vec3 temperature(float t) {
    vec3 a = mix(vec3(0.0), vec3(0.5, 0.05, 0.008), clamp(t * 3.2, 0.0, 1.0));
    vec3 b = mix(a, vec3(1.25, 0.3, 0.035), clamp(t * 3.0 - 0.8, 0.0, 1.0));
    vec3 linear = mix(b, vec3(3.0, 1.75, 0.5), clamp(t * 2.2 - 1.05, 0.0, 1.0));
    return linear + max(0.0, t - 0.88) * vec3(2.0, 2.6, 3.4);
}

void main() {
    float u = cut.x;
    float v = cut.y;
    float t = Motion.x;
    float lag = max(v, 0.0);
    // Large hot pockets pull smaller flame tongues off the spine.
    vec3 p = vec3(5.5 * u + lag * sin(9.0 * u + t * 3.0), v * 2.7 - t * 7.0, t * 1.6 + Motion.y);
    float n1 = fireNoise(p);
    float n2 = fireNoise(p * 2.4 + n1 * 1.8);
    float gate = fireNoise(p * .41 + vec3(0, 0, t));
    float n = .6 * n1 + .4 * n2 + .42 * (gate - .5);
    float n3 = fireNoise(p * vec3(6.0, 3.3, 2.0) + vec3(n2 * 3.0, -2.0 * t, 0.0));
    float tongue = clamp(.2 + 2.1 * (.7 * n3 + .3 * n2) - .45, 0.0, 1.0);
    float across = abs(v) * (v < 0.0 ? 2.35 : 1.0);
    float age = across * .81 + Motion.w * .48;
    float wear = smoothstep(.72, 1.0, abs(u));
    float width = .105 + .51 * n + .28 * tongue;
    float body = (1.0 - smoothstep(width * .46, width, across)) * (1.0 - smoothstep(.78, 1.0, across));
    float fire = exp(-across * across / .019) * exp(-age * 3.2);
    vec3 glow = mix(vec3(3.4, 3.0, 2.2), vec3(2.6, .75, .12), smoothstep(0.0, .3, age));
    float heat = .93 + .47 * (n - .5) + .16 * tongue - 1.27 * age - .28 * wear;
    vec3 color = temperature(max(.12, heat)) + glow * fire;
    // Keep a hairline of white in front of the orange wake; break the edge into embers on impact.
    float arc = (1.0 - smoothstep(.018, .088, abs(v))) * (1.0 - Motion.w);
    color = mix(vec3(1.0) - exp(-color * vec3(1.75, .94, .72)), vec3(1.0, 1.0, .94), arc);
    float halo = .4 * (1.0 - smoothstep(0.0, .98, across));
    float mask = 1.0 - smoothstep(.94, 1.0, abs(u));
    float breakup = 1.0 - smoothstep(.08 + n * .55, .60 + n * .44, Motion.w);
    float alpha = (body * (.48 + .52 * tongue) + fire + halo) * mask * breakup * Motion.z;
    fragColor = vec4(color, clamp(alpha, 0.0, 1.0));
}
