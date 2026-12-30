#version 150
// hash21 and vnoise adapted from Orbital Laser, mod/shaders/strike.wgsl.
// MIT notice in META-INF/licenses/orbital-laser.txt.
uniform vec4 Motion; // elapsed seconds, seed, opacity, dispersion
in vec2 cut;
out vec4 fragColor;

float hash21(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1, 0));
    float c = hash21(i + vec2(0, 1));
    float d = hash21(i + vec2(1, 1));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float ribbon(float d, float width) {
    float aa = max(.003, fwidth(d) * .6);
    return 1.0 - smoothstep(width - aa, width + aa, abs(d));
}

void main() {
    float t = Motion.x;
    float u = cut.x;
    float v = cut.y;
    float fade = Motion.w;
    float phase = u * 5.0 - t * 6.0 + Motion.y;
    float flow = vnoise(vec2(phase, 3.0 * v - t * 9.0));
    float strands = vnoise(vec2(phase * 2.2, v * 23.0 - t * 12.0));
    float bow = sin(phase + 3.0 * v) * .035;
    float slip = v - (.07 + fade * .48) * (flow - .5) - bow * fade;
    float width = (.103 + .052 * flow) * (1.0 - .69 * fade);
    float edge = ribbon(slip, width);
    float band = ribbon(slip - .26 - bow, .019) + .63 * ribbon(slip - .47 + bow * 2.0, .012);
    float falloff = exp(-abs(slip) * (slip < 0.0 ? 14.0 : 4.6));
    float mist = falloff * (.34 + .73 * strands);
    float tips = 1.0 - smoothstep(.8, 1.0, abs(u));
    float scatter = 1.0 - smoothstep(.14 + .45 * flow, .58 + .41 * flow, fade);
    float mask = tips * scatter * Motion.z * (1.0 - smoothstep(.7, 1.0, v));
    vec3 sea = mix(vec3(.09, .58, .73), vec3(.32, .94, .96), flow);
    vec3 core = mix(vec3(.75, .97, .96), vec3(.97, 1.0, .98), falloff);
    vec3 color = mix(sea, core, min(1.0, edge + band * .76 + falloff * .41));
    fragColor = vec4(color, mask * min(1.0, edge + band * (.28 + .64 * strands) + mist));
}
