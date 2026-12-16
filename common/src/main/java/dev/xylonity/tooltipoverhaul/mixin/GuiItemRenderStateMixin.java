package dev.xylonity.tooltipoverhaul.mixin;

import dev.xylonity.tooltipoverhaul.client.render.gui.ColorModulator;
import dev.xylonity.tooltipoverhaul.client.render.gui.ModulatedItem;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiItemRenderState.class})
public class GuiItemRenderStateMixin implements ModulatedItem {
    @Unique
    private int tooltipoverhaul$color = -1;

    @Inject(
        method = {"<init>"},
        at = {@At("RETURN")}
    )
    private void tooltipoverhaul$captureModulation(CallbackInfo ci) {
        this.tooltipoverhaul$color = ColorModulator.applyPremultiplied(-1);
    }

    @Override
    public int tooltipoverhaul$color() {
        return this.tooltipoverhaul$color;
    }
}
