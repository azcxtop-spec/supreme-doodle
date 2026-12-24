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
        float y = 0.3 + 0.22 * f + 0.09 * sin(p.x * (4.0 + f) + t * (0.6 + 0.2 * f) + f * 2.0);
        a += exp(-abs(p.y - y) * 11.0);
    }
    fragColor = vec4(mix(base, col.rgb, clamp(a * 0.2, 0.0, 0.35)), col.a);
}
