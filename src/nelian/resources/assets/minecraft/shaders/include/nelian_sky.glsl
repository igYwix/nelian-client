// Nelian Time Changer "Advanced" skies: settings block shared by the world sky and the GUI preview.
layout(std140) uniform NelianSky {
    vec4 NelianSunDirTime;   // xyz sun direction, w animation time
    vec4 NelianZenith;
    vec4 NelianHorizon;
    vec4 NelianSunColor;
    vec4 NelianAccent;
    vec4 NelianParams;       // xyz the sky's three sliders (0..1), w style
    vec4 NelianPreview;      // x aspect (preview only)
};
