#version 150
uniform sampler2D Sampler0;
uniform sampler2D SceneDepth;
uniform sampler2D Surface;
uniform vec4 WeatherBounds; // fixed surface map radius, base above minimum Y, fallback ground, step budget
uniform vec4 Wind;       // deck, billow and trail sampling angles, vapour strength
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

mat2 rotation(float angle) {
    float c = cos(angle), s = sin(angle);
    return mat2(c, s, -s, c);
}

// Intersect the whole cylinder before sampling. A quadratic distribution keeps detail near
// the eye but continues all the way to the far wall, even when viewed from above or outside.
float mist(vec3 origin, vec3 dir, float limit) {
    if (Wind.w < 0.001) return 0.0;
    float radius = CloudCenter.w;
    float a = max(1e-8, dot(dir.xz, dir.xz));
    float b = dot(origin.xz, dir.xz);
    float disc = b*b - a*(dot(origin.xz,origin.xz) - radius*radius);
    if (disc <= 0.0) return 0.0;
    float start = max(0.0, (-b-sqrt(disc))/a);
    float end = min(limit, (-b+sqrt(disc))/a);
    float dy = abs(dir.y) < 0.00001 ? 0.00001 : dir.y;
    vec2 cap = (vec2(-WeatherBounds.y, 0.0) - origin.y) / dy;
    start = max(start, min(cap.x,cap.y));
    end = min(end, max(cap.x,cap.y));
    if (end <= start) return 0.0;
    float mass = 0.0;
    float jitter = fract(52.982 * fract(dot(gl_FragCoord.xy, vec2(0.06711056,0.00583715))));
    // Two co-rotating layers. The larger billows lag behind the finer wind trails.
    mat2 slow = rotation(Wind.y);
    mat2 fast = rotation(Wind.z);
    float scale = (end-start) / (WeatherBounds.w * WeatherBounds.w);
    for (int i = 0; i < 32; ++i) {
        float k = float(i);
        if (k >= WeatherBounds.w) break;
        float stepLen = (2.0*k+1.0) * scale;
        float t = start + k*k*scale + stepLen * jitter;
        vec3 p = origin + t * dir;
        ivec2 column = ivec2(floor(p.xz + WeatherBounds.x + 0.5));
        vec2 encoded = texelFetch(Surface, column, 0).rg;
        float h = dot(encoded, vec2(255.0, 65280.0));
        float ground = h < 0.5 ? WeatherBounds.z : h - 1.0 - WeatherBounds.y;
        float y = p.y - ground;
        if (y < 0.0) continue;
        float r = length(p.xz);
        float rim = smoothstep(0.0, 4.0, radius - r);
        // Bend the noise into trailing spirals in world space, independent of the growing rim.
        vec2 q = rotation(-1.15 * log(1.0 + r * 0.06)) * p.xz;
        vec2 broad = slow * q;
        vec3 billow = vec3(broad.x, p.y, broad.y) * vec3(0.008, 0.026, 0.015);
        float swell = field(billow);
        vec2 detail = fast * q;
        vec3 trail = vec3(detail.x, p.y + 3.0*swell, detail.y + 5.0*swell);
        float fine = field(trail * vec3(0.024,0.11,0.05));
        float plume = smoothstep(0.38,0.75, swell * 0.64 + fine * 0.36);
        float spray = 1.0 - smoothstep(0.2, 1.6 + 5.0 * swell, y);
        float density = (0.035 + plume) * (0.015 + 0.12 * spray);
        // As samples get farther apart, integrate the mean haze instead of aliasing fine wisps.
        density = mix(density, 0.005 + 0.024 * spray, smoothstep(3.0, 14.0, stepLen));
        mass += density * rim * stepLen * smoothstep(0.0,1.5,t) / (1.0 + 0.019 * t);
    }
    return 0.44 * Wind.w * (1.0 - exp(-mass));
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
    mat2 rot = rotation(Wind.x);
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
    float vapor = mist(origin, dir, limit);
    fragColor = mix(deck(origin, dir, limit), vec4(0.69, 0.79, 0.81, 1.0), vapor);
}
