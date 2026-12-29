#version 150
in vec2 uv;
in vec4 tint;
out vec4 fragColor;

void main() {
    // Three regions in the same batch: spark, ribbon and diffuse light.
    if (uv.x > 1.5 && uv.x < 4.5) {
        float d = uv.x - 3.0;
        float core = exp(-d * d * 22.0);
        vec3 colour = mix(tint.rgb, vec3(1.0), core * 0.36);
        fragColor = vec4(colour, tint.a * (0.62 * core + 0.38 * exp(-d * d * 4.0)));
    } else {
        bool halo = uv.x > 4.5;
        vec2 p = uv - vec2(halo ? 6.0 : 0.0, 0.0);
        float r2 = dot(p, p);
        float core = exp(-r2 * (halo ? 14.0 : 42.0));
        float glow = exp(-r2 * 4.5);
        float rays = halo ? 0.0 : exp(-min(abs(p.x), abs(p.y)) * 36.0 - r2 * 4.0);
        vec3 colour = mix(tint.rgb, vec3(1.0, 0.99, 0.96), 0.96 * core);
        float alpha = min(1.0, 0.86 * core + 0.62 * glow + 0.56 * rays);
        fragColor = vec4(colour, tint.a * alpha);
    }
}
