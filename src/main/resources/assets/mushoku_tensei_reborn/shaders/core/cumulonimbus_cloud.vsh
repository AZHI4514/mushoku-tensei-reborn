#version 150
in vec3 Position;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 uv;
out vec4 nearPoint;
out vec4 farPoint;

void main() {
    uv = Position.xy * 0.5 + 0.5;
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    mat4 world = inverse(ProjMat * ModelViewMat);
    nearPoint = world * vec4(Position.xy, -1.0, 1.0);
    farPoint = world * vec4(Position.xy, 1.0, 1.0);
}
