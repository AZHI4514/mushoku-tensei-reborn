#version 150
in vec2 uv;
in vec4 tint;
out vec4 fragColor;

void main() {
    float mask = (1.0 - smoothstep(0.0, 1.0, abs(uv.x)))
            * smoothstep(0.0, 0.65, uv.y) * (1.0 - smoothstep(0.72, 1.0, uv.y));
    fragColor = vec4(tint.rgb, tint.a * mask);
}
