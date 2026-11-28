#version 120

// assets/minecraft/nelian/shaders/sky.vsh
varying vec3 v_dir;

void main()
{
    v_dir = gl_Vertex.xyz;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
