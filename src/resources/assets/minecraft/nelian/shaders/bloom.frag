#version 120

uniform sampler2D u_diffuse_sampler;
uniform sampler2D u_other_sampler;
uniform vec2 u_texel_size;
uniform vec2 u_direction;
uniform float u_radius;
uniform float u_kernel[24];

void main() {
    vec2 uv = gl_TexCoord[0].st;
    if (u_direction.x == 0.0 && texture2D(u_other_sampler, uv).a > 0.0) discard;
    vec4 pixel_color = texture2D(u_diffuse_sampler, uv) * u_kernel[0];
    pixel_color.rgb *= pixel_color.a;
    for (int f = 1; f <= int(u_radius); ++f) {
        vec2 offset = u_texel_size * u_direction * float(f);
        vec4 left = texture2D(u_diffuse_sampler, uv - offset);
        vec4 right = texture2D(u_diffuse_sampler, uv + offset);
        left.rgb *= left.a;
        right.rgb *= right.a;
        pixel_color += (left + right) * u_kernel[f];
    }
    pixel_color.rgb /= max(pixel_color.a, 0.0001);
    gl_FragColor = pixel_color;
}
