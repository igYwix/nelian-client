#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

// Nelian Motion Blur: the previous (already blurred) frame laid over the new one, ColorModulator.a = strength.
void main() {
    fragColor = vec4(texture(InSampler, texCoord).rgb, ColorModulator.a);
}
