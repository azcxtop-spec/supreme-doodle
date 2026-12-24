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
    vec2 q = uv / 120.0;
    float v = sin(q.x + t * 0.6) + sin(q.y * 1.3 - t * 0.5)
            + sin((q.x + q.y) * 0.7 + t * 0.4) + sin(length(q) * 1.6 - t * 0.8);
    float a = 0.5 + 0.5 * sin(v * 1.6);
    vec3 other = clamp(col.rgb * vec3(1.6, 0.45, 0.9), 0.0, 1.0);
    vec3 tint = mix(col.rgb, other, 0.5 + 0.5 * sin(v + t * 0.2));
    fragColor = vec4(mix(base, tint, a * 0.34), col.a);
}
