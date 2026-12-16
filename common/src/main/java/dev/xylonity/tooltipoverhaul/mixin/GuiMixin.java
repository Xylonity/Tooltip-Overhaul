package dev.xylonity.tooltipoverhaul.mixin;

import dev.xylonity.tooltipoverhaul.client.render.PinnedTooltipState;
import dev.xylonity.tooltipoverhaul.client.style.preview.renderer.PreviewEntityCache;
import dev.xylonity.tooltipoverhaul.client.util.TooltipScrollState;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Screen switching moved from Minecraft to Gui in 26.3
 */
@Mixin(Gui.class)
public abstract class GuiMixin {

    @Inject(method = "setScreen", at = @At("HEAD"))
    private void tooltipoverhaul$onSetScreen(Screen screen, CallbackInfo ci) {
        PinnedTooltipState.screenChanged(screen);
        TooltipScrollState.reset();
        PreviewEntityCache.clear();
    }

}
