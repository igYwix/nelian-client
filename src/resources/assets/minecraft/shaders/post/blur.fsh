#version 120

uniform sampler2D DiffuseSampler;
uniform vec2 BlurDir;
uniform float Radius;

varying vec2 texCoord;
varying vec2 oneTexel;

void main() {
    vec4 blurred = vec4(0.0);
    float totalStrength = 0.0;
    float progRadius = floor(Radius);

    for (float r = -progRadius; r <= progRadius; r += 1.0) {
        vec4 sample = texture2D(DiffuseSampler, texCoord + oneTexel * r * BlurDir);
        float strength = 1.0 - abs(r / progRadius);
        totalStrength += strength;
        blurred += sample * strength;
    }

    gl_FragColor = vec4(blurred.rgb / totalStrength, 1.0);
}