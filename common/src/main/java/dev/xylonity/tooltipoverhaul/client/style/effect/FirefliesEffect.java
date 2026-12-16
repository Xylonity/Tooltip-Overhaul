package dev.xylonity.tooltipoverhaul.client.style.effect;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.EffectLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCanvas;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectParameter;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectRuntime;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec2;

public class FirefliesEffect implements EffectLayer {
    private static final int CORE_COLOR = -3400;
    private static final int GLOW_COLOR = -2561942;
    private static final int FIREFLY_COUNT = 12;
    private static final float[][] FIREFLIES = new float[60][6];

    @Override
    public void render(TooltipContext context, Vec2 position) {
        int positionX = (int)position.x;
        int positionY = (int)position.y;
        int tooltipWidth = (int)context.getTooltipSize().x;
        int tooltipHeight = (int)context.getTooltipSize().y;
        long now = System.currentTimeMillis();
        float time = (float)(EffectRuntime.seconds(context) / 9.0);
        float centerX = positionX + tooltipWidth * 0.5F;
        float centerY = positionY + tooltipHeight * 0.5F;
        float radiusX = tooltipWidth * 0.5F + 14.0F;
        float radiusY = tooltipHeight * 0.5F + 10.0F;
        context.push(() -> {
            for (int i = 0; i < Math.round(12.0F * EffectRuntime.density()); i++) {
                float[] firefly = FIREFLIES[i];
                this.renderFirefly(context.getGraphics(), centerX, centerY, radiusX, radiusY, time, firefly);
            }
        });
    }

    private void renderFirefly(GuiGraphicsExtractor graphics, float centerX, float centerY, float radiusX, float radiusY, float time, float[] firefly) {
        float speedX = firefly[0];
        float speedY = firefly[1];
        float radialSeedX = firefly[2] * EffectCanvas.parameter(EffectParameter.ORBIT_RADIUS);
        float radialSeedY = firefly[3] * EffectCanvas.parameter(EffectParameter.ORBIT_RADIUS);
        float blinkSpeed = firefly[4] * EffectCanvas.parameter(EffectParameter.TWINKLE_SPEED);
        float phase = firefly[5];
        float x = centerX + (float)Math.cos(time * speedX * Math.PI * 14.0 + phase) * radiusX * radialSeedX;
        float y = centerY + (float)Math.sin(time * speedY * Math.PI * 10.0 + phase * 1.9F) * radiusY * radialSeedY;
        float blinkBase = (float)Math.sin(time * blinkSpeed * Math.PI * 22.0 + phase);
        float blink = 1.0F
            - EffectCanvas.parameter(EffectParameter.TWINKLE_DEPTH)
            + (blinkBase > 0.0F ? blinkBase * blinkBase * blinkBase : 0.0F) * EffectCanvas.parameter(EffectParameter.TWINKLE_DEPTH);
        if (!(blink < 0.03F)) {
            float glowRadius = 2.6F + 2.4F * blink;
            GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLES, GuiMesh.Blend.ADDITIVE);
            EffectCanvas canvas = new EffectCanvas(bufferBuilder, centerX - radiusX, centerY - radiusY, radiusX * 2.0F, radiusY * 2.0F, time * 9.0, 1.0F);
            canvas.glow(x, y, glowRadius * 1.45F, EffectRuntime.color(1, -2561942), blink * 0.5F);
            canvas.glow(x, y, glowRadius * 0.55F, EffectRuntime.color(2, -3400), blink * 0.35F);
            bufferBuilder.submit();
            float half = (0.8F + 0.5F * blink) * EffectCanvas.parameter(EffectParameter.SIZE);
            int coreAlpha = AnimationUtils.clamp255((int)(255.0F * blink));
            bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.QUADS, GuiMesh.Blend.ADDITIVE);
            bufferBuilder.addVertex(x, y - half, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(0, -3400)),
                    ColorUtils.green(EffectRuntime.color(0, -3400)),
                    ColorUtils.blue(EffectRuntime.color(0, -3400)),
                    EffectRuntime.alpha(coreAlpha)
                );
            bufferBuilder.addVertex(x + half, y, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(0, -3400)),
                    ColorUtils.green(EffectRuntime.color(0, -3400)),
                    ColorUtils.blue(EffectRuntime.color(0, -3400)),
                    EffectRuntime.alpha(coreAlpha)
                );
            bufferBuilder.addVertex(x, y + half, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(0, -3400)),
                    ColorUtils.green(EffectRuntime.color(0, -3400)),
                    ColorUtils.blue(EffectRuntime.color(0, -3400)),
                    EffectRuntime.alpha(coreAlpha)
                );
            bufferBuilder.addVertex(x - half, y, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(0, -3400)),
                    ColorUtils.green(EffectRuntime.color(0, -3400)),
                    ColorUtils.blue(EffectRuntime.color(0, -3400)),
                    EffectRuntime.alpha(coreAlpha)
                );
            bufferBuilder.submit();
        }
    }

    static {
        Random random = new Random(77777L);

        for (int i = 0; i < FIREFLIES.length; i++) {
            FIREFLIES[i][0] = 0.25F + random.nextFloat() * 0.55F;
            FIREFLIES[i][1] = 0.2F + random.nextFloat() * 0.5F;
            FIREFLIES[i][2] = 0.55F + random.nextFloat() * 0.55F;
            FIREFLIES[i][3] = 0.55F + random.nextFloat() * 0.55F;
            FIREFLIES[i][4] = 0.65F + random.nextFloat() * 0.9F;
            FIREFLIES[i][5] = random.nextFloat() * (float) Math.PI * 2.0F;
        }
    }
}
