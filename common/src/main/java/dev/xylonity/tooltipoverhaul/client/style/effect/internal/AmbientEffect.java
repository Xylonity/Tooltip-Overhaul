package dev.xylonity.tooltipoverhaul.client.style.effect.internal;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.xylonity.tooltipoverhaul.client.layer.impl.EffectLayer;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.gui.GuiMesh;
import net.minecraft.world.phys.Vec2;

public abstract class AmbientEffect implements EffectLayer {
    @Override
    public final void render(TooltipContext context, Vec2 position) {
        Vec2 size = context.getTooltipSize();
        if (size != null && !(size.x <= 0.0F) && !(size.y <= 0.0F)) {
            boolean clipped = this.clipToTooltip();
            EffectClip clip = clipped ? new EffectClip(context, position) : null;
            float left = position.x - 4.0F;
            float top = position.y - 3.0F;
            float width = size.x + 7.0F;
            float height = size.y + 6.0F;
            if (clipped) {
                left = clip.left();
                top = clip.top();
                width = clip.width();
                height = clip.height();
            }

            double time = EffectRuntime.seconds(context);
            boolean gpuField = this.field() != null && clip != null && EffectFieldRenderer.available();
            if (gpuField) {
                EffectFieldRenderer.draw(this.field(), context, clip, time, this.interiorVisibility());
            }

            if (this.hasMaterial()) {
                GuiMesh material = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.TRIANGLES, GuiMesh.Blend.TRANSLUCENT);
                this.drawMaterial(new EffectCanvas(material, left, top, width, height, time, 1.0F, clipped));
                submit(clip, material);
            }

            GuiMesh mesh = GuiMesh.begin(context.getGraphics(), PrimitiveTopology.TRIANGLES, GuiMesh.Blend.ADDITIVE);
            EffectCanvas canvas = new EffectCanvas(mesh, left, top, width, height, time, this.interiorVisibility(), clipped);
            if (gpuField) {
                this.drawAfterField(canvas);
            } else {
                this.draw(canvas);
            }

            submit(clip, mesh);
        }
    }

    private static void submit(EffectClip clip, GuiMesh mesh) {
        if (clip != null) {
            clip.draw(mesh);
        } else {
            mesh.submit();
        }
    }

    protected abstract void draw(EffectCanvas var1);

    protected EffectField field() {
        return null;
    }

    protected void drawAfterField(EffectCanvas canvas) {
    }

    protected boolean clipToTooltip() {
        return false;
    }

    protected boolean hasMaterial() {
        return false;
    }

    protected void drawMaterial(EffectCanvas canvas) {
    }

    protected float interiorVisibility() {
        return 0.18F;
    }
}
