package dev.xylonity.tooltipoverhaul.registry;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.screen.config.TooltipOverhaulConfigScreen;
import dev.xylonity.tooltipoverhaul.client.util.GuiInput;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public class TooltipOverhaulKeyMappings {

    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(TooltipOverhaul.pathOf("binds"));

    public static final KeyMapping PIN_TOOLTIP = new KeyMapping(
            "tooltipoverhaul.binds.pin_tooltip", InputConstants.UNKNOWN.getValue(), CATEGORY);

    public static final KeyMapping COMPARE_TOOLTIP = new KeyMapping(
            "tooltipoverhaul.binds.compare_bind",
            InputConstants.KEY_LSHIFT,
            CATEGORY
    );

    public static final KeyMapping OPEN_CONFIG = new KeyMapping(
            "tooltipoverhaul.binds.open_config",
            InputConstants.UNKNOWN.getValue(),
            CATEGORY
    );

    public static boolean handleConfigShortcut(Minecraft client, int key, int scanCode) {
        if (client.gui.screen() != null || !OPEN_CONFIG.matches(GuiInput.key(key, scanCode, 0))) {
            return false;
        }

        client.gui.setScreen(new TooltipOverhaulConfigScreen(null, TooltipsConfig.class));

        return true;
    }

    public static boolean handleConfigMouseShortcut(Minecraft client, int button) {
        if (client.gui.screen() != null || !OPEN_CONFIG.matchesMouse(GuiInput.click(0, 0, button))) {
            return false;
        }

        client.gui.setScreen(new TooltipOverhaulConfigScreen(null, TooltipsConfig.class));

        return true;
    }

}
