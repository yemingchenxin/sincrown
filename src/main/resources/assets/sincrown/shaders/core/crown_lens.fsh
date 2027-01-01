#version 150
uniform sampler2D Scene;
uniform float Clock;
in vec2 local;
in vec4 tint;
out vec4 fragColor;
void main() {
    float profile = floor((local.x + 1.5) / 4.0);
    vec2 p = local - vec2(4.0 * profile, 0.0);
    float r = length(p);
    float band = 1.0 - smoothstep(0.0, 0.24, abs(r - 0.72));
    if (band < 0.001) discard;
    vec2 size = vec2(textureSize(Scene, 0));
    vec2 uv = gl_FragCoord.xy / size;
    float ripple = sin(28.0 * r - Clock * 14.0 + p.y * 3.0);
    vec2 dir = p / max(r, 0.01);
    vec2 offset = dir * band * (0.009 + 0.004 * ripple) * size.y / size;
    if (profile == 1.0) {
        float sector = floor(atan(p.y, p.x) * 1.4323945 + 0.5);
        vec2 face = vec2(cos(sector * 0.698132), sin(sector * 0.698132));
        offset = (face - dir) * 0.105 * band * size.y / size;
    } else if (profile == 2.0) {
        float heat = sin(34.0*p.y - 19.0*Clock + sin(13.0*p.x));
        offset = vec2(heat * 0.009, 0.006 * ripple) * band * size.y / size;
    } else if (profile == 3.0) {
        offset = (dir * 0.021 + vec2(-dir.y,dir.x) * 0.017) * band * size.y / size;
    }
    vec3 refracted = vec3(texture(Scene, uv + offset * 1.24).r,
                          texture(Scene, uv + offset).g,
                          texture(Scene, uv + offset * 0.76).b);
    fragColor = vec4(refracted + tint.rgb * 0.07 * band, tint.a * band);
}
