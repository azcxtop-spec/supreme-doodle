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
void main() {
    if (box(uv) > 0.0) discard;
    vec2 p = uv / vec2(800.0, 520.0) + 0.5;
    float t = GameTime * 1200.0;
    vec3 base = ColorModulator.rgb;
    float a = 0.0;
    for (int i = 0; i < 3; i++) {
        float f = float(i);
        float size = 46.0 - 10.0 * f;
        vec2 g = (uv + vec2(t * (4.0 + 4.0 * f), t * (9.0 + 5.0 * f))) / size;
        vec2 cell = floor(g);
        float h = fract(sin(dot(cell, vec2(127.1, 311.7)) + f * 17.0) * 43758.5453);
        vec2 pos = 0.2 + 0.6 * vec2(fract(h * 13.0), fract(h * 37.0));
        float d = length(fract(g) - pos) * size;
        float blink = 0.65 + 0.35 * sin(t * (1.0 + h * 2.0) + h * 6.28);
        a += step(0.55, h) * exp(-d * d * 0.35) * blink * (0.5 + 0.25 * f);
    }
    vec3 sky = mix(base, col.rgb, 0.12 * p.y);
    fragColor = vec4(mix(sky, mix(col.rgb, vec3(1.0), 0.6), clamp(a, 0.0, 0.8)), col.a);
}
