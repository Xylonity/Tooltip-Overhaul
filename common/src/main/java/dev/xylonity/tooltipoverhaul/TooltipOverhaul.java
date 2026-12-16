package dev.xylonity.tooltipoverhaul;

import dev.xylonity.tooltipoverhaul.platform.TooltipPlatform;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ServiceLoader;

public class TooltipOverhaul {

    public static final String MOD_ID = "tooltipoverhaul";
    public static final Logger LOGGER = LoggerFactory.getLogger("Tooltip Overhaul");

    public static final TooltipPlatform PLATFORM = ServiceLoader.load(TooltipPlatform.class).findFirst().orElseThrow();

    public static Identifier rawPathOf(String path) {
        return Identifier.tryParse(path);
    }

    public static Identifier pathOf(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

}