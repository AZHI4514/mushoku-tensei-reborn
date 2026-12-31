#version 150
// Palm light and antialiased bands adapted from orbital-laser mod/shaders/strike.wgsl.
// MIT notice in META-INF/licenses/orbital-laser.txt.
uniform sampler2D Sampler0;
uniform vec4 SealPhase;  // seconds, draw fraction, closure flash, opacity
in vec3 local;
in vec2 uv;
out vec4 fragColor;

float band(float d, float w) {
    float width = max(w, fwidth(d) * 0.55);
    float x = d / width;
    return exp(-x * x) * (w / width);
}

vec4 palm(vec2 p, float t) {
    float r = length(p);
    float angle = atan(p.y, p.x) - t * 1.50;
    float petal = .45 + .13 * cos(angle * 4.0);
    float glow = exp(-r*r*4.5) + band(r - petal, .09) * .48;
    float light = band(r - petal, .021) + band(r - .68, .012) + exp(-r*r*42.0);
    light += exp(-min(p.x*p.x, p.y*p.y)*540.0 - r*r*6.0);
    vec3 violet = mix(vec3(.23, .035, .48), vec3(.70, .22, .95), clamp(glow + light, 0.0, 1.0));
    return vec4(mix(violet, vec3(1.0, .87, 1.0), clamp(light * .95, 0.0, 1.0)), clamp(.42 * glow + light, 0.0, 1.0));
}

vec4 groundSeal(vec2 p, float t, float f, float flash) {
    // local.xz is measured in gameplay radii. Only soft light spills past the line.
    float r = length(p);
    float rim = band(r - 1.0, .009);
    float halo = band(r - 1.0, .035);
    // Trace the perimeter in both directions and kindle the scrolls towards the centre.
    float arc = abs(atan(p.x, p.y)) / 3.14159265;
    float sweep = smoothstep(0.0, .06, f - .38 * arc);
    float arrival = .14 + .19 * arc + .53 * (1.0 - min(r, 1.0));
    float reveal = smoothstep(0.0, .13, f - arrival);
    float wave = 1.0 - smoothstep(.0, .12, abs(f - arrival - .08));
    float pulse = .92 + .08 * sin(t * 2.0 - r * 5.4);

    // Ink, narrow glow and diffuse glow from the same hand-drawn paths.
    vec3 mask = texture(Sampler0, uv).rgb;
    float line = rim * sweep + mask.r * reveal * (1.0 - smoothstep(.988, 1.0, r));
    float glow = .48 * halo * sweep + (1.12 * mask.g + .58 * mask.b) * reveal;
    float haze = (1.0 - smoothstep(.76, 1.02, r)) * .32 * reveal;
    float energy = (line * .88 + glow * .38) * pulse;
    vec3 color = mix(vec3(.18, .008, .36), vec3(.71, .08, .96), smoothstep(.0, .57, energy));
    color = mix(color, vec3(1.0, .65, 1.0), smoothstep(.46, 1.27, energy));
    color = mix(color, vec3(1.0, .88, 1.0), min(1.0, line + glow) * (.58 * flash + .40 * wave));
    float alpha = (haze + .65 * glow + line) * (1.0 - smoothstep(1.01, 1.07, r));
    return vec4(color, clamp(alpha, 0.0, 1.0));
}

void main() {
    if (uv.x > 6.5) {
        vec2 q = uv - vec2(8, 0);
        float t = SealPhase.x * .65;
        vec2 p = mat2(cos(t), sin(t), -sin(t), cos(t)) * q;
        vec3 ink = texture(Sampler0, .5 + p * .5).rgb;
        float light = ink.r + .65 * ink.g + exp(-dot(p, p) * 17.);
        float glow = exp(-dot(p, p) * 3.) + ink.b;
        fragColor = vec4(mix(vec3(.46, .06, .86), vec3(1., .85, 1.), min(1., light)),
                         clamp(light + .44 * glow, 0., 1.) * (1. - smoothstep(.93, 1., length(q))));
    } else if (uv.x > 2.5) {
        fragColor = palm(uv - vec2(4, 0), SealPhase.x);
    } else {
        fragColor = groundSeal(local.xz, SealPhase.x, SealPhase.y, SealPhase.z);
    }
    fragColor.a *= SealPhase.w;
    if (fragColor.a < .004) discard;
}
