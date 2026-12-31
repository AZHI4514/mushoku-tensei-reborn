#version 150
// Rotating foot, lofted haze and bounded transmittance adapted from hu_dust and hu_volume
// in Orbital Laser mod/shaders/hurricane.wgsl. See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform vec4 StormCenter; // base relative to camera, expanding radius
uniform vec3 StormShape;  // height, expansion fraction, material scale (one for a full field)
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
    float edge = length(p.xz) / StormCenter.w;
    float h = p.y / StormShape.x;
    p *= StormShape.z;
    float r = length(p.xz);
    vec2 spiral = turn(-.32 * time + .68 * h - .043 * r) * p.xz;
    vec3 q = vec3(spiral * .208, .31 * p.y - .55 * time) + StormMotion.y;
    float swell = noise3d(q);
    vec2 gust = turn(-.51 * time + .31 * swell) * p.xz;
    float ripple = noise3d(vec3(gust * .47, p.y * 1.48 - .83 * time + 2.4 * swell));
    float n = .68 * swell + .32 * ripple;
    float rim = smoothstep(.48, .87, edge);
    float face = 1.0 - smoothstep(.84, 1.01, edge + .24 * (.51 - n));
    // With no ground plane under the hand, taper the base and sides into loose billows.
    if (StormShape.z > 1.0) {
        float reach = length(vec2(edge, 2.0 * h - 1.0));
        face = 1.0 - smoothstep(.12, .91, reach + .64 * (.52 - n));
        face *= 1.0 - smoothstep(.84, 1.0, reach);
    }
    float top = (.28 + .68 * swell + .24 * ripple + .11 * rim) * (.24 + .76 * StormShape.y);
    float foot = (1.0 - smoothstep(.08, .47, h)) * smoothstep(.38, .79, n) * (.4 + 1.4 * rim);
    float haze = (1.0 - smoothstep(.57 * top, top, h)) * (.6 + .8 * n);
    float crest = smoothstep(.45, .74, n) * rim;
    float density = face * (.66 * foot + (.43 + .72 * crest) * haze) * StormMotion.w;
    // Dark ochre at ground level, amber along the leading face, pale sand on the crest.
    float sun = dot(normalize(p.xz + vec2(.0001)), vec2(-.81, .58));
    float lit = clamp(.13 + .64 * h + .57 * (n - .26) + .13 * sun * rim + .13 * crest, 0.0, 1.0);
    vec3 tint = mix(vec3(.32, .155, .052), vec3(.81, .515, .208), smoothstep(.03, .56, lit));
    tint = mix(tint, vec3(1.0, .838, .562), smoothstep(.49, .95, lit));
    tint *= .82 + .22 * ripple;
    return vec4(tint, density * StormShape.z);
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
    // The short palm path is sampled densely enough to need no screen-space dither.
    float jitter = StormShape.z > 1.0 ? .5 : fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(.06711056,.00583715))));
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
