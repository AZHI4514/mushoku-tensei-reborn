#version 150
// vx_axis, vx_radius, vx_den and front-to-back integration adapted from Orbital Laser
// mod/shaders/supercell.wgsl, phases from mod/src/strike/vortex.rs. See META-INF/licenses/orbital-laser.txt.
uniform sampler2D SceneDepth;
uniform vec4 Vortex;  // ground centre relative to eye, bounding radius
uniform vec4 Wind;    // seconds, height, weather (-1 for palm), light
uniform float Opacity;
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

// The same flow is scaled into the caster's hand. Only the world pass has a cloud deck.
vec4 vortex(vec3 p) {
    bool palm = Wind.z < 0.0;
    float t = Wind.x;
    float h = p.y / Wind.y;
    vec2 plane = p.xz * (24.0 / Wind.y);
    float rope = palm ? 0.0 : smoothstep(44.0, 47.7, t);
    float lift = palm ? 0.0 : smoothstep(46.4, 48.0, t);
    float reach = palm ? 1.0 : mix(.16, 1.0, smoothstep(.0, 1.85, t));
    float s = clamp(h / (.82 * reach), 0.0, 1.0);
    float r = length(plane);
    if (r > 11.8 && (palm || h < .61)) return vec4(0.0);

    // Roll the ceiling inward. Clear pulls the crown apart and opens a bright patch of sky.
    float clearSky = Wind.z == 1.0 ? smoothstep(2.6, 6.8, t) : 0.0;
    float snow = Wind.z == 3.0 ? 1.0 : 0.0;
    float dark = Wind.z == 2.0 ? 1.0 : 0.0;
    float cloud = 0.0;
    float billow = .5;
    if (!palm && h > .61) {
        vec2 q = turn(-t * .35 + r * .16) * plane;
        billow = .7 * noise3d(vec3(q * .21, h * 8.0 - t * .16))
               + .3 * noise3d(vec3(q * .51, h * 17.0 - t * .42));
        float rim = abs(h - .814 + .038 * cos(r - t * 1.8) + .13 * (.5 - billow));
        float disc = (1.0 - smoothstep(.034, .164, rim)) * (1.0 - smoothstep(11., 19., r));
        cloud = disc * (.19 + .46 * billow) * smoothstep(1.0, 2.55, t) * (1.0 - .84 * clearSky);
    }
    // The root wanders within the footprint, with a slow S bend into the shoulder.
    float amp = mix(1.05, 2.2, rope) * sin(3.14159 * s);
    vec2 axis = vec2(sin(5.0*s - .9*t), .63*cos(3.0*s - .6*t)) * amp;
    vec2 e = plane - axis;
    float d = length(e);
    float angle = atan(e.y, e.x + .0001);
    float phase = angle - 2.45*t + 3.1*s + .5*sin(5.0*s - t);
    vec3 q = vec3(cos(phase), sin(phase), h * 3.9 - 1.5*t);
    float n = .62 * noise3d(q * 2.15) + .38 * noise3d(q * 4.5 + d * .29);
    float streak = .5 + .5 * sin(5.0*phase + h * 32.0 + 3.5*n);
    float tip = smoothstep(lift - .02, lift + .25, s);
    float width = mix(2.12, 8.1, pow(s, mix(3.5, 5.0, rope))) + .94 * (1.0 - s);
    width *= mix(.43, 1.0, tip) * mix(1.0, .38, rope) * (.67 + .55*n + .16*streak);
    float core = (1.0 - smoothstep(.52, 1.18, d / width)) * (.38 + .52*n + .19*streak);
    core *= smoothstep(lift - .03, lift + .022, h) * (1.0 - smoothstep(.72*reach, .96*reach, h));
    float swirl = .5 + .5*sin(3.0*angle - t*10.0 + 36.0*h + 1.8*n);
    float skirt = (1.0 - smoothstep(.045, .3, h)) * (1.0 - smoothstep(2.2, 6.5+4.9*n, r))
                * (.12 + n * .58 + swirl * .42) * (1.0 - rope) * smoothstep(.0, .043, h);
    float density = core + skirt + cloud;
    float side = .5 + .5 * dot(e / max(d, .001), vec2(-.85, .52));
    float light = clamp(.04 + .27*side + .35*n + .23*streak + .18*s + .17*snow - .19*dark, .0, 1.);
    vec3 tint = mix(vec3(.115, .15, .21), vec3(.85, .91, .96), light);
    tint = mix(tint, vec3(.54,.52,.49) * (.51 + n), .6 * skirt);
    vec3 crown = mix(vec3(.23,.29,.37), vec3(.97,.99,1.), billow + .16*snow - .2*dark);
    tint = mix(tint, crown, cloud / max(.001, density));
    if (palm) {
        tint = mix(tint, vec3(.75, 1., .97), .30 + .34*streak);
        density *= 1.0 - smoothstep(.74, 1.0, length(vec2(r / 12.0, 2.0*h - 1.0)));
    }
    return vec4(tint, density * (24.0 / Wind.y) * Opacity);
}

void main() {
    if (Opacity < 0.0) {
        vec4 layer = texture(SceneDepth, uv);
        if (layer.a < .004) discard;
        fragColor = vec4(layer.rgb / layer.a, layer.a);
        return;
    }
    vec3 start = nearPoint.xyz / nearPoint.w;
    vec3 o = start - Vortex.xyz;
    vec3 ray = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    vec4 hit = mix(nearPoint, farPoint, texture(SceneDepth, uv).r);
    float first = 0.0;
    float last = length(hit.xyz / hit.w - start);
    if (abs(ray.y) > .00001) {
        float bottom = (-o.y) / ray.y;
        float top = (Wind.y - o.y) / ray.y;
        first = max(first, min(bottom, top));
        last = min(last, max(bottom, top));
    } else if (o.y < 0.0 || o.y > Wind.y) discard;
    float a = dot(ray.xz, ray.xz);
    float b = dot(o.xz, ray.xz);
    float c = dot(o.xz, o.xz) - Vortex.w * Vortex.w;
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
    float jitter = Wind.z < 0.0 ? .5 : fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(.06711056,.00583715))));
    float stride = (last - first) / 36.0;
    for (int i = 0; i < 36; i++) {
        vec3 here = o + ray * (first + (float(i) + jitter) * stride);
        vec4 air = vortex(here);
        float alpha = 1.0 - exp(-air.a * stride);
        total += vec4(air.rgb, 1.0) * alpha * (1.0 - total.a);
        if (total.a > .992) break;
    }
    fragColor = vec4(total.rgb * Wind.w, total.a);
}
