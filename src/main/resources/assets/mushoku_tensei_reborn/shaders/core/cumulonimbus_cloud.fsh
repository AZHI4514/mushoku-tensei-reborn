#version 150
uniform sampler2D Sampler0;
uniform sampler2D SceneDepth;
uniform vec4 CloudCenter; // base relative to camera, horizontal radius
uniform vec4 CloudShape;  // deck height, wall drop, coverage, step budget
uniform vec4 CloudMotion; // seconds since formation, seed, sky lighting
uniform vec4 Light0, Light1, Light2, Light3;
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

float glow(vec4 light, vec3 p) {
    vec3 d = light.xyz - p;
    return light.w * max(0.0, 1.0 - dot(d,d) / 560.0);
}

void main() {
    if (CloudMotion.w > 0.5) {
        vec4 integrated = texture(SceneDepth, uv);
        if (integrated.a < 0.004) discard;
        fragColor = vec4(integrated.rgb / integrated.a, integrated.a);
        return;
    }
    float radius = CloudCenter.w;
    if (radius < 0.05 || CloudShape.z < 0.001) discard;
    vec3 origin = nearPoint.xyz / nearPoint.w - CloudCenter.xyz;
    vec3 dir = normalize(farPoint.xyz * nearPoint.w - nearPoint.xyz * farPoint.w);
    vec3 inv = 1.0 / mix(dir, vec3(0.00001), lessThan(abs(dir), vec3(0.00001)));
    vec3 a = (vec3(-radius, -CloudShape.y - 3.0, -radius) - origin) * inv;
    vec3 b = (vec3( radius,  CloudShape.x + 2.0,  radius) - origin) * inv;
    vec3 lo = min(a,b), hi = max(a,b);
    float start = max(0.0, max(max(lo.x,lo.y),lo.z));
    float end = min(min(hi.x,hi.y),hi.z);
    if (end <= start) discard;
    float depth = texture(SceneDepth, uv).r;
    vec4 hit = mix(nearPoint, farPoint, depth);
    end = min(end, length(hit.xyz / hit.w - nearPoint.xyz / nearPoint.w));
    if (end <= start) discard;

    float stepSize = max(0.40, (end-start) / CloudShape.w);
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056,0.00583715))));
    float t = start + jitter * stepSize;
    float time = CloudMotion.x;
    float turn = time * 0.041;
    mat2 rot = mat2(cos(turn), sin(turn), -sin(turn), cos(turn));
    float trans = 1.0;
    vec3 light = vec3(0.0);
    for (int i=0; i<48; ++i, t+=stepSize) {
        if (t >= end || trans < 0.015) break;
        vec3 p = origin + dir * t;
        float r = length(p.xz) / radius;
        if (r > 1.0) continue;
        float core = exp(-r*r*10.5);
        vec3 q = p;
        q.xz = rot * p.xz;
        q.xz += vec2(q.z, -q.x) * (0.48 * core + p.y * 0.012);
        float broad = field(q * 0.012 + vec3(time * 0.002, -time * 0.0028, 0.0));
        float detail = field(q * 0.037 + vec3(0.2, -0.008, 0.33) + time * vec3(-0.005, -0.003, 0.003));
        float n = (broad-0.5)*1.2 + (detail-0.5)*0.72;
        float bottom = -CloudShape.y * core + 3.5*r*r - n*6.0;
        float top = CloudShape.x * (0.86 - 0.28*r*r + n*0.35);
        float h = (p.y-bottom) / max(0.1,top-bottom);
        float rim = 0.91 + n*0.23 - 0.36*(h-0.62)*(h-0.62);
        float envelope = min(min(h, 1.0-h), (rim-r)*1.8);
        float density = smoothstep(-0.065, 0.19, envelope + n*0.16) * (1.0 - smoothstep(0.86, 1.0, r));
        if (density < 0.001) continue;
        float absorb = 1.0 - exp(-density * stepSize * (0.22 + 0.24*broad) * CloudShape.z);
        float sun = clamp(0.025 + 0.76*h + 0.21*n + 0.09*r, 0.0, 1.0);
        vec3 tint = mix(vec3(0.122,0.165,0.165), vec3(0.604,0.647,0.639), sun) * CloudMotion.z;
        tint += vec3(0.39,0.36,0.55) * min(1.35, glow(Light0,p)+glow(Light1,p)+glow(Light2,p)+glow(Light3,p));
        light += trans * absorb * tint;
        trans *= 1.0 - absorb;
    }
    if (trans > 0.998) discard;
    fragColor = vec4(light, 1.0-trans);
}
