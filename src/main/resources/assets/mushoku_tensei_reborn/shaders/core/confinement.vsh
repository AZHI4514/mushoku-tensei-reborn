#version 150
in vec3 Position;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 SealCenter;
out vec3 local;
out vec2 uv;

void main() {
    local = Position / SealCenter.w;
    uv = UV0;
    gl_Position = ProjMat * ModelViewMat * vec4(Position + SealCenter.xyz, 1.0);
}
