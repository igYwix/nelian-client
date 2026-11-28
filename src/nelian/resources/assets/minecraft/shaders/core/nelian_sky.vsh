#version 330

// Nelian Time Changer sky in the world: a cube around the camera, like the 1.8.9 sky.vsh.
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
out vec3 v_dir;

void main() {
    v_dir = Position;
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
