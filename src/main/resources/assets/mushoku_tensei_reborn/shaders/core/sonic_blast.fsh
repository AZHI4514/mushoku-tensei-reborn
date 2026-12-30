#version 150

uniform sampler2D SceneDepth;
uniform sampler2D SceneColor;
uniform sampler2D Cover;
uniform vec4 Base;   // front in camera-relative world coordinates, radius
uniform vec4 Axis;   // aim, local first person
uniform vec3 Right;
uniform vec4 Motion; // ticks, opacity, palm, composite
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
in vec2 uv;
in vec4 nearPoint;
in vec4 farPoint;
out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * vec3(.1031, .1030, .0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}
float mist(vec3 p) {
    vec3 k = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec2 layer = mix(mix(vec2(hash(k), hash(k+vec3(0,0,1))),
                         vec2(hash(k+vec3(1,0,0)), hash(k+vec3(1,0,1))), f.x),
                     mix(vec2(hash(k+vec3(0,1,0)), hash(k+vec3(0,1,1))),
                         vec2(hash(k+vec3(1,1,0)), hash(k+1.0)), f.x), f.y);
    return mix(layer.x, layer.y, f.z);
}

void main() {
    if (Motion.w > .5) {
        fragColor = texture(SceneColor, uv);
        return;
    }
    bool palm = Motion.z > .5;
    vec3 start = nearPoint.xyz / nearPoint.w;
    vec3 ray = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    vec4 hit = mix(nearPoint, farPoint, texture(SceneDepth, uv).r);
    float limit = length(hit.xyz / hit.w - start) / Base.w;
    mat3 basis = mat3(Right, cross(Right, Axis.xyz), Axis.xyz);
    vec3 origin = ((start - Base.xyz) / Base.w) * basis;
    vec3 dir = ray * basis;
    float time = Motion.x;
    float light = 0.0, haze = 0.0;
    vec2 bend = vec2(0.0);
    // Analytic ellipsoid intersections. One leading compression and two
    // smaller rolls trail it. The hand winds the same layers around a core.
    for (int i = 0; i < 3; i++) {
        float n = float(i);
        float r = palm ? 1.0 - n * .25 : 1.0 - n * .16;
        float depth = palm ? r : .26 - .035 * n;
        vec3 scale = vec3(r, r, depth);
        vec3 o = (origin + vec3(0., 0., palm ? 0. : depth + .41 * n)) / scale;
        vec3 v = dir / scale;
        float speed = length(v);
        v /= speed;
        float b = -dot(o, v);
        vec3 closest = o + v * b;
        float disc = 1.0 - dot(closest, closest);
        if (disc <= 0.) continue;
        float chord = sqrt(disc);
        float t = (b - chord) / speed;
        if (t <= 0.) t = (b + chord) / speed;
        if (t <= 0. || t > limit) continue;
        vec3 p = o + v * (t * speed);
        float visible = smoothstep(0., .04, limit - t);
        if (!palm) visible *= smoothstep(.16, .84, texture(Cover, .5 + p.xy * .48).r);
        if (visible <= .001) continue;
        vec3 cloud = p * 3.8 + vec3(.04 * time, -.062 * time, n * 5.7 - .14 * time);
        float grain = .67 * mist(cloud) + .33 * mist(2.9 * cloud);
        float angle = atan(p.y, p.x + .00001);
        float curl = angle * 3. + p.z * 6. + 4. * grain - time * (palm ? .16 : .34);
        float ribbon = pow(.5 + .5 * cos(curl), 10.);
        // Orbital Laser rod.wgsl, shockwave shell: strongest displacement
        // at a tangent, with a softer second lobe towards the centre.
        float edge = exp(-chord / (.03 + .12 / max(Base.w, 1.0)));
        float shoulder = exp(-chord / .25);
        float roll = exp(-abs(chord - (.30 + .29 * (grain - .5))) * 12.);
        float layer = visible * (1.0 - .28 * n);
        vec3 normal = basis * normalize(p / scale);
        vec2 radial = (ProjMat * ModelViewMat * vec4(normal, 0.)).xy;
        bend += normalize(radial + vec2(.00001)) * (.016 * edge + .003 * shoulder + .005 * roll)
                * layer * (palm ? .36 : 1.);
        if (palm) {
            light += layer * (.58 * edge + ribbon * (.32 + grain) + .12 * shoulder);
            haze += layer * (.07 + .14 * grain + (i == 2 ? .55 * chord : 0.));
        } else {
            // The rim rolls back into successive wisps. Seen from the side the
            // denser scalloped underside reads as a broad wall of compressed air.
            float froth = smoothstep(.31, .71, grain + .12 * sin(curl));
            float crest = exp(-abs(chord - .50 + .24 * (grain - .5)) * 6.);
            light += layer * (1.8 * edge + .88 * roll + .56 * ribbon * (1. - chord) + .45 * shoulder
                            + crest * (.22 + .42 * froth));
            haze += layer * (.22 + .90 * froth) * (1. - .76 * chord);
        }
    }
    float alpha = 1. - exp(-1.6 * (light + haze));
    if (alpha < .005) discard;
    float strength = Motion.y;
    if (!palm && Axis.w > .5) strength *= .32 + .68 * smoothstep(.02, .13, length(uv - .5));
    vec3 background = texture(SceneColor, clamp(uv - strength * bend, vec2(.001), vec2(.999))).rgb;
    vec3 tint = mix(vec3(.62, .84, .91), vec3(.98, 1., 1.), smoothstep(.0, .63, light + .57 * haze));
    vec3 color = mix(background, tint, min(.97, .22 + .6 * light + .43 * haze));
    fragColor = vec4(color, alpha * strength);
}
