#version 120

// assets/minecraft/nelian/shaders/hand_wave.frag
uniform sampler2D u_mask;      // eli/esyayi cizdigimiz maske framebuffer'i
uniform vec3 u_color;          // kullanicinin sectigi renk
uniform float u_time;          // faz (hiza gore birikiyor)
uniform float u_intensity;     // 0..1
uniform float u_amplitude;     // 1 = normal, zipladikca / vurdukca artar
uniform float u_aspect;        // ekran en/boy

void main()
{
    vec2 uv = gl_TexCoord[0].st;
    vec2 p = vec2(uv.x * u_aspect, uv.y);

    // siluetin kenarini dalgalandiran kucuk sapma
    float wobble = 0.0022 * u_amplitude;
    vec2 offset = vec2(sin(p.y * 40.0 + u_time * 3.0), cos(p.x * 34.0 - u_time * 2.4)) * wobble;

    vec4 base = texture2D(u_mask, uv);
    vec4 warped = texture2D(u_mask, uv + offset);

    float coverage = max(base.a, warped.a * 0.85);
    if (coverage < 0.01) discard;

    // akan dalga bantlari
    float w1 = sin((p.x + p.y * 0.6) * 18.0 - u_time * 4.0);
    float w2 = sin((p.x * 0.7 - p.y) * 11.0 + u_time * 2.6);
    float wave = 0.5 + 0.25 * w1 + 0.25 * w2;

    // elin/esyanin kendi golgesini koru
    float lum = dot(base.rgb, vec3(0.299, 0.587, 0.114));
    float shade = mix(1.0, 0.55 + lum * 0.9, base.a);

    vec3 col = u_color * (0.65 + 0.7 * wave) * shade;
    col += u_color * pow(wave, 6.0) * 0.4;

    // silüetin disina tasan dalgalanan hale
    float halo = clamp(warped.a - base.a, 0.0, 1.0);
    float alpha = coverage * u_intensity * (0.35 + 0.65 * wave);
    alpha = max(alpha, halo * u_intensity * 0.9);

    gl_FragColor = vec4(min(col, vec3(1.0)), clamp(alpha, 0.0, 1.0));
}
