#version 150

uniform vec4 ColorModulator;
uniform int FieldKind;
uniform float FieldTime;
uniform vec2 CanvasSize;
uniform vec4 FieldControls;
uniform vec2 FieldFlow;
uniform float HoverTime;
uniform float InteriorVisibility;
uniform int Variation;
uniform vec3 PatternPhase;
uniform vec3 Palette0;
uniform vec3 Palette1;
uniform vec3 Palette2;
in vec4 vertexColor;
in vec2 fieldPosition;
out vec4 fragColor;

float smoothValue(float value) {
    float t = clamp(value, 0.0, 1.0);
    return t * t * (3.0 - 2.0 * t);
}

// xorshift https://bashtage.github.io/ng-numpy-randomstate/doc/xorshift128.html
float seed(int index, int channel) {
    uint value = uint(index) * 0x1f123bb5u + uint(channel) * 0x5f356495u + uint(Variation) * 0x6c8e9cf5u;
    value = (value ^ (value >> 16u)) * 0x45d9f3bu;
    value = (value ^ (value >> 16u)) * 0x45d9f3bu;
    return float((value ^ (value >> 16u)) & 0x00ffffffu) / 16777216.0;
}

float fieldNoise(vec2 p) {
    ivec2 cell = ivec2(floor(p));
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(seed(cell.x, cell.y), seed(cell.x + 1, cell.y), f.x), mix(seed(cell.x, cell.y + 1), seed(cell.x + 1, cell.y + 1), f.x), f.y);
}

vec3 mixColor(vec3 a, vec3 b, float amount) {
    return mix(a, b, clamp(amount, 0.0, 1.0));
}

// Bends the thing as if it was being dragged by a liquid or smt
vec2 swirl(vec2 p, float time, float strength) {
    for (int i = 1; i <= 3; i++) {
        float n = float(i);
        p.x += 0.85 * strength / n * sin(n * 1.25 * p.y + time * 0.7 + n * 1.9);
        p.y += 0.7 * strength / n * sin(n * 1.15 * p.x - time * 0.5 + n * 2.7);
    }

    return p;
}

// progress of an entrance that takes these seconds and slower towards the end
float entrance(float seconds) {
    float left = 1.0 - min(1.0, HoverTime / seconds);
    return 1.0 - left * left * left;
}

float bell(float value) {
    return exp(-value * value);
}

void main() {
    fragColor = vertexColor * ColorModulator;
}
