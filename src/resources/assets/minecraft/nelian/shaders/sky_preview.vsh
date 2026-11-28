#version 120

// assets/minecraft/nelian/shaders/sky_preview.vsh
// GUI'deki onizleme icin: ekran koordinatindan gokyuzu yonu uretir, sky.frag ile birlikte calisir.
varying vec3 v_dir;

uniform vec3 u_sunDir;
uniform float u_aspect;

void main()
{
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;

    vec2 p = gl_MultiTexCoord0.st * 2.0 - 1.0;   // x: -1..1, y: -1 (alt) .. 1 (ust)

    // kamera, gunesin bulundugu yone bakar (gun dogumu/batimi ufuk parlamasi hep gorunur)
    vec2 sh = u_sunDir.xz;
    float l = length(sh);
    vec2 fh = l > 0.001 ? sh / l : vec2(1.0, 0.0);

    float pitch = 0.45;
    vec3 forward = vec3(fh.x * cos(pitch), sin(pitch), fh.y * cos(pitch));
    vec3 right = normalize(cross(forward, vec3(0.0, 1.0, 0.0)));
    vec3 up = cross(right, forward);

    float tanHalf = 0.7;
    v_dir = normalize(forward + right * (p.x * u_aspect * tanHalf) + up * (p.y * tanHalf));
}
