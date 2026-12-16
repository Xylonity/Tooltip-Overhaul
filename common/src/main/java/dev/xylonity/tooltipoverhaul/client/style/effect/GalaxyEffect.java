package dev.xylonity.tooltipoverhaul.client.style.effect;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.EffectLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectCanvas;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectClip;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectParameter;
import dev.xylonity.tooltipoverhaul.client.style.effect.internal.EffectRuntime;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec2;

public class GalaxyEffect implements EffectLayer {
    private static final int CORE_COLOR = -15070674;
    private static final int NEBULA_INNER = -582344576;
    private static final int NEBULA_OUTER = -2011557824;
    private static final int SPIRAL_COLOR = -1150664544;
    private static final int STAR_COLOR = -35;
    private static final int DUST_COLOR = -1433771840;
    private static final int SEGMENTS = 96;
    private static final int STAR_COUNT = 80;
    private static final int DUST_COUNT = 120;
    private static final float[][] STARS = new float[80][4];
    private static final float[][] DUST_PARTICLES = new float[120][4];

    @Override
    public void render(TooltipContext context, Vec2 position) {
        EffectClip clip = new EffectClip(context, position);
        int positionX = clip.hasExtension() ? clip.left() : (int)position.x;
        int positionY = clip.hasExtension() ? clip.top() : (int)position.y;
        int tooltipWidth = clip.hasExtension() ? clip.width() : (int)context.getTooltipSize().x;
        int tooltipHeight = clip.hasExtension() ? clip.height() : (int)context.getTooltipSize().y;
        long now = System.currentTimeMillis();
        float time = (float)(EffectRuntime.seconds(context) / 12.0);
        float centerX = positionX + tooltipWidth * 0.5F;
        float centerY = positionY + tooltipHeight * 0.5F;
        float maxRadius = (float)Math.hypot(tooltipWidth, tooltipHeight) * 0.6F;
        context.push(() -> {
            this.renderNebula(clip, context.getGraphics(), centerX, centerY, maxRadius, time);
            this.renderParticles(clip, context.getGraphics(), centerX, centerY, maxRadius, time);
            this.renderSpirals(clip, context.getGraphics(), centerX, centerY, maxRadius, time);
            this.renderStars(clip, context.getGraphics(), centerX, centerY, maxRadius, time);
            this.renderCore2(clip, context.getGraphics(), centerX, centerY, maxRadius, time);
        });
    }

    private void renderNebula(EffectClip clip, GuiGraphicsExtractor graphics, float centerX, float centerY, float maxRadius, float time) {
        float pulse = 0.95F + 0.05F * (float)Math.sin(time * Math.PI * 2.0);
        float[] radii = new float[]{maxRadius * 0.85F * pulse, maxRadius * 0.55F * pulse, maxRadius * 0.25F * pulse};
        int[] colors = new int[]{EffectRuntime.color(0, -2011557824), EffectRuntime.color(0, -582344576), EffectRuntime.color(0, -15070674)};

        for (int layer = 0; layer < 3; layer++) {
            GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLE_FAN, GuiMesh.Blend.ADDITIVE);
            float radius = radii[layer];
            int color = colors[layer];
            int alpha = layer == 0 ? 120 : (layer == 1 ? 180 : 220);
            bufferBuilder.addVertex(centerX, centerY, 0.0F)
                .setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), EffectRuntime.alpha(alpha));

            for (int i = 0; i <= 96; i++) {
                float along = i / 96.0F;
                float angle = along * (float) Math.PI * 2.0F;
                float noise = 0.15F * (float)Math.sin(angle * 3.0F + time * Math.PI * 1.5) * (float)Math.cos(angle * 5.0F - time * Math.PI * 2.0);
                float localRadius = radius * (1.0F + noise);
                float x = centerX + (float)Math.cos(angle) * localRadius;
                float y = centerY + (float)Math.sin(angle) * localRadius;
                bufferBuilder.addVertex(x, y, 0.0F).setColor(ColorUtils.red(color), ColorUtils.green(color), ColorUtils.blue(color), 0);
            }

            clip.draw(bufferBuilder);
        }
    }

    private void renderParticles(EffectClip clip, GuiGraphicsExtractor graphics, float centerX, float centerY, float maxRadius, float time) {
        GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLES, GuiMesh.Blend.ADDITIVE);
        EffectCanvas canvas = new EffectCanvas(bufferBuilder, centerX - maxRadius, centerY - maxRadius, maxRadius * 2.0F, maxRadius * 2.0F, time * 12.0, 1.0F);

        for (int index = 0; index < Math.round(120.0F * EffectRuntime.density()); index++) {
            float[] dust = DUST_PARTICLES[index % DUST_PARTICLES.length];
            float angle = dust[0] + index / DUST_PARTICLES.length * 2.399963F + time * dust[3] * (float) (Math.PI * 2);
            float radius = maxRadius * dust[1] * (0.8F + 0.2F * EffectCanvas.sin(time * Math.PI * 4.0 + dust[0]));
            float x = centerX + EffectCanvas.cos(angle) * radius;
            float y = centerY + EffectCanvas.sin(angle) * radius;
            float twinkle = 0.35F + 0.65F * EffectCanvas.bell(EffectCanvas.cycle(time * 1.5 + dust[0]));
            canvas.glow(x, y, dust[2] * 1.4F, EffectRuntime.color(1, -1433771840), twinkle * (1.0F - dust[1] * 0.3F) * 0.6F);
        }

        clip.draw(bufferBuilder);
    }

    private void renderSpirals(EffectClip clip, GuiGraphicsExtractor graphics, float centerX, float centerY, float maxRadius, float time) {
        GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLES, GuiMesh.Blend.ADDITIVE);
        EffectCanvas canvas = new EffectCanvas(bufferBuilder, centerX - maxRadius, centerY - maxRadius, maxRadius * 2.0F, maxRadius * 2.0F, time * 12.0, 1.0F);
        int arms = (int)EffectCanvas.parameter(EffectParameter.ARM_COUNT);

        for (int arm = 0; arm < arms; arm++) {
            float offset = (float)(arm * Math.PI * 2.0 / arms);
            canvas.ribbon(
                112,
                along -> {
                    float radius = maxRadius * (0.2F + along * 0.7F);
                    float angle = offset + along * (float) Math.PI * 3.0F * EffectCanvas.parameter(EffectParameter.TWIST) - time * (float) Math.PI * 0.5F;
                    angle += 0.08F * EffectCanvas.sin(along * Math.PI * 5.0 + time * Math.PI * 3.0);
                    float thickness = maxRadius
                        * 0.05F
                        * (1.0F - along * 0.6F)
                        * (0.7F + 0.3F * EffectCanvas.sin(along * Math.PI * 3.0 + time * Math.PI * 4.0));
                    float brightness = 0.5F + 0.5F * EffectCanvas.sin(along * Math.PI * 4.0 + time * Math.PI * 5.0);
                    float fade = (float)Math.pow(1.0F - along, 1.2) * EffectCanvas.smooth(along / 0.07F);
                    return new EffectCanvas.Knot(
                        centerX + EffectCanvas.cos(angle) * radius,
                        centerY + EffectCanvas.sin(angle) * radius,
                        thickness * 1.5F,
                        EffectRuntime.color(1, -1150664544),
                        fade * brightness
                    );
                }
            );
        }

        clip.draw(bufferBuilder);
    }

    private void renderStars(EffectClip clip, GuiGraphicsExtractor graphics, float centerX, float centerY, float maxRadius, float time) {
        GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLES, GuiMesh.Blend.ADDITIVE);
        EffectCanvas canvas = new EffectCanvas(bufferBuilder, centerX - maxRadius, centerY - maxRadius, maxRadius * 2.0F, maxRadius * 2.0F, time * 12.0, 1.0F);

        for (int i = 0; i < Math.round(STARS.length * EffectRuntime.density()); i++) {
            float[] star = STARS[i % STARS.length];
            float angle = star[0] + i / STARS.length * 2.399963F + time * star[3] * (float) (Math.PI * 2);
            float radius = maxRadius * star[1];
            float x = centerX + EffectCanvas.cos(angle) * radius;
            float y = centerY + EffectCanvas.sin(angle) * radius;
            float twinkle = 1.0F
                - EffectCanvas.parameter(EffectParameter.TWINKLE_DEPTH) * 0.45F
                + 0.45F
                    * EffectCanvas.parameter(EffectParameter.TWINKLE_DEPTH)
                    * EffectCanvas.sin((time * 5.0F * EffectCanvas.parameter(EffectParameter.TWINKLE_SPEED) + star[0] * 10.0F) * Math.PI);
            float size = star[2] * (0.85F + twinkle * 0.15F);
            float alpha = (0.25F + twinkle * 0.6F) * (1.0F - star[1] * 0.2F);
            int color = EffectCanvas.mix(EffectRuntime.color(2, -35), -2699014, EffectCanvas.seed(i, 21) * 0.65F);
            if (i % 3 == 0) {
                int points = 4 + i % 4;
                canvas.star(x, y, size * (i % 9 == 0 ? 2.7F : 1.7F), points, 0.24F + i % 2 * 0.1F, star[0] + time * 0.2F, color, alpha * 0.85F);
            } else {
                canvas.glow(x, y, size * 1.35F, color, alpha * 0.65F);
            }
        }

        clip.draw(bufferBuilder);
    }

    private void renderCore2(EffectClip clip, GuiGraphicsExtractor graphics, float centerX, float centerY, float maxRadius, float time) {
        float pulse = 0.92F + 0.08F * (float)Math.sin(time * Math.PI * 3.0);
        float coreRadius = maxRadius * 0.12F * pulse;
        GuiMesh bufferBuilder = GuiMesh.begin(graphics, PrimitiveTopology.TRIANGLES, GuiMesh.Blend.ADDITIVE);
        EffectCanvas canvas = new EffectCanvas(bufferBuilder, centerX - maxRadius, centerY - maxRadius, maxRadius * 2.0F, maxRadius * 2.0F, time * 12.0, 1.0F);
        canvas.glow(centerX, centerY, coreRadius * 1.9F, EffectRuntime.color(0, -15070674), 0.85F);
        clip.draw(bufferBuilder);
    }

    static {
        Random random = new Random(31415L);

        for (int i = 0; i < 80; i++) {
            float angle = random.nextFloat() * (float) Math.PI * 2.0F;
            float distance = (float)Math.pow(random.nextFloat(), 0.6F);
            STARS[i][0] = angle;
            STARS[i][1] = distance;
            STARS[i][2] = 0.5F + random.nextFloat() * 1.5F;
            STARS[i][3] = 0.3F + random.nextFloat() * 0.7F;
        }

        for (int i = 0; i < 120; i++) {
            float angle = random.nextFloat() * (float) Math.PI * 2.0F;
            float distance = random.nextFloat();
            DUST_PARTICLES[i][0] = angle;
            DUST_PARTICLES[i][1] = distance;
            DUST_PARTICLES[i][2] = 0.5F + random.nextFloat();
            DUST_PARTICLES[i][3] = 0.4F + random.nextFloat() * 0.8F;
        }
    }
}
