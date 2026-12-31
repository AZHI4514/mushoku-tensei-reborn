#version 150
// Directional crests and foam cells adapted from ts_ripple, ts_web and ts_lace in
// orbital-laser mod/shaders/tsunami.wgsl. MIT notice in META-INF/licenses/orbital-laser.txt.
uniform vec4 Center;
uniform vec4 Motion;
uniform vec4 Impact;
in vec3 local;
in vec3 grid;
in float height;
out vec4 fragColor;

vec2 ripple(vec2 p, float t, float detail) {
    vec2 g = vec2(0.0);
    float a = 1.0, w = .11, angle = .7;
    for (int i = 0; i < 6; ++i) {
        vec2 d = vec2(cos(angle), sin(angle));
        float ph = dot(d,p)*w + t*sqrt(w*9.8)*1.6 + float(i)*1.9;
        float c = .5 + .5*sin(ph);
        g += d * (a*c*c*cos(ph));
        a *= .72*clamp(detail*6.0 - float(i), 0.0, 1.0);
        w *= 1.62;
        angle += 2.399;
    }
    return g;
}

float web(vec2 p) {
    vec2 base = floor(p), sub = p-base;
    float first = 9.0, second = 9.0;
    for (int y = -1; y <= 1; ++y) for (int x = -1; x <= 1; ++x) {
        vec2 cell = vec2(x, y);
        vec3 h = fract((base + cell).xyx * vec3(.1031,.1030,.0973));
        h += dot(h, h.yzx + 33.33);
        vec2 r = cell + fract((h.xx + h.yz)*h.zy) - sub;
        float d = dot(r,r);
        second = min(second,max(first,d));
        first = min(first,d);
    }
    return sqrt(second) - sqrt(first);
}

float lace(vec2 p, float cover, float px) {
    float big = web(p/13.0 + vec2(31.7,11.1));
    float small = web(p/4.3 + vec2(7.3,3.9));
    float f = max(1.0-smoothstep(0.0,1.5*px/13.0+.03,big-cover*.72+.03),
                  1.0-smoothstep(0.0,1.5*px/4.3+.05,small-cover*.95+.28));
    return mix(f,cover,smoothstep(1.2,3.5,px));
}

void main() {
    float t = Motion.x;
    vec3 n = normalize(local);
    vec3 view = normalize(-Center.xyz - Center.w*local);
    float apron = abs(grid.z);
    float arc = 5.49*grid.x;
    vec2 uv = vec2(arc, height*3.5 - 1.95*t - .65*apron);
    float px = max(length(dFdx(uv)), length(dFdy(uv)));
    vec2 slope = ripple(uv*vec2(38.0,16.0), t, 1.0-smoothstep(.012,.12,px));
    vec2 flow = uv + .155*slope + vec2(.065*sin(uv.y*4.0 + t*3.0), .09*sin(arc*7.0-t));
    float stream = .5 + .5*sin(14.0*flow.x + 1.35*flow.y + 2.7*sin(flow.x*3.1+t*1.5));
    float rim = 1.0-smoothstep(.0,.14,1.0-abs(grid.x));
    float lip = 1.0-smoothstep(.0,.22,1.0-grid.y);
    float root = (1.0-smoothstep(.0,.24,height))*(1.0-apron);
    float dist = distance(local,Impact.xyz);
    float wave = dist - 4.2*Impact.w;
    float flash = exp(-3.2*Impact.w)*(exp(-1.1*dist*dist) + .85*exp(-7.5*wave*wave));
    float churn = max(max(rim,root),lip*(1.0-.86*Motion.y));
    float foam = lace(flow*vec2(24.0,14.0), clamp(.09 + .52*churn + .24*stream*stream
            + .32*slope.y + .56*flash, .0, 1.0), px*20.0);
    float edge = pow(max(0.0,1.0-abs(dot(n,view))), 2.0);
    // The protective side stays translucent. From outside, backlit streams define the dome.
    float outside = smoothstep(-.03,.16,dot(n,view));
    float streak = smoothstep(.80,.99,stream) * (.5+.5*sin(8.0*flow.y+12.0*flow.x));
    float shine = smoothstep(.45,.87,slope.x*.8+slope.y+.24*stream);
    float bright = clamp(.31 + .34*n.y + .15*stream + .35*slope.y + .22*edge,0.0,1.0);
    vec3 water = mix(vec3(.025,.26,.59),vec3(.25,.86,1.0),bright);
    water = mix(water,vec3(.64,.96,1.0), clamp(.37*churn+.36*shine+.42*edge,0.0,1.0));
    float froth = clamp(foam*(.26+.69*churn+.38*shine)+.18*shine+flash,0.0,1.0);
    water = mix(water*mix(Motion.w,1.0,.28+.35*outside), vec3(.93,1.0,1.0), froth);
    water += vec3(.08,.16,.21) * streak * (1.0-churn);
    float alpha = .25+.16*outside+.14*stream+.21*edge+.25*churn+.35*froth+.44*flash;
    if (Center.w < .5) alpha += .22;
    alpha *= (1.0 - smoothstep(.10,1.0,apron)) * Motion.z;
    fragColor = vec4(water, clamp(alpha,0.0,.97));
}
