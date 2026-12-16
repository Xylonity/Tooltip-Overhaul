package dev.xylonity.tooltipoverhaul.client.style.effect;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.EffectLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCanvas;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectClip;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectParameter;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectRuntime;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec2;

public class NebulaEffect implements EffectLayer {
    private static final int NEBULA_COLOR_1 = 1627054070;
    private static final int NEBULA_COLOR_2 = 1082836881;
    private static final int NEBULA_COLOR_3 = 1344950675;
    private static final int STAR_COLOR_CORE = -1;
    private static final int STAR_COLOR_GLOW = -2136290049;
    private static final int ENERGY_WAVE_COLOR = 1358932735;
    private static final int PARTICLE_COUNT = 10;
    private static final int SEGMENTS = 96;
    private static final float[][] PARTICLE_DATA = new float[10][5];

    @Override
    public void render(TooltipContext context, Vec2 position) {
        EffectClip clip = new EffectClip(context, position);
        int positionX = clip.hasExtension() ? clip.left() : (int)position.x;
        int positionY = clip.hasExtension() ? clip.top() : (int)position.y;
        int tooltipWidth = clip.hasExtension() ? clip.width() : (int)context.getTooltipSize().x;
        int tooltipHeight = clip.hasExtension() ? clip.height() : (int)context.getTooltipSize().y;
        long now = System.currentTimeMillis();
        float time = (float)(EffectRuntime.seconds(context) / 8.0);
        float centerX = positionX + tooltipWidth * 0.5F;
        float centerY = positionY + tooltipHeight * 0.5F;
        float maxRadius = (float)Math.hypot(tooltipWidth, tooltipHeight) * 0.85F * EffectCanvas.parameter(EffectParameter.ORBIT_RADIUS);
        context.push(() -> {
            context.translate(0.0F, 0.0F, context.getLayerDepth().getZ());
            this.renderNebulaLayers(clip, context.getGraphics(), centerX, centerY, maxRadius, tooltipWidth, tooltipHeight, time);
            this.renderSideWaves(clip, context.getGraphics(), centerX, centerY, maxRadius, time);
            this.renderParticles(clip, context.getGraphics(), positionX, positionY, tooltipWidth, tooltipHeight, centerX, centerY, maxRadius, time);
        });
    }

    private void renderNebulaLayers(
        EffectClip clip, GuiGraphicsExtractor graphics, float centerX, float centerY, float maxRadius, int width, int height, float time
    ) {
        float aspect = (float)height / Math.max(1, width);
        int[] colors = new int[]{EffectRuntime.color(0, 1627054070), EffectRuntime.color(1, 1082836881), EffectRuntime.color(2, 1344950675)};
        float[] ringOffsets = new float[]{0.6F, 0.75F, 0.92F};
        float[] ringThickness = new float[]{0.2F, 0.18F, 0.16F};
        float[] speeds = new float[]{0.5F, -0.35F, 0.22F};

        for (int layer = 0; layer < 3; layer++) {
            int color = colors[layer];
            float baseRadius = maxRadius * ringOffsets[layer];
            float thickness = maxRadius * ringThickness[layer];
            float halfTh = thickness * 0.5F;
            float phase = time * (float) (Math.PI * 2) * speeds[layer];
            GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLE_STRIP, GuiMesh.Blend.ADDITIVE);

            for (int i = 0; i <= 96; i++) {
                float along = i / 96.0F;
                float angle = along * (float) (Math.PI * 2) + phase;
                float cos = (float)Math.cos(angle);
                float sin = (float)Math.sin(angle);
                float swirl1 = 0.12F * (float)Math.sin(angle * 3.0F + phase * 2.1F + layer * 0.7F);
                float swirl2 = 0.07F * (float)Math.sin(angle * 7.0F - phase * 1.4F);
                float swirl = (swirl1 + swirl2) * maxRadius * EffectCanvas.parameter(EffectParameter.TWIST);
                float ringRadius = baseRadius + swirl;
                float inner = ringRadius - halfTh * 0.4F;
                float outer = ringRadius + halfTh * 0.4F;
                float sxInner = cos * inner;
                float syInner = sin * inner * aspect;
                float sxOuter = cos * outer;
                float syOuter = sin * outer * aspect;
                float ix = centerX + sxInner;
                float iy = centerY + syInner;
                float ox = centerX + sxOuter;
                float oy = centerY + syOuter;
                float vertical = (float)Math.max(0.0, (double)(sin * 0.8F + 0.2F));
                float band = 0.5F + 0.5F * (float)Math.sin(angle * 2.0F - phase * 1.3F + layer);
                float intensity = vertical * (0.4F + 0.6F * band);
                int innerA = AnimationUtils.clamp255((int)(ColorUtils.alpha(color) * intensity * 0.95F));
                int outerA = AnimationUtils.clamp255((int)(ColorUtils.alpha(color) * intensity * 0.7F));
                bufferBuilder.addVertex(ox, oy, 0.0F)
                    .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(outerA));
                bufferBuilder.addVertex(ix, iy, 0.0F)
                    .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(innerA));
            }

            clip.draw(bufferBuilder);
            GuiMesh second = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLE_STRIP, GuiMesh.Blend.ADDITIVE);

            for (int i = 0; i <= 96; i++) {
                float along = i / 96.0F;
                float angle = along * (float) (Math.PI * 2) + phase;
                float cos = (float)Math.cos(angle);
                float sin = (float)Math.sin(angle);
                float swirl1 = 0.12F * (float)Math.sin(angle * 3.0F + phase * 2.1F + layer * 0.7F);
                float swirl2 = 0.07F * (float)Math.sin(angle * 7.0F - phase * 1.4F);
                float swirl = (swirl1 + swirl2) * maxRadius * EffectCanvas.parameter(EffectParameter.TWIST);
                float ringRadius = baseRadius + swirl;
                float inner = ringRadius + halfTh * 0.4F;
                float outer = ringRadius + halfTh;
                float sxInner = cos * inner;
                float syInner = sin * inner * aspect;
                float sxOuter = cos * outer;
                float syOuter = sin * outer * aspect;
                float ix = centerX + sxInner;
                float iy = centerY + syInner;
                float ox = centerX + sxOuter;
                float oy = centerY + syOuter;
                float horizontalMask = (float)Math.pow(Math.abs(sin), 1.4F);
                float band = 0.5F + 0.5F * (float)Math.sin(angle * 2.0F - phase * 1.3F + layer);
                float intensity = horizontalMask * (0.35F + 0.65F * band);
                int innerA = AnimationUtils.clamp255((int)(ColorUtils.alpha(color) * intensity * 0.3F));
                int outerA = AnimationUtils.clamp255((int)(ColorUtils.alpha(color) * intensity * 0.04F));
                second.addVertex(ox, oy, 0.0F).setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(outerA));
                second.addVertex(ix, iy, 0.0F).setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(innerA));
            }

            clip.draw(second);
            GuiMesh third = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLE_STRIP, GuiMesh.Blend.ADDITIVE);

            for (int i = 0; i <= 96; i++) {
                float along = i / 96.0F;
                float angle = along * (float) (Math.PI * 2) + phase;
                float cos = (float)Math.cos(angle);
                float sin = (float)Math.sin(angle);
                float swirl1 = 0.12F * (float)Math.sin(angle * 3.0F + phase * 2.1F + layer * 0.7F);
                float swirl2 = 0.07F * (float)Math.sin(angle * 7.0F - phase * 1.4F);
                float swirl = (swirl1 + swirl2) * maxRadius * EffectCanvas.parameter(EffectParameter.TWIST);
                float ringRadius = baseRadius + swirl;
                float inner = ringRadius - halfTh;
                float outer = ringRadius - halfTh * 0.4F;
                float sxInner = cos * inner;
                float syInner = sin * inner * aspect;
                float sxOuter = cos * outer;
                float syOuter = sin * outer * aspect;
                float ix = centerX + sxInner;
                float iy = centerY + syInner;
                float ox = centerX + sxOuter;
                float oy = centerY + syOuter;
                float horizontalMask = (float)Math.pow(Math.abs(sin), 1.4F);
                float band = 0.5F + 0.5F * (float)Math.sin(angle * 2.0F - phase * 1.3F + layer);
                float intensity = horizontalMask * (0.35F + 0.65F * band);
                int innerA = AnimationUtils.clamp255((int)(ColorUtils.alpha(color) * intensity * 0.04F));
                int outerA = AnimationUtils.clamp255((int)(ColorUtils.alpha(color) * intensity * 0.3F));
                third.addVertex(ox, oy, 0.0F).setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(outerA));
                third.addVertex(ix, iy, 0.0F).setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(innerA));
            }

            clip.draw(third);
        }
    }

    private void renderSideWaves(EffectClip clip, GuiGraphicsExtractor graphics, float centerX, float centerY, float maxRadius, float time) {
        for (int band = 0; band < 2; band++) {
            float bandOffset = band == 0 ? 0.0F : (float) Math.PI;
            float phase = time * (float) (Math.PI * 2) * (0.35F + band * 0.18F);
            float radius = maxRadius * (0.58F + band * 0.1F);
            float thickness = maxRadius * (0.06F + band * 0.02F);
            float arcSpan = (float) (Math.PI * 7.0 / 5.0);
            GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLE_STRIP, GuiMesh.Blend.ADDITIVE);

            for (int i = 0; i <= 96; i++) {
                float along = i / 96.0F;
                float local = (along - 0.5F) * (float) (Math.PI * 7.0 / 5.0);
                float angle = local + phase + bandOffset;
                float cos = (float)Math.cos(angle);
                float sin = (float)Math.sin(angle);
                float wobble = 0.08F * (float)Math.sin(along * 6.0F + time * (float) Math.PI * 4.0F + band * 1.7F);
                float baseRadius = radius + wobble * maxRadius * 0.18F;
                float inner = baseRadius - thickness * 0.5F;
                float outer = baseRadius + thickness * 0.5F;
                float ix = centerX + cos * inner;
                float iy = centerY + sin * inner;
                float ox = centerX + cos * outer;
                float oy = centerY + sin * outer;
                float arcMask = (float)Math.sin(along * Math.PI);
                float pulse = 0.6F + 0.4F * (float)Math.sin(time * (float) Math.PI * 2.0F * 3.0F + along * 5.0F + band * 1.3F);
                float alphaF = arcMask * pulse;
                int edgeAlpha = AnimationUtils.clamp255((int)(ColorUtils.alpha(EffectRuntime.color(0, 1358932735)) * alphaF * 0.4F));
                int coreAlpha = AnimationUtils.clamp255((int)(ColorUtils.alpha(EffectRuntime.color(0, 1358932735)) * alphaF * 0.9F));
                bufferBuilder.addVertex(ox, oy, 0.0F)
                    .setColor(
                        ColorUtils.red(EffectRuntime.color(0, 1358932735)),
                        ColorUtils.green(EffectRuntime.color(0, 1358932735)),
                        ColorUtils.blue(EffectRuntime.color(0, 1358932735)),
                        EffectRuntime.alpha(edgeAlpha)
                    );
                bufferBuilder.addVertex(ix, iy, 0.0F)
                    .setColor(
                        ColorUtils.red(EffectRuntime.color(0, 1358932735)),
                        ColorUtils.green(EffectRuntime.color(0, 1358932735)),
                        ColorUtils.blue(EffectRuntime.color(0, 1358932735)),
                        EffectRuntime.alpha(coreAlpha)
                    );
            }

            clip.draw(bufferBuilder);
        }
    }

    private void renderParticles(
        EffectClip clip, GuiGraphicsExtractor graphics, int x, int y, int width, int height, float centerX, float centerY, float maxRadius, float time
    ) {
        GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.QUADS, GuiMesh.Blend.ADDITIVE);
        float aspect = (float)height / Math.max(1, width);
        float ringRadius = maxRadius * 0.68F;
        float ringThickness = maxRadius * 0.06F;

        for (int i = 0; i < Math.round(10.0F * EffectRuntime.density()); i++) {
            float[] data = PARTICLE_DATA[i % PARTICLE_DATA.length];
            float seedAngle = (data[0] + i / PARTICLE_DATA.length * 0.618034F) * (float) (Math.PI * 2);
            float seedRadOffset = data[1] - 0.5F;
            float phase = data[2];
            float speed = data[3];
            float sizeSeed = data[4];
            float angle = seedAngle + time * (float) (Math.PI * 2) * speed;
            float arm = (float)Math.sin(angle * 3.0F + phase);
            float radius = ringRadius + seedRadOffset * ringThickness * 3.0F + arm * ringThickness * 0.7F;
            float cos = (float)Math.cos(angle);
            float sin = (float)Math.sin(angle);
            float px = centerX + cos * radius;
            float py = centerY + sin * radius * aspect;
            float twinkle = 0.35F + 0.65F * (float)Math.pow(Math.sin(time * (float) Math.PI * 2.0F * speed + phase) * 0.5 + 0.5, 2.0);
            float size = sizeSeed * (0.7F + twinkle * 0.9F);
            int alpha = AnimationUtils.clamp255((int)(255.0F * twinkle));
            int color = i % 3 == 0 ? EffectRuntime.color(0, -1) : EffectRuntime.color(2, -2136290049);
            float half = size * 0.5F;
            bufferBuilder.addVertex(px, py - half, 0.0F)
                .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(alpha));
            bufferBuilder.addVertex(px + half, py, 0.0F)
                .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(alpha));
            bufferBuilder.addVertex(px, py + half, 0.0F)
                .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(alpha));
            bufferBuilder.addVertex(px - half, py, 0.0F)
                .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(alpha));
        }

        clip.draw(bufferBuilder);
    }

    static {
        Random random = new Random(12345L);

        for (int i = 0; i < 10; i++) {
            PARTICLE_DATA[i][0] = random.nextFloat();
            PARTICLE_DATA[i][1] = random.nextFloat();
            PARTICLE_DATA[i][2] = random.nextFloat() * (float) (Math.PI * 2);
            PARTICLE_DATA[i][3] = 0.3F + random.nextFloat() * 0.7F;
            PARTICLE_DATA[i][4] = 0.5F + random.nextFloat() * 1.5F;
        }
    }
}
