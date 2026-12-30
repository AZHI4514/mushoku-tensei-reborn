#version 150
// Rotating foot, lofted haze and bounded transmittance adapted from hu_dust and hu_volume
// in Orbital Laser mod/shaders/hurricane.wgsl. See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform vec4 StormCenter; // base relative to camera, expanding radius
uniform vec2 StormShape;  // maximum height, expansion fraction
uniform vec4 StormMotion; // seconds, seed, daylight, fade (-1 composites the half-resolution layer)
in vec2 uv;
in vec4 nearPoint;
in vec4 farPoint;
out vec4 fragColor;

vec4 corners(vec4 n) {
    n = fract(n * .1031);
    n *= n + 33.33;
    return fract(n * (n + n));
}

float noise3d(vec3 p) {
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 xy = dot(floor(p), vec3(1, 57, 113)) + vec4(0, 1, 57, 58);
    vec4 v = mix(corners(xy), corners(xy + 113.0), f.z);
    vec2 x = mix(v.xz, v.yw, f.x);
    return mix(x.x, x.y, f.y);
}

mat2 turn(float a) {
    float c = cos(a), s = sin(a);
    return mat2(c, s, -s, c);
}

// Two independently advected octaves: wind rounds the edge while sand climbs the billows.
// Unlike a hurricane there is no safe eye. A continuous core hides distant silhouettes.
vec4 sand(vec3 p) {
    float time = StormMotion.x;
    float r = length(p.xz);
    float edge = r / StormCenter.w;
    float h = p.y / StormShape.x;
    vec2 spiral = turn(-.32 * time + .68 * h - .043 * r) * p.xz;
    vec3 q = vec3(spiral * .208, .31 * p.y - .55 * time) + StormMotion.y;
    float swell = noise3d(q);
    vec2 gust = turn(-.51 * time + .31 * swell) * p.xz;
    float ripple = noise3d(vec3(gust * .47, p.y * 1.48 - .83 * time + 2.4 * swell));
    float n = .68 * swell + .32 * ripple;
    // Wind-sheared ribbons cut across the large rotating billows. The lower gusts
    // flash through a dark core while the crest catches the warm light above.
    float sheet = noise3d(vec3(spiral * .37, p.y * 2.44 - .92 * time + 2.2 * swell));
    float streak = smoothstep(.48, .80, sheet) * (.35 + .65 * ripple);
    float rim = smoothstep(.48, .87, edge);
    float face = 1.0 - smoothstep(.84, 1.01, edge + .24 * (.51 - n));
    float top = (.28 + .68 * swell + .24 * ripple + .11 * rim) * (.24 + .76 * StormShape.y);
    float foot = (1.0 - smoothstep(.08, .47, h)) * smoothstep(.38, .79, n) * (.4 + 1.4 * rim);
    float haze = (1.0 - smoothstep(.57 * top, top, h)) * (.6 + .8 * n);
    float crest = smoothstep(.45, .74, n) * rim;
    float density = face * (.66 * foot + (.43 + .72 * crest + .35 * streak) * haze) * StormMotion.w;
    // Dark ochre at ground level, amber along the leading face, pale sand on the crest.
    float sun = dot(normalize(p.xz + vec2(.0001)), vec2(-.81, .58));
    float lit = clamp(.13 + .64 * h + .57 * (n - .26) + .13 * sun * rim + .13 * crest, 0.0, 1.0);
    vec3 grain = mix(vec3(.32, .155, .052), vec3(.81, .515, .208), smoothstep(.03, .56, lit));
    grain = mix(grain, vec3(1.0, .838, .562), smoothstep(.49, .95, lit));
    grain = mix(grain * (.82 + .22 * ripple), vec3(1.0,.82,.48), .65 * streak);
    return vec4(grain, density);
}

// Cross sections of a moving world-space lattice. Project through the dominant axis,
// so streaks keep parallax during a turn and never skim across a nearer wall or the HUD.
void drift(inout vec4 acc, vec3 o, vec3 ray, float first, float last) {
    // Follow the visible face as it expands. The five-block sampling budget starts at
    // ray entry, not at the camera. Stop grains above the irregular top of the bank.
    float entry = max(first, .65);
    vec3 point = o + ray * entry;
    float height = point.y / (StormShape.x * (.24 + .76 * StormShape.y));
    float strength = (1.0 - smoothstep(.32, .75, height)) * smoothstep(0.0, 1.2, last - entry);
    if (strength <= .001 || first > 48.0) return;
    float size = clamp(.23 * entry, 1.0, 2.2);
    vec3 d = abs(ray);
    if (d.x > d.z && d.x > d.y) { ray = ray.zyx; o = o.zyx; }
    else if (d.y > d.z) { ray = ray.xzy; o = o.xzy; }
    float z = o.z + entry * ray.z;
    float plane = floor(z) + step(0.0, ray.z);
    for (int i = 0; i < 4; i++, plane += sign(ray.z)) {
        float t = (plane - o.z) / ray.z;
        if (t >= min(last, entry + 5.0)) break;
        vec2 p = (o.xy + ray.xy * t) * vec2(1.4, 4.0);
        p.y -= .23 * p.x + .38 * sin(.54 * p.x - 2.3 * StormMotion.x);
        p.x -= StormMotion.x * 8.5;
        vec4 k = corners(dot(floor(p), vec2(7.0, 43.0)) + plane * 197.0 + vec4(1, 5, 71, 331));
        vec2 dist = (fract(p) - (.2 + .6 * k.xy)) * vec2(9.0, 26.0);
        dist /= vec2(1.45, 1.15) * size;
        float fleck = (1.0 - smoothstep(.35, 1.0, dot(dist,dist))) * (.34 + .62 * k.z);
        fleck *= mix(1.0, smoothstep(.5, .76, k.z), smoothstep(2.0, 9.0, entry));
        vec3 color = mix(vec3(.23,.10,.03), vec3(1.0,.87,.56), step(.36, k.w));
        float a = fleck * StormMotion.w * strength * (1.0 - smoothstep(.7, 5.0, t - entry));
        acc += vec4(color,1.0) * a * (1.0 - acc.a);
    }
}

void main() {
    if (StormMotion.w < 0.0) {
        vec4 layer = texture(SceneDepth, uv);
        if (layer.a < .004) discard;
        fragColor = vec4(layer.rgb / layer.a, layer.a);
        return;
    }
    vec3 start = nearPoint.xyz / nearPoint.w;
    vec3 o = start - StormCenter.xyz;
    vec3 ray = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    vec4 hit = mix(nearPoint, farPoint, texture(SceneDepth, uv).r);
    float first = 0.0;
    float last = length(hit.xyz / hit.w - start);
    if (abs(ray.y) > .00001) {
        float bottom = (-o.y) / ray.y;
        float top = (StormShape.x - o.y) / ray.y;
        first = max(first, min(bottom, top));
        last = min(last, max(bottom, top));
    } else if (o.y < 0.0 || o.y > StormShape.x) discard;
    float a = dot(ray.xz, ray.xz);
    float b = dot(o.xz, ray.xz);
    float c = dot(o.xz, o.xz) - StormCenter.w * StormCenter.w;
    float d = b*b - a*c;
    if (a > 1e-8) {
        if (d <= 0.0) discard;
        float root = sqrt(d);
        first = max(first, (-b - root) / a);
        last = min(last, (-b + root) / a);
    } else if (c > 0.0) discard;
    if (last <= first) discard;

    vec4 total = vec4(0);
    drift(total, o, ray, first, last);
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(.06711056,.00583715))));
    // Bias samples toward the visible front. Long chords saturate before the far wall.
    float span = last - first;
    float at = first;
    for (int i = 1; i <= 24; i++) {
        float u = float(i) / 24.0;
        float end = first + span * u * (.27 + .73 * u);
        vec4 dust = sand(o + ray * mix(at, end, jitter));
        float alpha = 1.0 - exp(-dust.a * (end - at));
        total += vec4(dust.rgb, 1.0) * alpha * (1.0 - total.a);
        if (total.a > .993) break;
        at = end;
    }
    fragColor = vec4(total.rgb * StormMotion.z, total.a);
}
