#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

// Nelian HUD backdrop: one dual-Kawase step (centre + four diagonal taps). ModelOffset.xy = tap
// distance in source UV. Alpha is written as 1 so the result can be drawn as an opaque texture.
void main() {
    vec2 o = ModelOffset.xy;
    vec3 c = texture(InSampler, texCoord).rgb * 4.0;
    c += texture(InSampler, texCoord + vec2(-o.x, -o.y)).rgb;
    c += texture(InSampler, texCoord + vec2( o.x, -o.y)).rgb;
    c += texture(InSampler, texCoord + vec2(-o.x,  o.y)).rgb;
    c += texture(InSampler, texCoord + vec2( o.x,  o.y)).rgb;
    fragColor = vec4(c / 8.0, 1.0);
}
