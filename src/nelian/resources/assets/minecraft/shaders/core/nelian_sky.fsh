#version 330

// Nelian Time Changer "Advanced" sky, port of the 1.8.9 assets/minecraft/nelian/shaders/sky.frag (GLSL 120).
// The body below is unchanged; the old uniforms come from the NelianSky block through these defines.
// style: 0 Vaporwave, 1 Nebula, 2 Aurora, 3 Dusk, 4 Storm, 5 Galaxy, 6 Clouds, 7 Eclipse, 8 Planet
#moj_import <minecraft:nelian_sky.glsl>

#define u_time NelianSunDirTime.w
#define u_sunDir NelianSunDirTime.xyz
#define u_zenith NelianZenith.rgb
#define u_horizon NelianHorizon.rgb
#define u_sun NelianSunColor.rgb
#define u_aurora NelianAccent.rgb
#define u_p NelianParams.xyz
#define u_style NelianParams.w

in vec3 v_dir;
out vec4 fragColor;

float hash21(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float hash31(vec3 p) { return fract(sin(dot(p, vec3(12.9898, 78.233, 45.164))) * 43758.5453); }

float noise(vec2 p)
{
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p)
{
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 5; i++)
    {
        v += a * noise(p);
        p = p * 2.03 + vec2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}

float starField(vec3 d, float density, float scale)
{
    vec3 p = d * scale;
    vec3 id = floor(p);
    vec3 f = fract(p) - 0.5;
    float h = hash31(id);
    float star = step(1.0 - 0.035 * density, h) * (1.0 - smoothstep(0.0, 0.35, length(f)));
    float twinkle = 0.65 + 0.35 * sin(u_time * 2.0 + h * 40.0);
    return star * twinkle * (0.5 + 0.5 * fract(h * 17.0));
}

// horizontal-plane projection used by every cloud layer
vec2 skyPlane(vec3 d, float lift)
{
    return d.xz / (max(d.y, 0.0) + lift);
}

void main()
{
    vec3 d = normalize(v_dir);
    vec3 sunDir = normalize(u_sunDir);
    float sunY = sunDir.y;
    float day = smoothstep(-0.15, 0.25, sunY);
    float up = clamp(d.y, 0.0, 1.0);
    float vis = smoothstep(-0.08, 0.04, d.y);
    int s = int(u_style + 0.5);

    float stars = u_p.z;          // most skies use the third slider for stars
    float sunScale = 1.0;
    float moonScale = 1.0;
    bool drawSun = true;

    if (s == 7) day *= 0.15 + 0.35 * (1.0 - u_p.y);   // eclipse: daylight is mostly gone
    if (s == 4) day *= 1.0 - 0.45 * u_p.x;             // storm: heavy clouds darken the day

    // --- base gradient (the palette darkens by itself at night)
    vec3 zen = mix(u_zenith * 0.18, u_zenith, day);
    vec3 hor = mix(u_horizon * 0.35, u_horizon, day);
    vec3 col = mix(hor, zen, pow(up, 0.55));
    col = mix(col, hor * 0.3, 1.0 - smoothstep(-0.25, 0.0, d.y));

    // --- sunrise / sunset glow on the sun's side of the horizon
    vec2 sh = sunDir.xz;
    float shl = length(sh);
    sh = shl > 0.001 ? sh / shl : vec2(1.0, 0.0);
    vec2 dh = d.xz;
    float dl = length(dh);
    dh = dl > 0.001 ? dh / dl : vec2(0.0, 0.0);
    float twilight = 1.0 - smoothstep(0.0, 0.4, abs(sunY));
    float side = pow(max(dot(dh, sh), 0.0), 3.0);
    float sunSideGlow = (s == 3) ? (0.4 + 1.2 * u_p.y) : 0.8;
    if (s != 7) col += u_sun * twilight * side * exp(-abs(d.y) * 5.0) * sunSideGlow;

    if (s == 0)
    {
        // Vaporwave: neon horizon line in the accent colour, striped retro sun
        float glowAmt = u_p.x;
        col += u_horizon * exp(-abs(d.y) * 12.0) * 0.55 * glowAmt * (0.4 + 0.6 * day);
        col += u_aurora * exp(-abs(d.y) * 60.0) * 0.9 * glowAmt;
    }
    else if (s == 1)
    {
        // Nebula: domain-warped gas clouds
        vec2 np = d.xz / (abs(d.y) + 0.45) * 1.3;
        float swirl = 0.4 + 2.4 * u_p.y;
        float warp = fbm(np * 1.7 - u_time * 0.02);
        float n = fbm(np + warp * swirl + u_time * 0.01);
        float lo = mix(0.65, 0.25, u_p.x);
        float mask = smoothstep(lo, lo + 0.45, n) * smoothstep(-0.05, 0.25, d.y);
        vec3 neb = mix(u_zenith * 1.8, u_aurora, n);
        col = mix(col, neb, mask * (0.9 - 0.55 * day));
        stars = min(stars * 1.8, 1.0);
    }
    else if (s == 2)
    {
        // Aurora: moving curtains, strong at night
        float h = max(d.y, 0.0);
        float height = 0.15 + 0.6 * u_p.y;
        vec2 uv = d.xz / (h + 0.35);
        float w = fbm(uv * 1.3 + vec2(u_time * 0.04, 0.0));
        float band = pow(1.0 - abs(sin(uv.y * 2.2 + w * 5.0 + u_time * 0.15)), 4.0);
        float fade = smoothstep(0.02, 0.3, d.y) * (1.0 - smoothstep(height, height + 0.45, d.y));
        float rays = 0.65 + 0.35 * noise(vec2(uv.x * 16.0, u_time * 0.3));
        vec3 tip = mix(u_aurora, vec3(u_aurora.z, u_aurora.x * 0.6, u_aurora.y), smoothstep(0.1, 0.6, d.y));
        col += tip * band * fade * rays * u_p.x * 2.5 * (1.0 - 0.75 * day);
    }
    else if (s == 3)
    {
        // Dusk: long horizontal cloud streaks lit by the sun
        vec2 cp = skyPlane(d, 0.3) * vec2(0.55, 1.9);
        float cl = fbm(cp + vec2(u_time * 0.012, 0.0));
        float lo = mix(0.75, 0.38, u_p.x);
        float m = smoothstep(lo, lo + 0.3, cl) * smoothstep(0.0, 0.2, d.y) * (1.0 - smoothstep(0.55, 0.95, d.y));
        vec3 lit = mix(u_aurora, u_sun, side * 0.6);
        col = mix(col, lit * (0.45 + 0.55 * day), m * 0.7);
    }
    else if (s == 4)
    {
        // Storm: low dark clouds, wind, lightning flashes inside them
        float wind = 0.01 + 0.12 * u_p.z;
        vec2 cp = skyPlane(d, 0.18) * 0.9 + vec2(u_time * wind, u_time * wind * 0.3);
        float n = fbm(cp + fbm(cp * 0.5) * 0.8);
        float lo = mix(0.7, 0.15, u_p.x);
        float m = smoothstep(lo, lo + 0.35, n) * smoothstep(-0.1, 0.12, d.y);
        vec3 cloud = u_aurora * (0.55 + 0.6 * n) * (0.35 + 0.65 * day);

        float slot = floor(u_time * 1.6);
        float strike = step(1.0 - 0.45 * u_p.y, hash21(vec2(slot, 3.1)));
        float flick = fract(u_time * 1.6);
        float flash = strike * exp(-flick * 9.0) * (0.6 + 0.4 * step(0.5, fract(flick * 9.0)));
        vec2 at = vec2(hash21(vec2(slot, 7.7)), hash21(vec2(slot, 1.3))) * 2.0 - 1.0;
        float near = exp(-length(d.xz - at * 0.8) * 2.2);
        cloud += u_sun * flash * near * (0.5 + n) * 1.6;
        col = mix(col * (1.0 - 0.4 * u_p.x), cloud, m);
        col += u_sun * flash * near * 0.15;
        stars *= 1.0 - u_p.x;
        sunScale = 1.0 - m;
        moonScale = 1.0 - m;
    }
    else if (s == 5)
    {
        // Galaxy: a milky way band across the sky with a dust lane and a bright core
        float tilt = (u_p.y - 0.5) * 2.6;
        vec3 n = normalize(vec3(sin(tilt), cos(tilt) * 0.35, cos(tilt)));
        float off = dot(d, n);
        vec3 t1 = normalize(cross(n, vec3(0.0, 1.0, 0.0001)));
        vec3 t2 = cross(n, t1);
        vec2 q = vec2(dot(d, t1), dot(d, t2));
        float along = atan(q.y, q.x);
        float body = exp(-off * off * 28.0);
        float detail = fbm(vec2(along * 3.0, off * 9.0) + u_time * 0.004);
        float dust = smoothstep(0.45, 0.75, fbm(vec2(along * 5.0, off * 22.0) + 4.0)) * exp(-off * off * 120.0);
        vec3 core = normalize(t1 + t2 * 0.2);
        float coreGlow = pow(max(dot(d, core), 0.0), 6.0);
        vec3 gal = mix(u_zenith * 2.0 + vec3(0.08), u_aurora, coreGlow + detail * 0.4);
        float amt = u_p.x * (body * (0.35 + 0.9 * detail) + coreGlow * body * 1.2) * (1.0 - dust * 0.8);
        col += gal * amt * (1.0 - 0.85 * day) * smoothstep(-0.05, 0.15, d.y);
        stars = min(1.0, stars * (1.0 + body * 1.6));
    }
    else if (s == 6)
    {
        // Clouds: soft daytime cumulus drifting with the wind, lit from the sun
        float wind = 0.005 + 0.08 * u_p.z;
        vec2 cp = skyPlane(d, 0.12) * 0.7 + vec2(u_time * wind, 0.0);
        float n = fbm(cp);
        float soft = 0.05 + 0.4 * u_p.y;
        float lo = mix(0.78, 0.32, u_p.x);
        float m = smoothstep(lo, lo + soft, n) * smoothstep(0.0, 0.15, d.y);
        float shade = fbm(cp + sh * 0.15);
        float lit = clamp(0.6 + (n - shade) * 4.0, 0.25, 1.15);
        vec3 cloud = u_aurora * lit * (0.25 + 0.75 * day);
        cloud = mix(cloud, u_sun * (0.4 + 0.6 * day), twilight * side * 0.6);
        col = mix(col, cloud, m * 0.95);
        stars *= 1.0 - m;
        sunScale = 1.0 - m * 0.85;
        moonScale = 1.0 - m * 0.8;
    }
    else if (s == 7)
    {
        // Eclipse: dark sky, black moon in front of the sun, streaky corona, 360 degree horizon glow
        drawSun = false;
        float sd = dot(d, sunDir);
        float ang = acos(clamp(sd, -1.0, 1.0));
        float r = 0.035;
        vec3 t1 = normalize(cross(sunDir, vec3(0.0, 1.0, 0.0001)));
        vec3 t2 = cross(sunDir, t1);
        float a = atan(dot(d, t2), dot(d, t1));
        float streaks = 0.6 + 0.4 * noise(vec2(a * 6.0, u_time * 0.1)) + 0.3 * noise(vec2(a * 23.0, 1.0));
        float size = 0.04 + 0.35 * u_p.x;
        float corona = exp(-max(ang - r, 0.0) / size * 3.0) * streaks;
        float ring = exp(-abs(ang - r) * 400.0);
        float disc = 1.0 - smoothstep(r - 0.0015, r, ang);
        col += u_sun * (corona * 1.3 + ring * 1.5) * vis;
        col = mix(col, vec3(0.0), disc * vis);
        col += u_aurora * exp(-abs(d.y) * 9.0) * 0.55 * (0.4 + 0.6 * u_p.y);
        stars = min(1.0, stars * (0.5 + u_p.y));
    }
    else if (s == 8)
    {
        // Planet: a large banded planet with a ring hanging in the sky
        vec3 pd = normalize(vec3(-0.55, 0.42, -0.72));
        float r = 0.08 + 0.32 * u_p.x;
        vec3 t1 = normalize(cross(pd, vec3(0.0, 1.0, 0.0001)));
        vec3 t2 = cross(t1, pd);
        float facing = dot(d, pd);
        vec2 q = vec2(dot(d, t1), dot(d, t2)) / max(facing, 0.001);
        float tilt = 0.08 + 0.55 * u_p.y;
        float ca = cos(0.35), sa = sin(0.35);
        vec2 rq = vec2(q.x * ca - q.y * sa, q.x * sa + q.y * ca);
        float e = length(vec2(rq.x, rq.y / tilt)) / r;
        float ringMask = smoothstep(1.35, 1.42, e) * (1.0 - smoothstep(2.15, 2.25, e));
        float ringBands = 0.55 + 0.45 * sin(e * 38.0) * sin(e * 11.0 + 1.0);
        vec3 ringCol = mix(u_aurora, u_sun, 0.35) * ringBands * (0.35 + 0.65 * day + 0.25);
        float dq = length(q);
        float inside = (1.0 - smoothstep(r * 0.985, r, dq)) * step(0.0, facing);

        // ring part behind the planet first
        float behind = step(0.0, rq.y);
        col = mix(col, ringCol, ringMask * behind * 0.85 * step(0.0, facing));
        if (inside > 0.0)
        {
            vec2 nq = q / r;
            vec3 nrm = normalize(t1 * nq.x + t2 * nq.y + pd * sqrt(max(0.0, 1.0 - dot(nq, nq))));
            vec3 light = normalize(sunDir + vec3(0.0, 0.0, 0.4));
            float lambert = clamp(dot(nrm, light) * 0.8 + 0.25, 0.08, 1.0);
            float lat = nq.y + 0.15 * fbm(nq * 3.0 + u_time * 0.01);
            float bands = 0.75 + 0.25 * sin(lat * 18.0) + 0.1 * noise(vec2(lat * 40.0, nq.x * 3.0));
            vec3 surf = u_aurora * bands * lambert;
            col = mix(col, surf, inside);
        }
        col = mix(col, ringCol, ringMask * (1.0 - behind) * 0.9 * step(0.0, facing));
        col += u_aurora * exp(-max(dq - r, 0.0) * 30.0) * 0.12 * step(0.0, facing) * (1.0 - inside);
        stars *= 1.0 - inside;
        sunScale = 1.0 - inside;
        moonScale = 1.0 - inside;
    }

    // --- stars
    if (stars > 0.01)
    {
        col += vec3(1.0) * starField(d, min(stars, 1.0), 70.0) * (1.0 - day) * smoothstep(-0.05, 0.1, d.y);
    }

    // --- sun
    if (drawSun)
    {
        float sd = dot(d, sunDir);
        float radius = s == 0 ? 0.9955 : 0.9985;
        float disc = smoothstep(radius, radius + 0.0006, sd);
        if (s == 0 && d.y < sunDir.y)
        {
            float stripes = 40.0 + 110.0 * u_p.y;
            disc *= step(0.45, fract((sunDir.y - d.y) * stripes)); // striped retro sun
        }
        float glow = pow(max(sd, 0.0), 18.0) * 0.55 + pow(max(sd, 0.0), 4.0) * 0.12;
        if (s == 3) glow *= 0.6 + u_p.y;
        col += u_sun * (disc * 1.4 + glow) * vis * clamp(sunScale, 0.0, 1.0);
    }

    // --- moon
    float md = dot(d, -sunDir);
    float moon = smoothstep(0.9989, 0.9995, md);
    col += vec3(0.82, 0.88, 1.0) * (moon * 1.1 + pow(max(md, 0.0), 40.0) * 0.18) * vis * (1.0 - day * 0.85) * moonScale;

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
