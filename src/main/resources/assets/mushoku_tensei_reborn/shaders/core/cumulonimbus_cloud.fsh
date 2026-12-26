#version 150
uniform sampler2D Sampler0;
uniform sampler2D SceneDepth;
uniform vec4 Wind;
uniform vec4 CloudCenter; // base relative to camera, horizontal radius
uniform vec4 CloudShape;  // deck height, wall drop, coverage, step budget
uniform vec4 CloudMotion; // seconds since formation, seed, sky lighting
uniform vec2 Finale;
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
    vec3 a = (vec3(-radius, -CloudShape.y - 3.0, -radius) - origin) * inv;
    vec3 b = (vec3( radius,  CloudShape.x + 2.0,  radius) - origin) * inv;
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
        float rim = 0.91 + n*0.23 - 0.36*(h-0.62)*(h-0.62);
        float envelope = min(min(h, 1.0-h), (rim-r)*1.8);
        float density = smoothstep(-0.065, 0.19, envelope + n*0.16) * (1.0 - smoothstep(0.86, 1.0, r));
        if (density < 0.001) continue;
        float absorb = 1.0 - exp(-density * stepSize * (0.22 + 0.24*broad) * CloudShape.z);
        float sun = clamp(0.12 + 0.70*h - 0.30*n - 0.075*arms + 0.11*r - 0.08*core, 0.0, 1.0);
        vec3 tint = mix(vec3(0.09,0.12,0.17), vec3(0.64,0.69,0.74), sun) * CloudMotion.z;
        vec3 offset = p + vec3(0.0, CloudShape.y, 0.0);
        tint += vec3(0.39,0.36,0.55) * min(1.35, Finale.y * max(0.0, 1.0 - dot(offset, offset) / 1156.0));
        light += trans * absorb * tint;
        trans *= 1.0 - absorb;
    }
    return vec4(light, 1.0-trans);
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
    vec4 hit = mix(nearPoint, farPoint, texture(SceneDepth, uv).r);
    float limit = length(hit.xyz / hit.w - nearPos);
    fragColor = deck(origin, dir, limit);
}
