#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 flow;
out vec3 normal;
out vec3 ray;
out float edge;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    flow = UV0;
    normal = 2.0 * Color.rgb - 1.0;
    ray = Position;
    edge = Color.a;
}
