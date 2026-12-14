#version 150
in vec2 uv;
in vec4 tint;
out vec4 fragColor;

void main() {
    float mask = (1.0 - abs(uv.x)) * (1.0 - uv.y * uv.y) * smoothstep(0.0, 0.1, uv.y);
    fragColor = vec4(tint.rgb, tint.a * mask);
}
