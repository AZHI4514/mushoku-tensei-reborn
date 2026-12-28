#version 150
// Temperature ramp and rising, breaking pockets of heat adapted from Orbital Laser
// mod/shaders/volcano.wgsl (vc_fire_c and vc_heat). See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform sampler2D Profile;
uniform vec4 Base;   // relative to camera, radius
uniform vec4 Flame;  // opening flare, repeat swell, strength, seed
uniform vec4 Motion; // age in seconds, palm, first person, composite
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

vec3 fireColor(float t) {
    vec3 a = mix(vec3(0.0), vec3(0.5, 0.05, 0.008), clamp(t * 3.2, 0.0, 1.0));
    vec3 b = mix(a, vec3(1.25, 0.3, 0.035), clamp(t * 3.0 - 0.8, 0.0, 1.0));
    vec3 linear = mix(b, vec3(3.0, 1.75, 0.5), clamp(t * 2.2 - 1.05, 0.0, 1.0));
    return sqrt(1.0 - exp(-linear * vec3(2.0, 1.1, 0.58)));
}

// Coordinates are in units of the current flame's radius. The small palm flame
// tapers up from the hand. The large one starts on the body and sweeps outward.
vec2 sampleFire(vec3 p) {
    float r = length(p.xz);
    if (r > 1.0) return vec2(0);
    float t = Motion.x;
    float swell = Flame.y;
    float burst = Flame.x;
    float envelope, heat, y, flicker;
    vec3 q;
    if (Motion.y > 0.5) {
        y = (p.y + 0.4) / 2.85;
        q = p * vec3(2.4, 1.1, 2.4) - vec3(0, t * 4.0, 0);
        flicker = fireNoise(q + Flame.w);
        float width = 0.22 + 0.63 * (1.0 - y);
        envelope = (1.0 - smoothstep(0.2 * width, width, r)) * smoothstep(0.0, 0.21, y);
        heat = 0.84 + 0.24 * swell - 0.53 * r;
    } else {
        float angle = fract(atan(p.z, p.x) * 0.15915494 + 1.0);
        float wall = textureLod(Profile, vec2(angle, 0.5), 0.0).r;
        float edge = 1.0 - smoothstep(wall - 0.065, wall, r);
        if (edge < 0.01 || r < 0.09) return vec2(0);
        // A helical drift pulls the tongues up and sideways. The first blast is
        // followed by lower waves, each travelling from the feet to the perimeter.
        float twist = p.y * 0.68 + t * 0.59;
        float c = cos(twist), s = sin(twist);
        q = p * vec3(7.8, 3.2, 7.8);
        q.xz = mat2(c, -s, s, c) * q.xz;
        q.y -= t * 4.8;
        flicker = fireNoise(q + Flame.w);
        float front = 0.15 + 0.85 * smoothstep(0.0, 0.35, t);
        float sweep = 0.5 + 0.5 * cos(4.49 * t - 6.0 * r + 1.3 * flicker);
        float mantle = exp(-18.0 * (r - 0.26) * (r - 0.26));
        float crest = exp(-48.0 * (r - 0.82) * (r - 0.82));
        float lip = exp(-55.0 * (r - front) * (r - front)) * burst;
        float height = 0.075 + 0.39 * mantle + 0.255 * crest + 0.12 * sweep + 0.095 * swell
                     + 0.18 * burst + 0.16 * lip;
        // Uncorrelated tongues break up the silhouette and flare as they rise.
        float plume = fireNoise(vec3(q.xz * 0.72, t * 2.3 + Flame.w));
        height *= 0.38 + 1.14 * plume;
        y = (p.y + 0.015) / height;
        envelope = edge * smoothstep(0.09, 0.18, r) * smoothstep(0.0, 0.13, y)
                 * (1.0 - smoothstep(front, front + 0.19, r))
                 * (0.31 + 0.75 * max(mantle, crest) + 0.24 * sweep + lip);
        heat = 0.45 + 0.24 * burst + 0.17 * swell + 0.16 * sweep + 0.12 * lip + 0.25 * plume;
    }
    float curl = fireNoise(q * 2.37 + vec3(flicker * 2.8, -2.2 * t, 0));
    float n = 0.66 * flicker + 0.34 * curl;
    float tongue = 0.25 + 1.22 * n - y;
    float density = envelope * (0.055 + 0.945 * smoothstep(0.015, 0.36, tongue))
                  * (1.0 - smoothstep(0.87, 1.12, y));
    float temperature = heat + 1.12 * (n - 0.5) - 0.49 * y - 0.23 * (1.0 - envelope);
    return vec2(density, max(0.16, temperature));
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
    bool palm = Motion.y > 0.5;
    vec3 a = (vec3(-1.0, palm ? -0.4 : -0.015, -1.0) - origin) * inv;
    vec3 b = (vec3(1.0, palm ? 2.8 : 1.5, 1.0) - origin) * inv;
    vec3 lo = min(a, b), hi = max(a, b);
    float first = max(0.0, max(max(lo.x, lo.y), lo.z));
    float last = min(limit, min(min(hi.x, hi.y), hi.z));
    if (last <= first) discard;
    float visibility = Flame.z;
    if (!palm && Motion.z > 0.5) {
        // Leave the aiming cone clear even during a swell or with a lowered camera.
        visibility *= (0.07 + 0.85 * smoothstep(0.12, 0.46, length(uv - 0.5)))
                    * (1.0 - 0.62 * smoothstep(0.35, 0.8, uv.y));
    }
    float stride = (last - first) / 28.0;
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float t = first + stride * jitter;
    vec4 total = vec4(0.0);
    for (int i = 0; i < 28; ++i, t += stride) {
        vec2 sampleValue = sampleFire(origin + t * ray);
        float alpha = 1.0 - exp(-sampleValue.x * stride * (palm ? 4.7 : 3.8));
        total += vec4(fireColor(sampleValue.y), 1.0) * alpha * (1.0 - total.a);
        if (total.a > 0.985) break;
    }
    fragColor = total * visibility;
}
