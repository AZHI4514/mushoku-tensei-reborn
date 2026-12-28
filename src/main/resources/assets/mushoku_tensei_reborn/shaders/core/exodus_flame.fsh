#version 150
// Cooling wake adapted from Orbital Laser strike.wgsl (meteor_storm), hot pockets
// and temperature from volcano.wgsl (vc_heat, vc_fire_c). See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform sampler2D Profile;
uniform vec4 Base;   // camera-relative centre, radius
uniform vec4 Axis;   // unit flight direction, trail length in radii, or -1 for ground fire
uniform vec4 Motion; // seconds, seed, opacity, composite
in vec2 uv;
in vec4 nearPoint;
in vec4 farPoint;
out vec4 fragColor;

vec4 hash4(vec4 t) {
    t = fract(t * 0.1031);
    t *= t + 33.33;
    return fract(t * (t + t));
}

float fireNoise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 keys = dot(i, vec3(1, 47, 113)) + vec4(0, 1, 47, 48);
    vec4 n = mix(hash4(keys), hash4(keys + 113.0), f.z);
    return mix(mix(n.x, n.y, f.x), mix(n.z, n.w, f.x), f.y);
}

vec3 temperature(float t) {
    vec3 a = mix(vec3(0.0), vec3(0.5, 0.05, 0.008), clamp(t * 3.2, 0.0, 1.0));
    vec3 b = mix(a, vec3(1.25, 0.3, 0.035), clamp(t * 3.0 - 0.8, 0.0, 1.0));
    vec3 linear = mix(b, vec3(3.0, 1.75, 0.5), clamp(t * 2.2 - 1.05, 0.0, 1.0));
    return linear + max(0.0, t - 0.88) * vec3(2.0, 2.6, 3.4);
}

// The head stays round along any flight direction. Heat rolls off the
// leading face and curls into a narrower, buoyant, cooling wake.
vec4 comet(vec3 p) {
    float t = Motion.x;
    float behind = -dot(p, Axis.xyz);
    float len = min(Axis.w, max(0.0, behind));
    vec3 off = p + Axis.xyz * len;
    float age = len * 0.22;
    off.y -= age * age * 0.68;
    float r = length(off);
    if (r > 1.38) return vec4(0);
    vec3 q = p * 2.7 + Axis.xyz * t * 6.2 + Motion.y;
    q.y -= t * 1.7;
    vec3 twist = cross(Axis.xyz, off);
    q += twist * sin(3.0 * t - 1.8 * behind);
    float n = fireNoise(q);
    float n2 = fireNoise(q * 2.25 + twist * (4.0 * n) + n * 2.2);
    float n3 = fireNoise(q * 4.6 + vec3(n2 * 3.0, -t * 2.0, n * 1.6));
    float tongue = clamp(0.2 + 2.1 * (0.7 * n3 + 0.3 * n2) - 0.45, 0.0, 1.0);
    float turbulence = 0.58 * n + 0.26 * n2 + 0.16 * n3 - 0.5;
    float fade = max(0.001, 1.0 - smoothstep(0.0, 0.9, age));
    float surface = r - (0.55 + 0.52 * age) * turbulence;
    float skin = (1.0 - smoothstep(0.76 * fade, 1.03 * fade, surface)) * fade;
    float width = 0.49 + age * 0.58;
    float fire = exp(-r * r / (width * width)) * exp(-age * 3.2);
    vec3 glow = mix(vec3(3.4, 3.0, 2.2), vec3(2.6, 0.75, 0.12), smoothstep(0.0, 0.3, age));
    // Keep the bright core compact. Cooler folds around it catch the red
    // light, even when the line of sight runs along most of the wake.
    float fold = smoothstep(0.27, 0.90, r + age * 0.58 - turbulence * 0.52);
    float heat = 1.46 - 1.21 * r + 1.56 * turbulence - age * 1.02 + 0.09 * tongue;
    vec3 color = temperature(max(0.14, heat)) + glow * fire * 1.3;
    color = mix(color, vec3(2.85, 0.14 + 0.23 * tongue, 0.012), fold * fold);
    float halo = 0.36 * (1.0 - smoothstep(0.79, 1.36, r)) * fade;
    float density = skin * (1.0 + 1.9 * tongue) + halo + fire;
    return vec4(color + vec3(1.2, 0.19, 0.008) * halo, density);
}

// Profile is a 21 x 21 nearest-neighbour height map. Empty texels include
// protected cells and the backs of walls. A negative height follows the trench.
vec4 sea(vec3 p) {
    vec3 local = p * Base.w;
    vec2 cell = floor(local.xz + 0.5) + 10.0;
    float ground = texelFetch(Profile, ivec2(clamp(cell, vec2(0.0), vec2(20.0))), 0).r * 255.0;
    if (ground < 0.5) return vec4(0);
    float h = local.y + ground - 1.0;
    if (h < 0.0) return vec4(0);
    float t = Motion.x;
    float r = length(p.xz);
    float front = 1.0 - pow(1.0 - clamp(t / 0.6, 0.0, 1.0), 2.0);
    float crest = exp(-100.0 * (r - front) * (r - front));
    vec3 q = local * vec3(1.05, 0.63, 1.05) - vec3(0, t * 5.0, 0) + Motion.y;
    float n = fireNoise(q);
    float n2 = fireNoise(q * 2.47 + vec3(n * 2.7, -t * 2.3, n));
    float roll = fireNoise(vec3(q.xz * 0.46, t * 1.8));
    float height = (1.5 + 3.5 * roll + 2.1 * crest + 2.85 * exp(-4.2 * r)) * (1.0 - 0.25 * t);
    float y = h / height;
    float turbulence = n * 0.67 + n2 * 0.33;
    float tongues = smoothstep(0.0, 0.52, turbulence * 1.22 + 0.16 - y);
    float heat = 0.82 + 0.24 * crest + 1.2 * (turbulence - 0.5) - 0.62 * y;
    return vec4(temperature(max(0.16, heat)), 8.0 * tongues * (1.0 - smoothstep(0.88, 1.2, y)));
}

void main() {
    if (Motion.w > 0.5) {
        vec4 layer = texture(SceneDepth, uv);
        if (layer.a < 0.004) discard;
        fragColor = vec4(layer.rgb / layer.a, layer.a);
        return;
    }
    vec3 start = nearPoint.xyz / nearPoint.w;
    vec3 ray = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    vec3 origin = (start - Base.xyz) / Base.w;
    vec4 hit = mix(nearPoint, farPoint, texture(SceneDepth, uv).r);
    float limit = length(hit.xyz / hit.w - start) / Base.w;
    vec3 inv = 1.0 / mix(ray, vec3(0.00001), lessThan(abs(ray), vec3(0.00001)));
    bool ground = Axis.w < 0.0;
    vec3 end = -Axis.xyz * Axis.w;
    vec3 low = ground ? vec3(-1.05, -1.0, -1.05) : min(end, vec3(0.0)) - 1.4;
    vec3 high = ground ? vec3(1.05, 0.85, 1.05) : max(end, vec3(0.0)) + vec3(1.4, 1.85, 1.4);
    vec3 a = (low - origin) * inv, b = (high - origin) * inv;
    vec3 lo = min(a, b), hi = max(a, b);
    float first = max(0.0, max(max(lo.x, lo.y), lo.z));
    float last = min(limit, min(min(hi.x, hi.y), hi.z));
    if (last <= first) discard;
    float stride = (last - first) / 40.0;
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float t = first + stride * jitter;
    vec4 total = vec4(0.0);
    for (int i = 0; i < 40; ++i, t += stride) {
        vec3 p = origin + ray * t;
        vec4 part = ground ? sea(p) : comet(p);
        float alpha = 1.0 - exp(-part.a * stride);
        total += vec4(part.rgb, 1.0) * alpha * (1.0 - total.a);
        if (total.a > 0.99) break;
    }
    vec3 rgb = sqrt(1.0 - exp(-total.rgb * vec3(1.85, 1.13, 0.86)));
    if (!ground) {
        // Light from the head shines through the wake when seen from behind.
        // Clamp to the visible ray so a nearer wall still occludes the core.
        float closest = clamp(-dot(origin, ray), first, last);
        vec3 nearCore = origin + closest * ray;
        float radius = length(nearCore) + 0.1 * (fireNoise(nearCore * 6.0 + Motion.x * 2.3) - 0.5);
        float hot = 1.0 - smoothstep(0.28, 0.71, radius);
        rgb = mix(rgb, vec3(1.0, 0.99, 0.93), hot * 0.96);
    }
    fragColor = vec4(rgb * total.a, total.a) * Motion.z;
}
