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
    for (int i = 0; i < 4; i++) {
        float f = float(i);
        float y = 0.68 + 0.08 * f + 0.05 * sin(p.x * (7.0 - f) + t * (0.5 + 0.25 * f) + f * 1.7);
        a += smoothstep(y - 0.004, y + 0.004, p.y) * 0.09;
        a += exp(-abs(p.y - y) * 90.0) * 0.08;
    }
    fragColor = vec4(mix(base, col.rgb, clamp(a, 0.0, 0.45)), col.a);
}
