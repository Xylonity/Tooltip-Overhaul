package dev.xylonity.tooltipoverhaul.client.style.effect;

import dev.xylonity.tooltipoverhaul.client.style.effect.internal.AmbientEffect;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCanvas;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectField;

import static dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCanvas.*;
import static dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectParameter.*;

public class UnderseaEffect extends AmbientEffect {

    @Override
    protected EffectField field() {
        return EffectField.UNDERSEA;
    }

    @Override
    protected boolean clipToTooltip() {
        return true;
    }

    @Override
    protected float interiorVisibility() {
        return 0.85f;
    }

    @Override
    protected void draw(EffectCanvas canvas) {
        final int water = color(0, 0xFF34B4C8);
        final int deep = color(1, 0xFF135A8C);
        final int surface = color(2, 0xFFD8FFF4);
        final float size = parameter(SIZE);
        final float opened = canvas.subject.entrance(1.4f);
        final float source = Math.max(canvas.height, 60) * 0.55f;
        final double t = canvas.time * 0.16;

        canvas.surface(9000, (x, y) -> {
            final float down = y / canvas.height, angle = (x - canvas.width * 0.68f) / (y + source) * 3.1f / size, side = hill((x / canvas.width - 0.68f) / 0.42f);

            // Divided into two layers
            final float shafts = noise(angle * 2.2 + t + patternPhase(80), t * 0.8 + 3 + patternPhase(81)) * noise(angle * 4.7 - t * 1.4, t + 20) * 2.2f;
            final float light = smooth((shafts - 0.3f) / 0.9f) * side * (float) Math.exp(-down * 1.7f);

            // Surface
            final float ripple = sin(x * 0.11 / size + sin(x * 0.047 + t * 5) * 2 - t * 4) * 1.1f + sin(x * 0.23 + t * 7) * 0.5f;
            final float top = (float) Math.exp(-Math.max(0, y - 1.5f - ripple) / 2.6f) * (0.35f + 0.65f * side);
            return new Shade(mix(mix(deep, water, light * 1.8f + top), surface, light * 0.7f + top * 0.5f - 0.1f), (light * 0.5f + top * 0.34f + 0.12f * (float) Math.exp(-down * 2.4f)) * opened);
        });

    }

}
