#version 150

// Cumulonimbus cloud slice. Vertex colour carries the shaded body colour (rgb) and the coverage envelope (a):
// 0 = no cloud, 1 = solid core. Two scrolling octaves of the cloud noise are thresholded by the envelope so the
// edges stay ragged and boil slowly instead of showing the slice geometry.
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform float GameTime;

in vec2 texCoord0;
in vec4 vertexColor;
in float vertexDistance;

out vec4 fragColor;

void main() {
    float t = GameTime * 1200.0; // GameTime is the day fraction; this is seconds.
    float n1 = texture(Sampler0, texCoord0 + vec2(t * 0.0035, t * 0.0021)).r;
    float n2 = texture(Sampler0, texCoord0 * 2.7 + vec2(-t * 0.0052, t * 0.0043)).r;
    float n = n1 * 0.62 + n2 * 0.38;
    float cover = vertexColor.a;
    float alpha = smoothstep(1.0 - cover, 1.0 - cover + 0.28, n) * min(1.0, cover * 3.0);
    vec3 body = vertexColor.rgb * (0.78 + 0.42 * n);
    vec4 color = vec4(body, alpha) * ColorModulator;
    // Distant cloud only partly sinks into the fog, so the storm stays visible near the edge of view.
    float fog = clamp((vertexDistance - FogStart) / max(1.0, FogEnd - FogStart), 0.0, 1.0);
    color.rgb = mix(color.rgb, FogColor.rgb, fog * 0.2);
    if (color.a < 0.004) discard;
    fragColor = color;
}
