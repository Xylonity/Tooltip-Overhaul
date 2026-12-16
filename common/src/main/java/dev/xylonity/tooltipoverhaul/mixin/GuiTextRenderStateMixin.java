package dev.xylonity.tooltipoverhaul.mixin;

import dev.xylonity.tooltipoverhaul.client.render.gui.ColorModulator;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GuiTextRenderState.class})
public class GuiTextRenderStateMixin {
    @Shadow
    @Final
    @Mutable
    private int color;
    @Shadow
    @Final
    @Mutable
    private int backgroundColor;

    @Inject(
        method = {"<init>"},
        at = {@At("RETURN")}
    )
    private void tooltipoverhaul$modulate(CallbackInfo ci) {
        if (ColorModulator.active()) {
            this.color = ColorModulator.apply(this.color);
            this.backgroundColor = ColorModulator.apply(this.backgroundColor);
        }
    }
}
