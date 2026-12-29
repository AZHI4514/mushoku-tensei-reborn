#version 150
// Adapted from orbital-laser mod/shaders/strike.wgsl, "godly" sigil and halo rings.
// MIT notice in META-INF/licenses/orbital-laser.txt.
uniform vec4 SealPhase;  // seconds, draw fraction, closure flash, opacity
in vec3 local;
in vec2 uv;
out vec4 fragColor;
const float TAU = 6.28318530718;

float band(float d, float w) {
    float width = max(w, fwidth(d) * 0.55);
    float x = d / width;
    return exp(-x * x) * (w / width);
}

float triangle(float radius, float angle) {
    float sector = TAU / 3.0;
    return radius * cos(mod(angle + sector * .5, sector) - sector * .5) - .394;
}

float hash(float n) {
    return fract(sin(n * 42.37 + 5.2) * 43758.5453);
}

void main() {
    float t = SealPhase.x, f = SealPhase.y, flash = SealPhase.z;
    float glow = 0.0, light = 0.0, haze = 0.0;
    float a = atan(local.z, local.x);
    if (uv.x > 2.5) {
        vec2 p = uv - vec2(4, 0);
        float r = length(p);
        float angle = atan(p.y, p.x) - t * 1.50;
        float petal = .45 + .13 * cos(angle * 4.0);
        glow = exp(-r*r*4.5) + band(r - petal, .09) * .48;
        light = band(r - petal, .021) + band(r - .68, .012) + exp(-r*r*42.0);
        light += exp(-min(p.x*p.x, p.y*p.y)*540.0 - r*r*6.0);
    } else if (uv.x < 1.5) {
        bool lid = uv.x > .5;
        float r = length(local.xz);
        float angle = a + (lid ? .12 : -.12) * t;
        float draw = lid ? smoothstep(.78, 1.0, f) : smoothstep(0.0, .40, f);
        float sweep = 1.0 - smoothstep(draw, draw + .018, fract(a / TAU + 1.0));
        float sigil = band(r - .795, .007) + band(r - .987, .009) + .50 * band(r - .948, .003);
        float star = min(abs(triangle(r, angle)), abs(triangle(r, angle - TAU / 6.0)));
        float runes = fract((a - .05 * t) / TAU) * 48.0;
        float rune = step(.4, hash(floor(runes))) * step(.2, fract(runes)) * step(fract(runes), .8);
        sigil += rune * band(r - .87, .036) * .82;
        float pulse = .75 + .25 * sin(t * 2.0 - r * 5.4);
        float knots = abs(fract(4.0 * a / TAU + .5) - .5);
        float jewel = abs(r - .88) + knots * 1.40;
        float ornament = band(jewel - .19, .011) + band(jewel - .115, .006) + band(jewel, .06);
        float ink = (sigil + ornament) * sweep + band(star, .006) * smoothstep(.24, .54, f) * draw;
        float intensity = lid ? .48 : 1.0;
        light = ink * pulse * intensity;
        glow = (band(r - .91, .15) + band(star, .046) * .46 + band(jewel, .17)) * sweep * intensity;
        haze = (1.0 - smoothstep(.78, 1.02, r)) * draw * (lid ? .045 : .16);
    } else {
        float h = uv.y;
        float rise = smoothstep(.32, .94, f);
        float cover = (1.0 - smoothstep(rise, rise + .024, h)) * smoothstep(.28, .36, f);
        float rim = min(h, 1.0 - h);
        float crest = band(h - rise, .013);
        float arc = fract(a / TAU + 1.0) * 6.0;
        float post = abs(fract(arc + .5) - .5);
        float lattice = abs(fract(arc * 2.0 + h * 2.0) - .5);
        float counter = abs(fract(arc * 2.0 - h * 2.0) - .5);
        float threads = band(min(lattice, counter) - .48, .018);
        float gem = abs(h - .5) + post * 1.9;
        float scroll = .5 + .5 * sin(a * 18.0 - t * 1.7 + h * 3.0);
        float line = band(post, .007) + band(gem - .13, .01) + band(gem - .07, .008);
        light = cover * (line + .65 * band(rim - .032, .005) + .16 * threads + .57 * crest);
        glow = cover * (.62 * band(post, .035) + .74 * band(rim, .083) + .45 * band(gem, .11));
        haze = cover * (.085 + .064 * scroll + .12 * flash);
    }
    float strength = clamp(light * .95 + flash * .48, 0.0, 1.0);
    vec3 violet = mix(vec3(.23, .035, .48), vec3(.70, .22, .95), clamp(glow + light, 0.0, 1.0));
    vec3 c = mix(violet, vec3(1.0, .87, 1.0), strength);
    float alpha = clamp(haze + .42 * glow + light, 0.0, 1.0) * SealPhase.w;
    if (alpha < .004) discard;
    fragColor = vec4(c, alpha);
}
