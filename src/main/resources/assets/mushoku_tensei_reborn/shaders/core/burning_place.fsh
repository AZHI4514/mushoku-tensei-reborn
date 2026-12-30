#version 150
// Temperature ramp and rising, breaking pockets of heat adapted from Orbital Laser
// mod/shaders/volcano.wgsl (vc_fire_c and vc_heat). See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform sampler2D Profile;
uniform vec4 Base;   // relative to camera, radius
uniform vec4 Flame;  // opening flare / Fireball core, repeat swell, strength, seed
uniform vec4 Motion; // seconds, shape (0 ring, 1 palm, 2 ball, 3 plume, 4 fan, 5 warmth), first person, composite
uniform vec3 Trail;  // ball wake direction or fan right vector
uniform vec4 Fan;    // launch direction and normalized front distance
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

// Ex-Flame. Adapted from volcano.wgsl vc_heat: advected coarse and fine heat
// pockets, gated by slower noise, with a streak of hotter gas rising between them.
vec2 exFlame(vec3 p) {
    float t = Motion.x;
    bool ball = Motion.y < 2.5;
    float r = length(p.xz);
    float back = max(0.0, dot(p, Trail));
    vec3 q = p - Trail * (back * 0.58);
    float dist = length(q);
    if (ball && dist > 1.55 || !ball && r > 1.0) return vec2(0.0);
    float twist = 0.9 * t + 0.8 * p.y;
    q.xz = mat2(cos(twist), -sin(twist), sin(twist), cos(twist)) * q.xz;
    q *= ball ? 2.5 : 6.4;
    q -= t * (vec3(0.0, 3.2, 0.0) + 4.0 * Trail);
    float n1 = fireNoise(q + Flame.w);
    float n2 = fireNoise(q * 2.74 + vec3(1.7, 0.21 * t, 0.0));
    float gate = fireNoise(q * vec3(0.41, 0.205, 0.41) + vec3(0, -0.05 * t, 0.19 * t));
    float n = 0.6 * n1 + 0.4 * n2 + 0.42 * (gate - 0.5);
    if (ball) {
        float d = dist + 0.085 * back;
        float edge = 0.86 + 0.38 * n;
        float hot = 1.25 - 0.53 * d + 0.63 * (n - 0.5);
        float density = 1.0 - smoothstep(edge - 0.20, edge + 0.05, d);
        if (Flame.x > 0.5) {
            // Small, white centre with a cooler, broken orange lip and a trailing wake.
            hot = 1.61 - 0.97 * d + 0.50 * (n - 0.5) - 0.08 * back;
            density *= 1.0 - 0.55 * smoothstep(0.65, 1.0, d);
        }
        // Let the hot rotating facets show under a thinner envelope in flight.
        if (dot(Trail, Trail) > 0.5 && back < 0.95) density *= 0.22;
        float halo = 0.12 * (1.0 - smoothstep(0.82, 1.48, d));
        return vec2(density + halo, hot);
    }

    // A low front spreads from the point of contact before the central flame rises.
    float angle = fract(atan(p.z, p.x) * 0.15915494 + 1.0);
    float wall = textureLod(Profile, vec2(angle, 0.5), 0.0).r;
    float front = 0.12 + 0.88 * smoothstep(0.0, 0.48, t);
    float limit = min(front, wall);
    if (r >= limit) return vec2(0.0);
    float y = max(p.y, 0.0);
    float tongue = fireNoise(q * vec3(1.6, 0.68, 1.6) - vec3(0, 2.0 * t, 0));
    float column = exp(-14.0 * r * r) * smoothstep(0.04, 0.65, t);
    float lip = exp(-50.0 * (r - front) * (r - front));
    float height = (0.14 + 0.23 * lip + 1.10 * column) * (0.46 + 0.86 * tongue);
    float envelope = (1.0 - smoothstep(limit - 0.12, limit, r)) * smoothstep(-0.23, 0.02, p.y);
    float skin = 1.0 - smoothstep(0.45, 1.16, y / height);
    float heat = 0.52 + 0.48 * column + 0.23 * lip + 0.9 * (n - 0.5) - 0.31 * y / height;
    return vec2(skin * envelope * (0.38 + 1.24 * smoothstep(0.20, 0.63, n)), heat);
}

// Heat Hand. Shallow heat against the palm, fading into translucent rising wisps.
// The angular modulation of the wisps adapts volcano.wgsl vc_steam at hand scale.
vec2 warmth(vec3 p) {
    vec3 q = p - vec3(0.0, 1.35 * Motion.x, 0.0);
    float n = fireNoise(q * 3.2 + Flame.w);
    float fine = fireNoise(q * 7.0 - vec3(0, Motion.x, 0));
    float d = length((p - vec3(0, 0.13, 0)) * vec3(1, 1.34, 1)) + 0.09 * (n - 0.5);
    float core = 1.0 - smoothstep(0.1, 0.96, d);
    float angle = atan(p.z, p.x + 0.0001);
    float sc = 0.5 + 0.5 * cos(13.0 * angle + 2.0 * sin(3.0 * angle + 0.7) + p.y * 2.0);
    float w = (0.72 + 0.5 * sc * sc) * (0.2 + 0.32 * p.y);
    float steam = (1.0 - smoothstep(0.0, w, abs(length(p.xz) - 0.39 + 0.24 * (n - 0.5))))
                * smoothstep(0.12, 0.55, p.y) * (1.0 - smoothstep(0.56, 1.73, p.y))
                * smoothstep(0.4, 0.72, n * 0.68 + fine * 0.32);
    return vec2(0.52 * core + 0.085 * steam, 0.29 + 0.48 * core + 0.14 * n + 0.08 * Flame.y);
}

// Coordinates are in units of the current flame's radius. The small palm flame
// tapers up from the hand. The large one starts on the body and sweeps outward.
vec2 sampleFire(vec3 p) {
    if (Motion.y == 5.0) return warmth(p);
    if (Motion.y > 1.5) return exFlame(p);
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

// A single rolling head of fire and a torn wake, in the locked launch frame.
// vc_heat (Orbital Laser, volcano.wgsl): advect nested hot pockets through a slower gate.
// Flame.xy gives the half-angle and vertical reach. Every direction has its own wall depth.
vec2 spray(vec3 p) {
    float r = length(p);
    if (p.z <= 0.0 || r > Fan.w || r < 0.001) return vec2(0.0);
    vec2 delta = vec2(atan(p.x, p.z), p.y / r) / Flame.xy;
    if (max(abs(delta.x), abs(delta.y)) > 1.0) return vec2(0.0);
    vec2 size = vec2(textureSize(Profile, 0));
    vec2 coord = 0.5 + 0.5 * delta * ((size - 1.0) / size);
    float wall = texture(Profile, coord).r;
    if (r >= wall) return vec2(0.0);

    float t = Motion.x;
    float behind = (Fan.w - r) / (0.085 + 0.44 * Fan.w);
    float rim = length(vec2(delta.x * 0.85, delta.y));
    vec3 q = p * vec3(8.5, 9.0, 7.0);
    q.y -= 1.9 * t;
    q.z -= 6.7 * t;
    float billow = fireNoise(q + Flame.w);
    float curl = fireNoise(2.74 * q + vec3(1.7 * billow, -1.7 * t, 2.8 * billow));
    float gate = fireNoise(q * vec3(0.41, 0.205, 0.41) + vec3(0, -0.05 * t, 0.19 * t));
    float heat = 0.6 * billow + 0.4 * curl + 0.42 * (gate - 0.5);
    float core = length(vec2(rim, (behind - 0.39) * 1.52));
    float body = 1.0 - smoothstep(0.69, 1.12, core - 0.65 * (heat - 0.5));
    float tongue = (1.0 - smoothstep(0.45, 1.38, behind)) * smoothstep(0.52, 0.84, heat)
                 * (1.0 - smoothstep(0.67, 1.12, rim));
    float edge = smoothstep(0.0, 0.16, behind) * (1.0 - smoothstep(0.85, 1.0, abs(delta.x)))
               * (1.0 - smoothstep(0.80, 1.0, abs(delta.y)));
    float density = edge * (body + tongue) * (0.44 + 1.12 * heat);
    float temperature = 1.07 - 0.59 * core + 1.14 * (heat - 0.46) + 0.25 * tongue;
    return vec2(2.3 * density, max(0.19, temperature));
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
    bool fan = Motion.y == 4.0;
    if (fan) {
        mat3 axes = mat3(Trail, cross(Trail, Fan.xyz), Fan.xyz);
        origin = origin * axes;
        ray = ray * axes;
    }
    vec3 inv = 1.0 / mix(ray, vec3(0.00001), lessThan(abs(ray), vec3(0.00001)));
    bool palm = Motion.y == 1.0 || Motion.y == 5.0;
    bool ball = Motion.y == 2.0;
    vec3 lower = vec3(-1.0, palm ? -0.4 : (Motion.y > 2.5 ? -0.23 : -0.015), -1.0);
    vec3 upper = vec3(1.0, palm ? 2.8 : 1.5, 1.0);
    if (Motion.y == 5.0) {
        lower.y = -0.72;
        upper.y = 1.76;
    }
    if (ball) {
        lower = vec3(-1.55) + min(Trail * 1.8, vec3(0.0));
        upper = vec3(1.55) + max(Trail * 1.8, vec3(0.0));
    }
    if (fan) {
        upper = Fan.w * vec3(sin(Flame.x), Flame.y, 1.0);
        lower = vec3(-upper.xy, max(0.0, Fan.w * 0.20 - 0.12));
    }
    vec3 a = (lower - origin) * inv;
    vec3 b = (upper - origin) * inv;
    vec3 lo = min(a, b), hi = max(a, b);
    float first = max(0.0, max(max(lo.x, lo.y), lo.z));
    float last = min(limit, min(min(hi.x, hi.y), hi.z));
    if (last <= first) discard;
    float visibility = Flame.z;
    if (fan && Motion.z > 0.5) {
        visibility *= 0.26 + 0.70 * smoothstep(0.025, 0.15, length(uv - 0.5));
    } else if (!palm && Motion.z > 0.5) {
        // Leave the aiming cone clear even during a swell or with a lowered camera.
        visibility *= (0.07 + 0.85 * smoothstep(0.12, 0.46, length(uv - 0.5)))
                    * (1.0 - 0.62 * smoothstep(0.35, 0.8, uv.y));
    }
    float stride = (last - first) / 28.0;
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float t = first + stride * jitter;
    vec4 total = vec4(0.0);
    for (int i = 0; i < 28; ++i, t += stride) {
        vec2 sampleValue = fan ? spray(origin + t * ray) : sampleFire(origin + t * ray);
        float alpha = 1.0 - exp(-sampleValue.x * stride * (palm ? 4.7 : (Motion.y > 2.5 ? 8.0 : 3.8)));
        vec3 color = fireColor(sampleValue.y);
        if (fan) color = mix(color, vec3(1.0, 0.97, 0.65), smoothstep(0.76, 1.20, sampleValue.y));
        if (Motion.y == 5.0)
            color = mix(color, vec3(0.95, 0.97, 1.0), smoothstep(0.3, 0.83, origin.y + t * ray.y));
        if (ball && Flame.x > 0.5) {
            float heat = max(0.0, sampleValue.y);
            color = mix(fireColor(heat * heat), vec3(1.0, 0.99, 0.89), smoothstep(0.74, 0.96, heat));
        }
        total += vec4(color, 1.0) * alpha * (1.0 - total.a);
        if (total.a > 0.985) break;
    }
    if (ball && Flame.x > 0.5 && total.a > 0.01) {
        // Looking down the trail, the cool wake can otherwise hide the hot source.
        // Integrate the luminous core only along the visible portion of this ray.
        float nearest = clamp(-dot(origin, ray), first, last);
        vec3 p = origin + nearest * ray;
        float ripple = fireNoise(p * 4.0 + Flame.w - Motion.x * vec3(0.0, 3.2, 0.0));
        float d = length(p) + 0.18 * (ripple - 0.5);
        float glow = (1.0 - smoothstep(0.22, 0.81, d)) * smoothstep(0.0, 0.65, total.a);
        vec3 light = vec3(1.0, 0.995, 0.86 + 0.08 * ripple);
        total = mix(total, vec4(light, 1.0), 0.97 * glow);
    }
    fragColor = total * visibility;
}
