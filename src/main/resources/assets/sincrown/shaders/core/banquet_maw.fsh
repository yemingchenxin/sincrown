#version 150

uniform sampler2D Sampler0;
uniform sampler2D NoiseSampler;
uniform float MawTime;
in vec2 skyUV;
in vec3 localRay;
out vec4 fragColor;

const float PI = 3.14159265359;
const float TAU = 6.28318530718;
// Dome-local frame: azimuth pi, elevation 38 degrees. Camera-right when looking west is -Z.
const vec3 AXIS = vec3(-0.7880108, 0.6156615, 0.0);
const vec3 UP = vec3(0.6156615, 0.7880108, 0.0);
vec4 nz(vec2 uv) {
    return textureLod(NoiseSampler, uv, 0.0);
}

vec3 corona(vec2 p, float r, float a, float beat, float px) {
    float phase = beat / TAU;
    float u = a / TAU;
    // A narrow white-hot crest surrounded by slower, much broader currents, never a transverse disk.
    float radius = 0.545 + 0.006 * sin(beat * 2.0 - 0.34);
    float d = r - radius;
    vec4 billow = nz(vec2(3.0 * u - phase + d * 1.3, 2.6 * d + 0.1 * sin(beat)));
    vec4 strands = nz(vec2(7.0 * u + phase + billow.r * 0.14, 5.4 * d - phase));
    float heat = 0.52 + 0.56 * billow.r + 0.26 * strands.g + 0.13 * sin(2.0 * a - beat);
    float flame = 0.28 + 0.55 * billow.g + 0.52 * strands.r;
    float edge = d + 0.003 * (billow.r - 0.5);
    float width = max(0.0065, px);
    float core = exp(-edge * edge / (width * width));
    float bloom = exp(-d * d / 0.00155);
    float plume = exp(-abs(d) / (0.066 + 0.034 * flame));
    vec3 glow = vec3(1.00, 0.95, 0.80) * core * heat * 1.23
              + vec3(1.00, 0.53, 0.16) * bloom * heat * 0.80
              + vec3(1.00, 0.36, 0.095) * plume * flame * 0.82
              + vec3(0.25, 0.045, 0.10) * exp(-abs(d) / 0.17) * billow.r;

    // Bend the panorama locally. Blend into the regular interpolated dome UVs outside the lens.
    float lens = 1.0 - smoothstep(0.43, 0.64, r);
    vec2 q = p * (1.0 - radius * radius * lens / (r * r));
    vec3 dir = normalize(AXIS + vec3(0.0, 0.0, -q.x) + q.y * UP);
    vec2 bent = vec2(atan(dir.z, dir.x) / TAU, acos(clamp(dir.y, -1.0, 1.0)) / PI);
    vec2 uv = mix(skyUV, fract(bent), 1.0 - smoothstep(0.64, 0.73, r));
    vec3 sky = textureLod(Sampler0, uv, 0.0).rgb;
    float fade = 1.0 - smoothstep(0.55, 0.76, r);
    return sky * (1.0 - 0.53 * fade) + glow * fade;
}

void main() {
    float facing = dot(localRay, AXIS);
    vec2 p = vec2(-localRay.z, dot(localRay, UP)) / max(facing, 0.01);
    float px = max(length(fwidth(p)) * 0.62, 0.00001);
    float r = length(p);
    if (facing <= 0.0 || r >= 0.76) {
        fragColor = textureLod(Sampler0, skyUV, 0.0);
        return;
    }
    float beat = MawTime * (TAU / 15.2);
    float a = r > 0.00001 ? atan(p.y, p.x) : 0.0;
    // The full jaw and throat share one relief; only the backlight lives on the dome.
    vec3 col = r < 0.32 ? vec3(0.0) : corona(p, r, a, beat, px);
    fragColor = vec4(col, 1.0);
}
