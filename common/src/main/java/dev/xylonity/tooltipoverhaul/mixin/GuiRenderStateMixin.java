package dev.xylonity.tooltipoverhaul.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.xylonity.tooltipoverhaul.client.render.gui.ColorModulator;
import dev.xylonity.tooltipoverhaul.client.render.gui.TooltipPipelines;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.TiledBlitRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({GuiRenderState.class})
public class GuiRenderStateMixin {
    @ModifyVariable(
        method = {"addGuiElement"},
        at = @At("HEAD"),
        argsOnly = true
    )
    private GuiElementRenderState tooltipoverhaul$modulateElement(GuiElementRenderState state) {
        if (!ColorModulator.active()) {
            return state;
        } else if (state instanceof ColoredRectangleRenderState rect) {
            return new ColoredRectangleRenderState(
                rect.pipeline(),
                rect.textureSetup(),
                rect.pose(),
                rect.x0(),
                rect.y0(),
                rect.x1(),
                rect.y1(),
                tooltipoverhaul$modulate(rect.pipeline(), rect.col1()),
                tooltipoverhaul$modulate(rect.pipeline(), rect.col2()),
                rect.scissorArea(),
                rect.bounds()
            );
        } else if (state instanceof BlitRenderState blit) {
            return new BlitRenderState(
                blit.pipeline(),
                blit.textureSetup(),
                blit.pose(),
                blit.x0(),
                blit.y0(),
                blit.x1(),
                blit.y1(),
                blit.u0(),
                blit.u1(),
                blit.v0(),
                blit.v1(),
                tooltipoverhaul$modulate(blit.pipeline(), blit.color()),
                blit.scissorArea(),
                blit.bounds()
            );
        } else {
            return (GuiElementRenderState)(state instanceof TiledBlitRenderState tiled
                ? new TiledBlitRenderState(
                    tiled.pipeline(),
                    tiled.textureSetup(),
                    tiled.pose(),
                    tiled.tileWidth(),
                    tiled.tileHeight(),
                    tiled.x0(),
                    tiled.y0(),
                    tiled.x1(),
                    tiled.y1(),
                    tiled.u0(),
                    tiled.u1(),
                    tiled.v0(),
                    tiled.v1(),
                    tooltipoverhaul$modulate(tiled.pipeline(), tiled.color()),
                    tiled.scissorArea(),
                    tiled.bounds()
                )
                : state);
        }
    }

    @Unique
    private static int tooltipoverhaul$modulate(RenderPipeline pipeline, int color) {
        return TooltipPipelines.isPremultiplied(pipeline) ? ColorModulator.applyPremultiplied(color) : ColorModulator.apply(color);
    }
}
