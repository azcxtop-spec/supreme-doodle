#version 150
in vec2 uv;
in vec4 col;
uniform float GameTime;
uniform vec4 ColorModulator; // rgb = kolor motywu, a = zaokraglenie / 100
out vec4 fragColor;
// odleglosc od zaokraglonego prostokata 800x520
float box(vec2 p) {
    vec2 q = abs(p) - vec2(400.0, 260.0) + ColorModulator.a * 100.0;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - ColorModulator.a * 100.0;
}
float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}
void main() {
    if (box(uv) > 0.0) discard;
    vec2 p = uv / vec2(800.0, 520.0) + 0.5;
    float t = GameTime * 1200.0;
    vec3 base = ColorModulator.rgb;
    vec2 r = vec2(1.0, 1.732);
    vec2 g = uv / 34.0;
    vec2 a = mod(g, r) - r * 0.5;
    vec2 b = mod(g - r * 0.5, r) - r * 0.5;
    vec2 h = dot(a, a) < dot(b, b) ? a : b;
    vec2 id = floor((g - h) * 2.0 + 0.5);
    vec2 k = abs(h);
    float edge = smoothstep(0.44, 0.49, max(k.x, dot(k, vec2(0.5, 0.866))));
    float pulse = pow(0.5 + 0.5 * sin(t * 1.2 + hash(id) * 6.28), 6.0);
    float ring = exp(-abs(length(uv) - mod(t * 90.0, 640.0)) / 40.0);
    float light = edge * (0.12 + 0.45 * ring) + (1.0 - edge) * pulse * 0.16;
    fragColor = vec4(mix(base, col.rgb, light), col.a);
}
