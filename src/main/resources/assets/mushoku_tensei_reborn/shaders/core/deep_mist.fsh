#version 150
// Bounded ray interval and transmittance adapted from Orbital Laser's hu_volume,
// mod/shaders/hurricane.wgsl. See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform vec4 MistCenter; // feet relative to camera, current radius
uniform vec4 MistPhase;  // water, heat, frost, expansion
uniform vec4 MistMotion; // seconds from activation, seed, local light, fade (-1 for composite)
in vec2 uv;
in vec4 nearPoint;
in vec4 farPoint;
out vec4 fragColor;

// Vectorized value noise. Stretch the coarse layer into moving banks, then curl the edges independently.
vec4 corners(vec4 n) {
    n = fract(n * .1031);
    n *= n + 33.33;
    return fract(n * (n + n));
}

float mistNoise(vec3 p) {
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 xy = dot(floor(p), vec3(1, 57, 113)) + vec4(0, 1, 57, 58);
    vec4 v = mix(corners(xy), corners(xy + 113.0), f.z);
    vec2 x = mix(v.xz, v.yw, f.x);
    return mix(x.x, x.y, f.y);
}

vec4 pool(vec3 o, vec3 ray, float first, float last) {
    if (MistPhase.x < .001 || abs(ray.y) < .0001) return vec4(0);
    float hit = (.078 - o.y) / ray.y;
    if (hit < first || hit > last) return vec4(0);
    vec2 p = o.xz + hit * ray.xz;
    float r = length(p);
    float t = MistMotion.x;
    float uneven = mistNoise(vec3(1.25 * p, .54 * t) + MistMotion.y);
    float bank = 1.0 - smoothstep(.67, 1.0, r / MistCenter.w + .19 * (uneven - .5));
    float wave = .5 + .5 * cos(15.0 * r - 5.6 * t + 5.0 * uneven);
    float glint = pow(wave, 8.0) * smoothstep(.17, .64, uneven);
    vec3 water = mix(vec3(.27,.48,.55), vec3(.64,.78,.84), .48 * wave + .52 * uneven);
    water = mix(water, vec3(.94,.99,1.0), glint);
    return vec4(water, (.49 + .44 * glint) * bank * MistPhase.x);
}

vec4 medium(vec3 p) {
    float time = MistMotion.x;
    float expand = MistPhase.w;
    float r = length(p.xz);
    float edge = r / MistCenter.w;
    // Steam rises in separate plumes. Cooling drives a much wider horizontal bank out under them.
    vec2 outward = p.xz / max(r, .4);
    vec3 flow = p - vec3(-.48, .19, .22) * time;
    flow.xz -= outward * 4.8 * expand;
    flow.y -= .72 * min(time, 0.0);
    vec3 q = flow * mix(vec3(.85,.54,.85), vec3(.23,.44,.23), expand);
    float billow = mistNoise(q + MistMotion.y);
    float detail = mistNoise(q * 2.73 + vec3(billow * 1.8, -.32 * time, .22 * time));
    float n = .69 * billow + .31 * detail;
    float rim = 1.0 - smoothstep(.68, 1.0, edge + .31 * (n - .45));
    float plume = smoothstep(.38, .7, n) * smoothstep(-.08, .19, p.y)
            * (1.0 - smoothstep(.44, 1.0, p.y / (1.25 + 2.75 * billow)));
    float steam = MistPhase.y * plume * (.32 + .6 * (1.0 - MistPhase.z));

    // The rolling head runs higher than the trailing layer, leaving a continuous cool core at eye height.
    float lip = smoothstep(.46, .74, edge) * (1.0 - smoothstep(.74, 1.0, edge));
    float head = lip * (1.0 - smoothstep(1.5, 4.0, time));
    float top = mix(1.4, 4.2, expand) * (.55 + .94 * billow) + 1.4 * head;
    float layer = smoothstep(-.22 - 1.78 * expand, .12, p.y) * (1.0 - smoothstep(.54 * top, top, p.y));
    float frost = MistPhase.z * layer * (.13 + .47 * expand + .25 * head);
    float density = rim * (steam + frost * (.33 + .94 * smoothstep(.14, .81, n)));
    float light = clamp(.17 + .52 * n + .3 * smoothstep(.1, top, p.y) + .12 * head, 0.0, 1.0);
    // Start blue-grey, then let scattering lift the rolling bank to a milky neutral white.
    vec3 tint = mix(vec3(.57,.61,.69), vec3(1.0,.995,.96), light);
    tint = mix(tint, mix(vec3(.61,.62,.67), vec3(1.0,.98,.96), light), expand);
    tint += vec3(.13,.08,.04) * steam;
    return vec4(tint, density * MistMotion.w);
}

void main() {
    if (MistMotion.w < 0.0) {
        vec4 layer = texture(SceneDepth, uv);
        if (layer.a < .004) discard;
        fragColor = vec4(layer.rgb / layer.a, layer.a);
        return;
    }
    vec3 start = nearPoint.xyz / nearPoint.w;
    vec3 o = start - MistCenter.xyz;
    vec3 ray = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    vec4 hit = mix(nearPoint, farPoint, texture(SceneDepth, uv).r);
    float first = 0.0;
    float last = length(hit.xyz / hit.w - start);
    if (abs(ray.y) > .00001) {
        float bottom = (-2.0 - o.y) / ray.y;
        float top = (9.0 - o.y) / ray.y;
        first = max(first, min(bottom, top));
        last = min(last, max(bottom, top));
    } else if (o.y < -2.0 || o.y > 9.0) discard;
    float a = dot(ray.xz, ray.xz);
    float b = dot(o.xz, ray.xz);
    float c = dot(o.xz, o.xz) - MistCenter.w * MistCenter.w;
    float d = b*b - a*c;
    if (a > 1e-8) {
        if (d <= 0.0) discard;
        float root = sqrt(d);
        first = max(first, (-b - root) / a);
        last = min(last, (-b + root) / a);
    } else if (c > 0.0) discard;
    if (last <= first) discard;

    vec4 total = vec4(0);
    if (MistPhase.y + MistPhase.z > .001) {
        float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(.06711056,.00583715))));
        float stepSize = (last - first) / 24.0;
        float t = first + jitter * stepSize;
        for (int i = 0; i < 24; i++, t += stepSize) {
            vec4 fog = medium(o + ray * t);
            float opacity = 1.0 - exp(-fog.a * stepSize);
            total += vec4(fog.rgb, 1.0) * opacity * (1.0 - total.a);
            if (total.a > .991) break;
        }
    }
    vec4 water = pool(o, ray, first, last);
    total += vec4(water.rgb, 1.0) * water.a * (1.0 - total.a) * MistMotion.w;
    fragColor = vec4(total.rgb * MistMotion.z, total.a);
}
