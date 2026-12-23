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

vec4 smoke(vec2 p) {
    float t = FieldTime * 0.32;
    vec2 flow = swirl(p * vec2(0.034, 0.0391) / FieldFlow.x + vec2(0.0, t * 1.4) + PatternPhase.xy, t, FieldFlow.y);

    float body = 0.5 + 0.25 * sin(flow.x * 1.1 + flow.y * 0.4) + 0.25 * sin(flow.y * 1.3 - flow.x * 0.5 + 1.1);
    float density = smoothValue((body - 0.2) / 0.8) * (0.3 + 0.7 * smoothValue(p.y / CanvasSize.y));

    vec3 color = mixColor(mixColor(Palette1, Palette0, density * 1.7), Palette2, (density - 0.55) * 1.3);
    return vec4(color, density * 0.52);
}

vec4 undersea(vec2 p) {
    float t = FieldTime * 0.16;
    float down = p.y / CanvasSize.y;
    float opened = entrance(1.4);
    vec2 ray = p - vec2(CanvasSize.x * 0.68, -max(CanvasSize.y, 60.0) * 0.55);
    float angle = ray.x / ray.y * 3.1 / FieldFlow.x;

    // Divided into two layers
    float shafts = fieldNoise(vec2(angle * 2.2 + t, t * 0.8 + 3.0) + PatternPhase.xy) * fieldNoise(vec2(angle * 4.7 - t * 1.4, t + 20.0)) * 2.2;
    float side = bell((p.x / CanvasSize.x - 0.68) / 0.42), light = smoothValue((shafts - 0.3) / 0.9) * side * exp(-down * 1.7);

    // Surface
    float ripple = sin(p.x * 0.11 / FieldFlow.x + sin(p.x * 0.047 + t * 5.0) * 2.0 - t * 4.0) * 1.1 + sin(p.x * 0.23 + t * 7.0) * 0.5;
    float surface = exp(-max(p.y - 1.5 - ripple, 0.0) / 2.6) * (0.35 + 0.65 * side);

    vec3 color = mixColor(mixColor(Palette1, Palette0, light * 1.8 + surface), Palette2, light * 0.7 + surface * 0.5 - 0.1);
    return vec4(color, (light * 0.5 + surface * 0.34 + 0.12 * exp(-down * 2.4)) * opened);
}

vec4 shade(vec2 p) {
    if (FieldKind == 5) {
        return smoke(p);
    }

    return undersea(p);
}

void main() {
    if (FieldKind < 5) {
        fragColor = vertexColor * ColorModulator;
        return;
    }

    vec2 p = fieldPosition;
    vec4 color = shade(p);

    float inset = min(min(p.x, CanvasSize.x - p.x), min(p.y, CanvasSize.y - p.y));
    float alpha = clamp(color.a, 0.0, 1.0) * (1.0 - (1.0 - InteriorVisibility) * smoothValue(inset / 10.0)) * FieldControls.w;
    if (alpha < 0.002) {
        discard;
    }

    // Less than one color step of noise, which hides the banding on such dark gradients
    // From xordev's dithering algorithm https://blog.demofox.org/2022/01/01/interleaved-gradient-noise-a-different-kind-of-low-discrepancy-sequence/
    float dither = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    fragColor = vec4(color.rgb / 255.0 + dither / (255.0 * max(alpha, 0.02)), alpha) * ColorModulator;
}