package dev.xylonity.tooltipoverhaul.client.event;

import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.render.PinnedTooltipState;
import dev.xylonity.tooltipoverhaul.client.render.TooltipAnimationState;
import dev.xylonity.tooltipoverhaul.registry.TooltipOverhaulKeyMappings;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterExtract;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.minecraft.client.KeyMapping.Category;

public class TooltipOverhaulClientEvents {
    public static void init() {
        Category.register(TooltipOverhaulKeyMappings.CATEGORY.id());
        KeyMappingHelper.registerKeyMapping(TooltipOverhaulKeyMappings.COMPARE_TOOLTIP);
        KeyMappingHelper.registerKeyMapping(TooltipOverhaulKeyMappings.OPEN_CONFIG);
        KeyMappingHelper.registerKeyMapping(TooltipOverhaulKeyMappings.PIN_TOOLTIP);
        ScreenEvents.AFTER_INIT
            .register(
                (AfterInit)(client, screen, scaledWidth, scaledHeight) -> ScreenEvents.afterExtract(screen)
                    .register((AfterExtract)(extractedScreen, graphics, mouseX, mouseY, tickDelta) -> {
                        TooltipAnimationState.tick(graphics);
                        PinnedTooltipState.render(graphics, mouseX, mouseY);
                    })
            );
        HudElementRegistry.addLast(TooltipOverhaul.pathOf("tooltip_clock"), (graphics, deltaTracker) -> TooltipAnimationState.hudTick());
    }
}
