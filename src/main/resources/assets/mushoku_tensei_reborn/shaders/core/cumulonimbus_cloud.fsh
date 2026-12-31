#version 150
uniform sampler2D Sampler0;
uniform sampler2D SceneDepth;
uniform sampler2D Surface;
uniform vec2 Ground; // cloud base above build minimum, fallback surface relative to cloud
uniform vec4 Gust;   // intensity, travelled distance, unit heading in XZ
uniform vec4 Wind;
uniform vec4 CloudCenter; // base relative to camera, horizontal radius
uniform vec4 CloudShape;  // deck height, wall drop, coverage, step budget
uniform vec4 CloudMotion; // seconds since formation, seed, sky lighting
uniform vec2 Finale;
uniform float SquallRain;
uniform vec2 LightningCore; // centre Y relative to deck base, radius (zero for Cumulonimbus)
in vec2 uv;
in vec4 nearPoint;
in vec4 farPoint;
out vec4 fragColor;

// Sample independent oblique sections of the same seamless noise volume in cloud space.
float field(vec3 p) {
    vec2 seed = vec2(CloudMotion.y, -CloudMotion.y * 0.73);
    return 0.45 * textureLod(Sampler0, p.xz + p.y * vec2(0.37, -0.24) + seed, 0.0).r
         + 0.30 * textureLod(Sampler0, p.zy + p.x * vec2(0.18, 0.45) - seed, 0.0).r
         + 0.25 * textureLod(Sampler0, p.yx - p.z * vec2(0.53, 0.15) + seed.yx, 0.0).r;
}

mat2 rotation(float angle) {
    float c = cos(angle), s = sin(angle);
    return mat2(c, s, -s, c);
}

vec4 deck(vec3 origin, vec3 dir, float limit) {
    float radius = CloudCenter.w;
    if (radius < 0.05 || CloudShape.z < 0.001) return vec4(0.0);
    vec3 inv = 1.0 / mix(dir, vec3(0.00001), lessThan(abs(dir), vec3(0.00001)));
    // The hanging core extends below the deck, especially as the latter collapses.
    float bottomY = min(-CloudShape.y - 3.0, LightningCore.x - LightningCore.y);
    float topY = max(CloudShape.x + 2.0, LightningCore.x + LightningCore.y);
    vec3 a = (vec3(-radius, bottomY, -radius) - origin) * inv;
    vec3 b = (vec3( radius, topY, radius) - origin) * inv;
    vec3 lo = min(a,b), hi = max(a,b);
    float start = max(0.0, max(max(lo.x,lo.y),lo.z));
    float end = min(limit, min(min(hi.x,hi.y),hi.z));
    if (end <= start) return vec4(0.0);

    float stepSize = max(0.40, (end-start) / CloudShape.w);
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056,0.00583715))));
    float t = start + jitter * stepSize;
    float time = CloudMotion.x;
    mat2 billow = rotation(Wind.y - Wind.x);
    mat2 detailTurn = rotation(Wind.z - Wind.x);
    vec2 drift = vec2(1.25, -0.72) * time;
    float trans = 1.0;
    vec3 light = vec3(0.0);
    for (int i=0; i<48; ++i, t+=stepSize) {
        if (t >= end || trans < 0.015) break;
        vec3 p = origin + dir * t;
        float distanceFromEye = length(p.xz);
        float r = distanceFromEye / radius;
        if (r > 1.0) continue;
        float core = exp(-r*r*10.5);
        // Leave a soft eye and build a denser eyewall around it, as the storm
        // grows from a harmless forming deck into a rotating supercell.
        float eyeClear = smoothstep(0.035, 0.20, r);
        float wall = exp(-pow((r - 0.24) / 0.18, 2.0));
        float squeeze = 1.0 + 0.24 * Finale.x;
        float reach = distanceFromEye * squeeze;
        float twist = Wind.x + 0.52 * Finale.x * core - 1.45 * log(1.0 + 0.055 * reach);
        vec2 spiral = rotation(twist + p.y * 0.008) * p.xz * squeeze;
        vec2 broadPos = billow * spiral + drift;
        vec2 finePos = detailTurn * spiral + 1.6 * drift;
        float broad = field(vec3(broadPos.x, p.y - time * 0.30, broadPos.y) * 0.012);
        float detail = field(vec3(finePos.x, p.y - time * 0.52, finePos.y) * 0.037 + vec3(0.2, -0.008, 0.33));
        float radial = (rotation(0.54 * (broad - 0.5)) * spiral).x / max(1.0, reach);
        float arms = radial * (4.0 * radial * radial - 3.0) * smoothstep(0.0, 9.0, reach) * Wind.w;
        float n = (broad - 0.5) * 1.2 + (detail - 0.5) * 0.72 + 0.22 * arms;
        float bottom = -CloudShape.y * core + 3.5*r*r - n*7.0;
        float top = CloudShape.x * (0.86 - 0.28*r*r + n*0.35);
        float h = (p.y-bottom) / max(0.1,top-bottom);
        float anvil = smoothstep(0.44, 0.90, r) * smoothstep(0.80, 0.48, h);
        top += CloudShape.x * 0.18 * anvil;
        h = (p.y-bottom) / max(0.1,top-bottom);
        float rim = 0.91 + n*0.23 - 0.36*(h-0.62)*(h-0.62);
        float envelope = min(min(h, 1.0-h), (rim-r)*1.8);
        float density = smoothstep(-0.065, 0.19, envelope + n*0.16) * (1.0 - smoothstep(0.86, 1.0, r));
        density *= mix(0.34 + 0.36 * wall, 1.0, eyeClear);
        density += wall * smoothstep(0.18, 0.55, h) * 0.08;
        float coreDensity = 0.0;
        float coreLight = 0.0;
        if (LightningCore.y > 0.0) {
            density *= 1.0 - smoothstep(0.25, 1.0, Finale.x);
            vec3 q = (p - vec3(0.0, LightningCore.x, 0.0)) / LightningCore.y;
            if (dot(q, q) < 1.0) {
                // Billows ride the shrinking sphere. Light from above and one side reveals its curvature.
                vec3 flow = vec3(q.xz, q.y);
                flow.xy = rotation(Wind.x) * flow.xy;
                float billows = field(flow * 0.57 + time * vec3(0.018, -0.01, 0.024)) - 0.5;
                float grain = field(flow * 1.41 - time * vec3(0.02, 0.026, 0.03)) - 0.5;
                float turbulence = 0.31 * billows + 0.13 * grain;
                float distanceToSkin = length(q) - turbulence;
                coreDensity = (1.0 - smoothstep(0.58, 0.92, distanceToSkin))
                        * (1.0 - smoothstep(0.90, 1.0, length(q)));
                coreLight = clamp(0.38 + dot(q, vec3(-0.40, 0.48, 0.20)) + turbulence * 1.5, 0.0, 1.0);
                density = max(density, 1.35 * coreDensity);
            }
        }
        if (density < 0.001) continue;
        float absorb = 1.0 - exp(-density * stepSize * (0.22 + 0.24*broad) * CloudShape.z);
        float sun = clamp(0.12 + 0.70*h - 0.30*n - 0.075*arms + 0.11*r - 0.08*core, 0.0, 1.0);
        vec3 tint = mix(vec3(0.055,0.075,0.10), vec3(0.52,0.58,0.64), sun) * CloudMotion.z;
        tint += vec3(0.035, 0.055, 0.09) * wall * (1.0 - h);
        if (coreDensity > 0.0) {
            vec3 shadow = mix(vec3(0.016, 0.020, 0.033), vec3(0.27, 0.32, 0.41), coreLight);
            tint = mix(tint, shadow * CloudMotion.z, smoothstep(0.0, 0.30, coreDensity));
        }
        vec3 offset = p + vec3(0.0, LightningCore.y > 0.0 ? -LightningCore.x : CloudShape.y, 0.0);
        tint += vec3(0.39,0.36,0.55) * min(1.35, Finale.y * max(0.0, 1.0 - dot(offset, offset) / 1156.0));
        light += trans * absorb * tint;
        trans *= 1.0 - absorb;
    }
    return vec4(light, 1.0-trans);
}

float ground(vec2 xz) {
    ivec2 ij = ivec2(floor(xz + 0.5)) + textureSize(Surface, 0) / 2;
    vec2 h = texelFetch(Surface, ij, 0).rg;
    float encoded = dot(h, vec2(255.0, 65280.0));
    return encoded < 0.5 ? Ground.y : encoded - 1.0 - Ground.x;
}

// The same moving coordinates carry both the surface folds and the taller, softer sweeps.
vec2 flowAt(vec2 xz) {
    vec2 wind = Gust.zw;
    return vec2(dot(xz, wind) - Gust.y, dot(xz, vec2(-wind.y, wind.x)));
}

float groundVapour(vec2 xz, float height) {
    vec2 flow = flowAt(xz);
    float swell = textureLod(Sampler0, flow * vec2(0.012, 0.042) + CloudMotion.y, 0.0).r;
    flow.y += 1.6 * swell;
    flow.x -= 0.85 * height;
    float fold = textureLod(Sampler0, flow * vec2(0.026, 0.084)
                           + vec2(0.004 * Gust.y, 0.07 * height), 0.0).r;
    float crest = 0.24 + 1.12 * swell + 0.55 * fold;
    float wisp = textureLod(Sampler0, flow * vec2(0.052, 0.115)
                           + vec2(-0.009 * Gust.y, 0.36 * (height - crest)), 0.0).r;
    float body = 1.0 - smoothstep(0.0, crest + 1.25, height);
    float sweep = 1.0 - smoothstep(0.0, 0.45 + 0.54 * fold, abs(height - crest));
    return body * (0.06 + 0.26 * fold)
         + sweep * (0.09 + 1.30 * smoothstep(0.12, 0.90, wisp)) * (0.40 + 0.60 * swell);
}

// Sample the thin surface layer separately so long, steep rays cannot step over it.
float groundMist(vec3 origin, vec3 dir, float start, float end) {
    if (dir.y < -0.001) start = max(start, end + 6.0 / dir.y);
    end = min(end, start + min(64.0, 6.0 / max(0.001, abs(dir.y))));
    if (end <= start) return 0.0;

    float depth = 0.0;
    // Spend more samples near the camera on level views and near the ground from above.
    float overhead = smoothstep(2.0, 6.0, (start - end) * dir.y);
    float bias = mix(0.82, -0.6, overhead);
    const int steps = 20;
    for (int i = 0; i < steps; ++i) {
        float u = (float(i) + 0.5) / float(steps);
        float t = mix(start, end, u + bias * u * (u - 1.0));
        vec3 p = origin + dir * t;
        if (p.y >= 0.0) continue;
        float height = p.y - ground(p.xz);
        if (height <= 0.0 || height >= 4.0) continue;
        float edge = smoothstep(0.0, 14.0, CloudCenter.w - length(p.xz));
        float weight = (1.0 + bias * (2.0 * u - 1.0)) * (end - start) / float(steps);
        // Leave the space immediately around the eye clear. From above, empty air
        // before the ground layer should not attenuate the sweep at the hit.
        float fade = smoothstep(0.45, 2.25, t) * exp(-0.082 * (1.0 - overhead) * (t - start));
        depth += weight * edge * fade * groundVapour(p.xz, height);
    }
    return 0.54 * (1.0 - exp(-0.21 * depth));
}

// Cloud-relative Y is zero at the local deck base, regardless of dimension or terrain.
// Broad folds drift with the surface wind and shear gently as they rise.
float airMist(vec3 origin, vec3 dir, float start, float end) {
    float depth = 0.0;
    const int steps = 24;
    float stride = (end - start) / float(steps);
    for (int i = 0; i < steps; ++i) {
        float t = start + (float(i) + 0.5) * stride;
        vec3 p = origin + dir * t;
        float groundY = ground(p.xz);
        float height = p.y - groundY;
        float column = max(-groundY, 8.0);
        if (height <= 0.35 || height >= column - 0.5) continue;
        float h = clamp(height / column, 0.0, 1.0);
        float edge = 1.0 - smoothstep(0.78, 1.0, length(p.xz) / CloudCenter.w);
        vec2 flow = flowAt(p.xz);
        float rise = p.y - 0.19 * Gust.y;
        vec2 sheet = flow * vec2(0.0038, 0.010) + rise * vec2(-0.004, 0.006);
        float swell = textureLod(Sampler0, sheet + CloudMotion.y, 0.0).r;
        vec2 fold = flow * vec2(0.008, 0.016) + vec2(0.002, 0.022) * rise;
        float detail = textureLod(Sampler0, fold + 0.32 * swell, 0.0).r;
        float density = smoothstep(0.18, 0.84, 0.62 * swell + 0.38 * detail);
        float sheetBand = 0.35 + 0.65 * exp(-pow((h - (0.18 + 0.58 * swell)) / 0.22, 2.0));
        float lift = smoothstep(0.02, 0.16, h) * (1.0 - smoothstep(0.84, 1.0, h));
        // Supercell (MIT): layered, slowly drifting vertical bands behind the close streaks.
        // Sample only the visible column above its actual roof, without forming a wall at the eye.
        if (SquallRain > 0.0) {
            vec2 drift = flow - vec2(0.6, 0.18) * CloudMotion.x;
            float curtain = textureLod(Sampler0, drift / 26.0 + CloudMotion.y, 0.0).r;
            float bands = textureLod(Sampler0, drift * vec2(0.19, 0.08), 0.0).r;
            float fall = textureLod(Sampler0, vec2(drift.x * 0.35, (p.y + CloudMotion.x * 16.0) * 0.06), 0.0).r;
            float veil = smoothstep(0.46, 0.64, curtain) * smoothstep(0.38, 0.62, bands)
                       * (0.55 + 0.9 * smoothstep(0.45, 0.75, fall));
            depth += SquallRain * edge * smoothstep(4.0, 16.0, t) * (0.12 + 2.2 * veil);
        }
        depth += edge * lift * sheetBand * (0.06 + 0.72 * density) * exp(-0.006 * (t - start));
    }
    // The formation path is short and bright, so compensate gently at small radii.
    float extinction = 0.010 * clamp(112.0 / CloudCenter.w, 1.0, 3.5);
    return 0.40 * (1.0 - exp(-extinction * stride * depth));
}

float mist(vec3 origin, vec3 dir, float limit) {
    float radius = CloudCenter.w;
    if (Gust.x <= 0.0 || radius < 0.05) return 0.0;
    float a = max(dot(dir.xz, dir.xz), 0.000001);
    float b = dot(origin.xz, dir.xz);
    float disc = b*b - a * (dot(origin.xz, origin.xz) - radius*radius);
    if (disc <= 0.0) return 0.0;
    float start = max(0.0, (-b - sqrt(disc)) / a);
    float end = min(limit, (-b + sqrt(disc)) / a);
    if (dir.y > 0.0) end = min(end, -origin.y / dir.y);
    else if (dir.y < 0.0) start = max(start, -origin.y / dir.y);
    else if (origin.y >= 0.0) return 0.0;
    if (end <= start) return 0.0;
    float low = groundMist(origin, dir, start, end);
    float high = airMist(origin, dir, start, end);
    return Gust.x * (low + high * (1.0 - low));
}

void main() {
    if (CloudMotion.w > 0.5) {
        vec4 integrated = texture(SceneDepth, uv);
        if (integrated.a < 0.004) discard;
        fragColor = vec4(integrated.rgb / integrated.a, integrated.a);
        return;
    }
    vec3 nearPos = nearPoint.xyz / nearPoint.w;
    vec3 origin = nearPos - CloudCenter.xyz;
    vec3 dir = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    float sceneDepth = texture(SceneDepth, uv).r;
    vec4 hit = mix(nearPoint, farPoint, sceneDepth);
    float limit = length(hit.xyz / hit.w - nearPos);
    // Beyond loaded terrain use the same locked surface as the height map.
    float mistLimit = limit;
    if (sceneDepth >= 1.0 && dir.y < -0.001 && origin.y > Ground.y)
        mistLimit = min(limit, (Ground.y - origin.y) / dir.y);
    float haze = mist(origin, dir, mistLimit);
    vec3 sunlit = vec3(0.88, 0.94, 0.97);
    vec3 overcast = vec3(0.68, 0.75, 0.78);
    vec3 colour = mix(sunlit, overcast, smoothstep(0.12, 0.75, CloudShape.z)) * CloudMotion.z;
    vec4 cloud = deck(origin, dir, limit);
    vec4 vapour = vec4(colour, 1.0) * haze;
    // From above, the deck occludes the vapour beneath it.
    fragColor = origin.y > 0.0 ? cloud + (1.0 - cloud.a) * vapour
                               : vapour + (1.0 - haze) * cloud;
}
