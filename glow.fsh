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
    float d = box(uv);
    if (d <= 0.0) discard;
    float pulse = 0.85 + 0.15 * sin(GameTime * 2400.0);
    float edge = clamp(1.0 - d / 40.0, 0.0, 1.0);
    fragColor = vec4(col.rgb, col.a * edge * edge * 0.45 * pulse);
}
