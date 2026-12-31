#version 150
// Directional slopes and cellular froth adapted from ts_ripple, ts_web and ts_lace
// in Orbital Laser mod/shaders/tsunami.wgsl. MIT notice in META-INF/licenses/orbital-laser.txt.
uniform vec4 Motion; // seconds, opacity, local first-person view, compression
in vec2 flow;        // axial distance, azimuth
in vec3 normal;
in vec3 ray;
in float edge;
out vec4 fragColor;

vec2 ripple(vec2 p, float time) {
    vec2 g = vec2(0.0);
    float a = 1.0, w = 0.11, ang = 0.7;
    for (int i = 0; i < 5; i++) {
        vec2 d = vec2(cos(ang), sin(ang));
        float phase = dot(d, p) * w + time * sqrt(w * 9.8) * 1.6 + float(i) * 1.9;
        float c = 0.5 + 0.5 * sin(phase);
        g += d * (a * c * c * cos(phase));
        a *= 0.72;
        w *= 1.62;
        ang += 2.399;
    }
    return g;
}

float web(vec2 p, float period) {
    vec2 cell = floor(p);
    float a = 9.0, b = 9.0;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 off = vec2(x, y);
        vec2 id = cell + off;
        id.y = mod(id.y, period);
        vec3 h = fract(id.xyx * vec3(.1031, .1030, .0973));
        h += dot(h, h.yzx + 33.33);
        vec2 d = off + fract((h.xx + h.yz) * h.zy) - fract(p);
        float r = dot(d, d);
        b = min(b, max(a, r));
        a = min(a, r);
    }
    return sqrt(b) - sqrt(a);
}

void main() {
    float t = Motion.x;
    float u = flow.x - t * mix(9.0, 1.9, Motion.w);
    float angle = flow.y + .66 * flow.x - t * 3.6;
    vec2 wave = ripple(vec2(5.0 * u + 12.0 * sin(angle), 17.0 * cos(angle)), t);
    float around = (angle + .42 * wave.x) / 6.2831853;
    vec2 q = vec2(u * .77 + .45 * wave.y, around * 8.0);
    float foam = web(q, 8.0);
    float fine = web(q * 2.0 + vec2(4.2, 1.7), 16.0);
    float aa = clamp(length(fwidth(q)), .016, .35);
    float crest = smoothstep(.06, .46, wave.y + edge * .36);
    float lace = max(1.0 - smoothstep(.01, .04 + aa, foam - .14 * crest),
                     .7 * (1.0 - smoothstep(.0, .03 + aa, fine - .13 * crest + .07)));
    lace *= 1.0 - smoothstep(.12, .35, aa);
    vec3 n = normalize(normal + vec3(wave.x * .25, wave.y * .28, .16 * wave.x));
    float fresnel = pow(1.0 - abs(dot(n, normalize(ray))), 2.3);
    float shine = max(0.0, dot(n, normalize(vec3(-.32, .89, .33))));
    vec3 deep = vec3(.018, .25, .44);
    vec3 surf = vec3(.08, .66, .84);
    vec3 light = vec3(.39, .89, .97);
    vec3 water = mix(deep, surf, clamp(.38 + .40 * n.y + .50 * wave.x, .0, 1.0));
    water = mix(water, light, clamp(.76 * fresnel + .42 * crest, 0.0, 1.0));
    float white = clamp(lace * (.30 + .58 * crest) + .49 * edge + .72 * pow(shine, 16.0), .0, .97);
    float alpha = (.53 + .28 * fresnel + .19 * white) * Motion.y;
    // Soften only the near nozzle in the owner's view, never change collision or the far tip.
    alpha *= mix(1.0, .34 + .66 * smoothstep(.5, 3.0, length(ray)), Motion.z * (1.0 - Motion.w));
    fragColor = vec4(mix(water, vec3(.91, 1.0, 1.0), white), alpha);
}
