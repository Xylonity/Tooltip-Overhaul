package dev.xylonity.tooltipoverhaul.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.xylonity.tooltipoverhaul.client.render.gui.ColorModulator;
import dev.xylonity.tooltipoverhaul.client.render.gui.ModulatedItem;
import dev.xylonity.tooltipoverhaul.client.render.gui.OffscreenRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiRenderer.class})
public class GuiRendererMixin {
    @Inject(
        method = {"prepare"},
        at = {@At("HEAD")}
    )
    private void tooltipoverhaul$renderOffscreen(CallbackInfo ci) {
        OffscreenRenderer.renderPending();
    }

    @Inject(
        method = {"render"},
        at = {@At("TAIL")}
    )
    private void tooltipoverhaul$endFrame(GpuBufferSlice fogBuffer, CallbackInfo ci) {
        OffscreenRenderer.endFrame();
        ColorModulator.reset();
    }

    @ModifyArg(
        method = {"submitBlitFromItemAtlas"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/state/gui/BlitRenderState;<init>(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/client/gui/render/TextureSetup;Lorg/joml/Matrix3x2f;IIIIFFFFILnet/minecraft/client/gui/navigation/ScreenRectangle;Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"
        ),
        index = 11
    )
    private int tooltipoverhaul$modulateItem(int color, @Local(argsOnly = true) GuiItemRenderState itemState) {
        int modulation = ((ModulatedItem)(Object)itemState).tooltipoverhaul$color();
        return modulation == -1 ? color : tooltipoverhaul$multiply(color, modulation);
    }

    @Unique
    private static int tooltipoverhaul$multiply(int a, int b) {
        int alpha = (a >>> 24 & 0xFF) * (b >>> 24 & 0xFF) / 255;
        int red = (a >>> 16 & 0xFF) * (b >>> 16 & 0xFF) / 255;
        int green = (a >>> 8 & 0xFF) * (b >>> 8 & 0xFF) / 255;
        int blue = (a & 0xFF) * (b & 0xFF) / 255;
        return alpha << 24 | red << 16 | green << 8 | blue;
    }
}
