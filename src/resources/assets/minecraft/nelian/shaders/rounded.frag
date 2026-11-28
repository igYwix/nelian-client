#version 120

uniform vec2 u_size;
uniform float u_radius;
uniform float u_stroke;
uniform vec4 u_color;
uniform vec4 u_edges;

void main(void) {
    vec2 tex_coord = gl_TexCoord[0].st;
    if ((tex_coord.x < 0.5 && tex_coord.y > 0.5 && u_edges.x == 0.0) ||
        (tex_coord.x > 0.5 && tex_coord.y > 0.5 && u_edges.y == 0.0) ||
        (tex_coord.x > 0.5 && tex_coord.y < 0.5 && u_edges.z == 0.0) ||
        (tex_coord.x < 0.5 && tex_coord.y < 0.5 && u_edges.w == 0.0)) {
        gl_FragColor = u_color;
    } else {
        float distance = length(max((abs(tex_coord - 0.5) + 0.5) * u_size - u_size + u_radius, 0.0)) - u_radius;
        float outerAlpha = smoothstep(1.0, 0.0, distance + 0.5);
        float innerAlpha = u_stroke <= 0.0 ? 0.0 : smoothstep(1.0, 0.0, distance + u_stroke + 0.5);
        gl_FragColor = vec4(u_color.rgb, u_color.a * (outerAlpha - innerAlpha));
    }
}
