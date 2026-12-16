package dev.xylonity.tooltipoverhaul.client.util;

import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.mixin.ClientTextTooltipAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves the display name of the mod that adds an item for the tooltip body or footer
 */
public final class ModNameUtils {

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    public static String getModName(ItemStack stack) {
        final String namespace = BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
        return CACHE.computeIfAbsent(namespace, vNamespace -> {
            if ("minecraft".equals(vNamespace)) {
                return "Minecraft";
            }

            return TooltipOverhaul.PLATFORM.getModDisplayName(vNamespace).orElseGet(() -> capitalize(vNamespace));
        });

    }

    /**
     * Returns a new list with the mod name appended as a blue italic last line (ignored if the component list already includes such line)
     */
    public static List<ClientTooltipComponent> appendModName(List<ClientTooltipComponent> components, ItemStack stack) {
        if (!TooltipsConfig.SHOW_MOD_NAME || stack.isEmpty()) {
            return components;
        }

        // The title is skipped, as items named after their own mod would otherwise count as already attributed
        final String name = getModName(stack);
        for (int i = 1; i < components.size(); i++) {
            if (name.equalsIgnoreCase(plainTextOf(components.get(i)).trim())) {
                return components;
            }

        }

        final List<ClientTooltipComponent> result = new ArrayList<>(components);
        result.add(ClientTooltipComponent.create(Component.literal(name).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC).getVisualOrderText()));

        return result;
    }

    static boolean hasTrailingModName(List<ClientTooltipComponent> components, ItemStack stack) {
        return components.size() > 1 && getModName(stack).equalsIgnoreCase(plainTextOf(components.get(components.size() - 1)));
    }

    /**
     * Moves an existing attribution out of the body without removing the title or changing the caller's list
     */
    public static List<ClientTooltipComponent> removeTrailingModName(List<ClientTooltipComponent> components, String name) {
        if (components.size() > 1 && name.equalsIgnoreCase(plainTextOf(components.get(components.size() - 1)))) {
            return new ArrayList<>(components.subList(0, components.size() - 1));
        }

        return components;
    }

    private static String plainTextOf(ClientTooltipComponent component) {
        if (!(component instanceof ClientTextTooltip text)) {
            return "";
        }

        final StringBuilder stringBuilder = new StringBuilder();
        ((ClientTextTooltipAccessor) text).tooltipoverhaul$getText().accept((index, style, codePoint) -> {
            stringBuilder.appendCodePoint(codePoint);
            return true;
        });

        return stringBuilder.toString();
    }

    private static String capitalize(String namespace) {
        return namespace.isEmpty() ? namespace : Character.toUpperCase(namespace.charAt(0)) + namespace.substring(1);
    }

}
