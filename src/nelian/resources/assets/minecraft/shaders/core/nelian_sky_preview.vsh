#version 330

// Nelian Time Changer settings preview, port of the 1.8.9 sky_preview.vsh: a full-screen triangle
// whose directions come from a camera looking towards the sun (sunrise/sunset glow always visible).
#moj_import <minecraft:nelian_sky.glsl>

out vec3 v_dir;

void main() {
    vec2 uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    vec2 p = uv * 2.0 - 1.0;
    gl_Position = vec4(p, 0.0, 1.0);

    vec2 sh = NelianSunDirTime.xz;
    float l = length(sh);
    vec2 fh = l > 0.001 ? sh / l : vec2(1.0, 0.0);
    float pitch = 0.45;
    vec3 forward = vec3(fh.x * cos(pitch), sin(pitch), fh.y * cos(pitch));
    vec3 right = normalize(cross(forward, vec3(0.0, 1.0, 0.0)));
    vec3 up = cross(right, forward);
    float tanHalf = 0.7;
    v_dir = normalize(forward + right * (p.x * NelianPreview.x * tanHalf) + up * (p.y * tanHalf));
}
