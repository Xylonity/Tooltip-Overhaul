package dev.xylonity.tooltipoverhaul.client.style.effect;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.EffectLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectRuntime;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec2;

public class WhiteDustEffect implements EffectLayer {
    private static final int RUNE_COLOR = -570425345;
    private static final int PARTICLE_COLOR = -570425345;
    private static final int RUNE_COUNT = 8;
    private static final int PARTICLE_COUNT = 32;
    private static final float[][] RUNES = new float[8][4];
    private static final float[][] PARTICLES = new float[32][5];

    @Override
    public void render(TooltipContext context, Vec2 position) {
        int positionX = (int)position.x;
        int positionY = (int)position.y;
        int tooltipWidth = (int)context.getTooltipSize().x;
        int tooltipHeight = (int)context.getTooltipSize().y;
        long now = System.currentTimeMillis();
        float time = (float)(EffectRuntime.seconds(context) / 12.0);
        float centerX = positionX + tooltipWidth * 0.5F;
        float centerY = positionY + tooltipHeight * 0.5F;
        float radius = (float)Math.hypot(tooltipWidth, tooltipHeight) * 0.55F;
        context.push(() -> {
            this.renderDust(context.getGraphics(), centerX, centerY, radius, time);
            this.renderStars(context.getGraphics(), centerX, centerY, radius, time);
        });
    }

    private void renderDust(GuiGraphicsExtractor graphics, float centerX, float centerY, float radius, float tGlobal) {
        GuiMesh buf = GuiMesh.begin(graphics, PrimitiveTopology.QUADS, GuiMesh.Blend.ADDITIVE);

        for (int index = 0; index < Math.round(32.0F * EffectRuntime.density()); index++) {
            float[] particle = PARTICLES[index % PARTICLES.length];
            float angleSeed = particle[0] + index / PARTICLES.length * 0.618034F;
            float radialSeed = particle[1];
            float sizeSeed = particle[2];
            float speed = particle[3];
            float phase = particle[4];
            float angle = angleSeed * (float) Math.PI * 2.0F + tGlobal * speed * (float) Math.PI * 2.0F;
            float fadeRadius = 0.6F + 0.4F * (float)Math.sin(tGlobal * Math.PI * 2.4F + phase);
            float starRadius = radius * radialSeed * fadeRadius;
            float starX = centerX + (float)Math.cos(angle) * starRadius;
            float starY = centerY + (float)Math.sin(angle) * starRadius;
            float twinkleBase = (float)Math.sin((tGlobal * 6.0F + phase) * Math.PI);
            float twinkle = 0.35F + 0.65F * Math.abs(twinkleBase);
            float size = sizeSeed * (0.6F + 0.4F * twinkle);
            int alphaCenter = AnimationUtils.clamp255((int)(255.0F * twinkle));
            int alphaEdge = AnimationUtils.clamp255((int)(200.0F * twinkle));
            float half = size * 0.5F;
            buf.addVertex(starX, starY - half, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(2, -570425345)),
                    ColorUtils.green(EffectRuntime.color(2, -570425345)),
                    ColorUtils.blue(EffectRuntime.color(2, -570425345)),
                    EffectRuntime.alpha(alphaEdge)
                );
            buf.addVertex(starX + half, starY, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(2, -570425345)),
                    ColorUtils.green(EffectRuntime.color(2, -570425345)),
                    ColorUtils.blue(EffectRuntime.color(2, -570425345)),
                    EffectRuntime.alpha(alphaCenter)
                );
            buf.addVertex(starX, starY + half, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(2, -570425345)),
                    ColorUtils.green(EffectRuntime.color(2, -570425345)),
                    ColorUtils.blue(EffectRuntime.color(2, -570425345)),
                    EffectRuntime.alpha(alphaEdge)
                );
            buf.addVertex(starX - half, starY, 0.0F)
                .setColor(
                    ColorUtils.red(EffectRuntime.color(2, -570425345)),
                    ColorUtils.green(EffectRuntime.color(2, -570425345)),
                    ColorUtils.blue(EffectRuntime.color(2, -570425345)),
                    EffectRuntime.alpha(alphaCenter)
                );
        }

        buf.submit();
    }

    private void renderStars(GuiGraphicsExtractor graphics, float centerX, float centerY, float radius, float time) {
        for (int i = 0; i < Math.round(8.0F * EffectRuntime.density()); i++) {
            float[] rune = RUNES[i % RUNES.length];
            float angleSeed = rune[0] + i / RUNES.length * 0.618034F;
            float radial = rune[1];
            float orbitSpeed = rune[2];
            float phase = rune[3];
            float angle = angleSeed * (float) Math.PI * 2.0F + time * orbitSpeed * (float) Math.PI * 2.0F;
            float orbitRadius = radius * radial * (0.9F + 0.1F * (float)Math.sin(time * Math.PI * 3.5 + phase));
            float dustX = centerX + (float)Math.cos(angle) * orbitRadius;
            float dustY = centerY + (float)Math.sin(angle) * orbitRadius;
            float runeRotation = phase + time * (float) Math.PI * 1.7F;
            float glow = 0.65F + 0.35F * (float)Math.sin((time * 4.0F + phase) * Math.PI * 2.0);
            float size = 5.0F * (0.8F + 0.4F * glow);
            int type = i % 4 == 3 ? 3 : i % 3;
            this.star(graphics, dustX, dustY, size, runeRotation, glow, type);
        }
    }

    private void star(GuiGraphicsExtractor graphics, float centerX, float centerY, float size, float rotation, float glow, int type) {
        if (type == 3) {
            float glowSize = size * 1.6F;
            float coreSize = size * 0.9F;
            this.drawStar(graphics, centerX, centerY, glowSize, EffectRuntime.color(0, -570425345), 0.5F * glow);
            this.drawStar(graphics, centerX, centerY, coreSize, EffectRuntime.color(0, -570425345), glow);
        }
    }

    private void drawStar(GuiGraphicsExtractor graphics, float centerX, float centerY, float size, int color, float alphaMult) {
        GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLE_FAN, GuiMesh.Blend.ADDITIVE);
        int alpha = AnimationUtils.clamp255((int)(ColorUtils.alpha(color) * alphaMult));
        bufferBuilder.addVertex(centerX, centerY, 0.0F)
            .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(alpha));

        for (int i = 0; i <= 8; i++) {
            float angle = i / 8.0F * (float) Math.PI * 2.0F;
            float radius = size * (i % 2 == 0 ? 1.0F : 0.4F);
            float starX = centerX + (float)Math.cos(angle) * radius;
            float starY = centerY + (float)Math.sin(angle) * radius;
            int edgeAlpha = AnimationUtils.clamp255((int)(alpha * 0.2F));
            bufferBuilder.addVertex(starX, starY, 0.0F)
                .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(edgeAlpha));
        }

        bufferBuilder.submit();
    }

    static {
        Random random = new Random(33333L);

        for (int i = 0; i < 8; i++) {
            RUNES[i][0] = i / 8.0F;
            RUNES[i][1] = 0.55F + random.nextFloat() * 0.35F;
            RUNES[i][2] = 0.5F + random.nextFloat() * 0.7F;
            RUNES[i][3] = random.nextFloat() * (float) Math.PI * 2.0F;
        }

        for (int i = 0; i < 32; i++) {
            PARTICLES[i][0] = random.nextFloat();
            PARTICLES[i][1] = 0.45F + random.nextFloat() * 0.65F;
            PARTICLES[i][2] = 0.5F + random.nextFloat() * 1.5F;
            PARTICLES[i][3] = 0.4F + random.nextFloat() * 0.9F;
            PARTICLES[i][4] = random.nextFloat() * (float) Math.PI * 2.0F;
        }
    }
}
