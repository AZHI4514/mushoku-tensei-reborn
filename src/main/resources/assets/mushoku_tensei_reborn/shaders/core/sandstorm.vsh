#version 150
in vec3 Position;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 StormCenter;
uniform vec3 StormShape;
out vec2 uv;
out vec4 nearPoint;
out vec4 farPoint;

void main() {
    vec2 corner = Position.xy;
    // Only shade the projected bounds of each handful. Its density vanishes outside
    // a sphere, so a camera-aligned box encloses it at every pitch.
    if (StormShape.z > 1.0) {
        float r = StormCenter.w;
        vec4 center = ModelViewMat * vec4(StormCenter.xyz + vec3(0.0, r, 0.0), 1.0);
        if (center.z < -r) {
            vec4 front = ProjMat * (center + vec4(corner * r, r, 0.0));
            vec4 back = ProjMat * (center + vec4(corner * r, -r, 0.0));
            corner *= max(corner * front.xy / front.w, corner * back.xy / back.w);
        }
    }
    uv = corner * 0.5 + 0.5;
    gl_Position = vec4(corner, 0.0, 1.0);
    mat4 world = inverse(ProjMat * ModelViewMat);
    nearPoint = world * vec4(corner, -1.0, 1.0);
    farPoint = world * vec4(corner, 1.0, 1.0);
}
