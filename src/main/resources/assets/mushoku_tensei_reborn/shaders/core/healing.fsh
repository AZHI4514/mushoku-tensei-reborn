#version 150
// The lens falloff and luminous head are adapted from Orbital Laser strike.wgsl
// (disk bloom and meteor_storm). MIT notice in META-INF/licenses/orbital-laser.txt.
in vec2 uv;
in vec4 tint;
out vec4 fragColor;

void main() {
    if (uv.x > 4.5) {
        // Local lens bloom from strike.wgsl meteor_storm, without its full-screen whiteout.
        vec2 offset = uv - vec2(6.0, 0.0);
        float radius2 = dot(offset, offset);
        float bloom = 1.0 / (1.0 + radius2 * 25.0);
        fragColor = vec4(tint.rgb, tint.a * bloom * (1.0 - smoothstep(0.4, 1.0, radius2)));
        return;
    }
    float star = step(1.5, uv.x);
    vec2 p = uv - vec2(3.0 * star, 0.0);
    float d2 = dot(p, p);
    float r = sqrt(d2);
    float lens = 1.0 / (1.0 + d2 * 60.0);
    float head = 1.0 / (1.0 + pow(r / 0.28, 2.0));
    float crossLight = pow(max(0.0, 1.0 - min(abs(p.x), abs(p.y)) * 12.0), 2.0)
                     * (1.0 - smoothstep(0.0, 1.0, r));
    float glow = mix(head + 0.50 * lens, lens + crossLight, star);
    float opacity = min(1.0, glow) * tint.a * (1.0 - smoothstep(0.65, 1.0, r));
    vec3 color = mix(tint.rgb, vec3(1.0, 1.0, 0.92), smoothstep(0.36, 0.92, glow));
    fragColor = vec4(color, opacity);
}
