package dev.xylonity.tooltipoverhaul.client.style.effect;

import dev.xylonity.tooltipoverhaul.client.style.effect.internal.AmbientEffect;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCanvas;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectField;

import static dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCanvas.*;
import static dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectParameter.*;

public class SmokeEffect extends AmbientEffect {

    @Override
    protected EffectField field() {
        return EffectField.SMOKE;
    }

    @Override
    protected boolean clipToTooltip() {
        return true;
    }

    @Override
    protected float interiorVisibility() {
        return 0.8f;
    }

    @Override
    protected void draw(EffectCanvas canvas) {
        final int smoke = color(0, 0xFF8878B4);
        final int shade = color(1, 0xFF453A70);
        final int light = color(2, 0xFFD9CDF7);
        final float scale = 0.034f / parameter(SIZE);
        final float curl = parameter(TURBULENCE);
        final double time = canvas.time * 0.32;

        canvas.surface(3600, (x, y) -> {
            final Point flow = swirl(x * scale + patternPhase(80), y * scale * 1.15 + time * 1.4 + patternPhase(81), time, curl, 3);
            final float body = 0.5f + 0.25f * sin(flow.x() * 1.1 + flow.y() * 0.4) + 0.25f * sin(flow.y() * 1.3 - flow.x() * 0.5 + 1.1);
            final float rise = 0.3f + 0.7f * smooth(y / canvas.height);
            final float density = smooth((body - 0.2f) / 0.8f) * rise;
            return new Shade(mix(mix(shade, smoke, density * 1.7f), light, (density - 0.55f) * 1.3f), density * 0.52f);
        });

    }

}
