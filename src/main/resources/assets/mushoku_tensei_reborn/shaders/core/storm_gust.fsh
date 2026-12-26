#version 150
in vec2 uv;
flat in vec4 tint;
flat in float bend;
out vec4 fragColor;

void main() {
    float midrib = uv.x - bend * (1.0 - uv.y * uv.y);
    float width = 0.74 * (1.0 - uv.y * uv.y) * (1.0 - 0.30 * uv.y);
    float edge = width - abs(midrib);
    float feather = clamp(0.5 * fwidth(edge), 0.02, 0.48);
    float coverage = smoothstep(-feather, feather, edge);
    float light = 0.84 + 0.25 * smoothstep(-0.08, 0.08, midrib) + 0.08 * uv.y;
    fragColor = vec4(tint.rgb * light, tint.a * coverage);
}
