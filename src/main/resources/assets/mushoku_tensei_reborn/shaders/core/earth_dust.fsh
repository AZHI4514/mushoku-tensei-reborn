#version 150
// Earthquake's moving foot, lip, outward front and haze, adapted from
// Orbital Laser mod/shaders/earthquake_dust.wgsl. See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform sampler2D Terrain;
uniform vec4 Base;   // build origin relative to camera, half grid size
uniform vec4 Dust;   // kick, growth, front travel, settling haze
uniform vec4 Motion; // elapsed seconds, seed, light, composite
in vec2 uv;
in vec4 nearPoint;
in vec4 farPoint;
out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec3 x = vec3(1,0,0), y = x.zxy, z = x.yzx;
    return mix(mix(mix(hash(i), hash(i+x), f.x), mix(hash(i+y), hash(i+y+x), f.x), f.y),
               mix(mix(hash(i+z), hash(i+z+x), f.x), mix(hash(i+y+z), hash(i+y+z+x), f.x), f.y), f.z);
}

vec2 sampleDust(vec3 p) {
    vec3 edge = textureLod(Terrain, p.xz / (2.0 * Base.w + 1.0) + 0.5, 0.0).rgb * (255.0 / 16.0);
    float h = p.y - (edge.r - 4.0);
    float e = max(0.0, edge.g - 0.44);
    float cliff = edge.b;
    if (h < -0.15 || h > cliff + 1.6 || e > 5.0) return vec2(0);
    float t = Motion.x;
    vec3 drift = p + vec3(-0.48, -0.7, 0.17) * t + Motion.y;
    float billow = noise3(drift * vec3(0.85, 1.2, 0.85));
    float n = 0.68 * billow + 0.32 * noise3(drift * 3.1 + vec3(4.1, -0.7*t, 1.7));
    float height = (0.48 + 0.34 * cliff) * (0.35 + 0.65 * Dust.y) * (0.55 + 0.9 * billow);
    float width = 0.52 + 0.11 * cliff + 0.32 * Dust.y;
    float foot = exp(-e*e / (width*width)) * (1.0 - smoothstep(0.22*height, height, h));
    float lip = 0.45 * exp(-e*2.0) * (1.0 - smoothstep(0.2, 1.1, abs(h-cliff))) * min(cliff/3.0, 1.0);
    float density = Dust.x * (foot + lip) * (0.55 + 0.45 * billow);
    // The last thrust throws a rolling front away from both faces of the wall.
    float behind = 3.65 * Dust.z - e + 0.82 * (billow - 0.5);
    float front = exp(-max(behind, 0.0) / 0.52) * smoothstep(-0.38, 0.06, behind)
                + 0.18 * exp(-max(behind, 0.0) / 1.4) * smoothstep(-0.6, 0.0, behind);
    density += Dust.w * (0.95 * front * (1.0 - smoothstep(0.1, 0.45 + 0.87 * billow, h))
            + 0.29 * exp(-e * 0.78) * (1.0 - smoothstep(0.0, 2.25, h)));
    density *= smoothstep(-0.15, 0.06, h) * clamp(0.15 + (n - 0.5) * 2.6 + 0.35 * min(density,1.0), 0.0, 1.0);
    return vec2(density, clamp(0.21 + 0.4*h + 0.46 * n, 0.0, 1.0));
}

void main() {
    if (Motion.w > 0.5) {
        vec4 layer = texture(SceneDepth, uv);
        if (layer.a < 0.004) discard;
        fragColor = vec4(layer.rgb / layer.a, layer.a);
        return;
    }
    vec3 start = nearPoint.xyz / nearPoint.w;
    vec3 origin = start - Base.xyz;
    vec3 dir = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    vec4 hit = mix(nearPoint, farPoint, texture(SceneDepth, uv).r);
    float limit = length(hit.xyz / hit.w - start);
    vec3 inv = 1.0 / mix(dir, vec3(0.00001), lessThan(abs(dir), vec3(0.00001)));
    vec3 a = (vec3(-Base.w,-2.2,-Base.w) - origin) * inv;
    vec3 b = (vec3(Base.w,7.0,Base.w) - origin) * inv;
    vec3 lo = min(a,b), hi = max(a,b);
    float first = max(0.0, max(max(lo.x,lo.y),lo.z));
    float last = min(limit, min(min(hi.x,hi.y),hi.z));
    if (last <= first) discard;
    float stepSize = (last - first) / 24.0;
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056,0.00583715))));
    float t = first + stepSize * jitter;
    vec4 total = vec4(0.0);
    for (int i = 0; i < 24; ++i, t += stepSize) {
        vec2 sampleValue = sampleDust(origin + t * dir);
        float alpha = 1.0 - exp(-sampleValue.x * stepSize * 1.45);
        vec3 tint = mix(vec3(0.31,0.21,0.14), vec3(0.92,0.78,0.55), sampleValue.y) * Motion.z;
        total += vec4(tint, 1.0) * alpha * (1.0 - total.a);
        if (total.a > 0.985) break;
    }
    fragColor = total;
}
