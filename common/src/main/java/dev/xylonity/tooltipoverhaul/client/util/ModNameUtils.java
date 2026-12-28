package dev.xylonity.tooltipoverhaul.client.util;

import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.mixin.ClientTextTooltipAccessor;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.DataResult;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TippedArrowItem;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves the display name of the mod that adds an item for the tooltip body or footer
 */
public final class ModNameUtils {

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    private static final MapCodec<ResourceLocation> VARIANT_ID = ResourceLocation.CODEC.fieldOf("variant");

    // some item - like a diamond - has no variant defined, which will return empty
    // A random painting, blank potion/enchantedBook also has no variant.
    public static Optional<ResourceLocation> getVariantId(ItemStack stack) {
        Item item = stack.getItem();
        ResourceLocation registryId = BuiltInRegistries.ITEM.getKey(item);
        final boolean isVanilla = registryId.getNamespace().equals("minecraft");

        if (!isVanilla) {
            return Optional.empty();
        }

        if (stack.is(Items.PAINTING) && stack.has(DataComponents.ENTITY_DATA)) {
            final Optional<ResourceLocation> paintingId = stack.get(DataComponents.ENTITY_DATA).read(VARIANT_ID).result();
            return paintingId;
        }

        if ((item instanceof PotionItem || item instanceof TippedArrowItem) && stack.has(DataComponents.POTION_CONTENTS)) {
            Optional<Holder<Potion>> potion = stack.get(DataComponents.POTION_CONTENTS).potion();
            final Optional<ResourceLocation> potionId = potion.flatMap(Holder::unwrapKey).map(ResourceKey::location);
            return potionId;
        }

        if (stack.is(Items.ENCHANTED_BOOK) && stack.has(DataComponents.STORED_ENCHANTMENTS)) {
            Set<Holder<Enchantment>> enchantments = stack.get(DataComponents.STORED_ENCHANTMENTS).keySet();
            Optional<ResourceLocation> enchantmentId;
            if (enchantments.size() == 1) {
                Holder<Enchantment> enchantmentHolder = enchantments.iterator().next();
                enchantmentId = enchantmentHolder.unwrapKey().map(ResourceKey::location);
            } else {
                enchantmentId = Optional.empty();
            }
            return enchantmentId;
        }

        return Optional.empty();
    }

    // namespace is not the same as modID.
    // For generic items like minecraft:painting, a variant can be added by an external mod
    // which shares nothing except a registry id with vanilla paintings
    // so it's better to display that external mod, rather than "minecraft".
    public static String getModId(ItemStack stack) {
        Item item = stack.getItem();
        String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        Optional<ResourceLocation> variantId = getVariantId(stack);
        if (variantId.isEmpty()) {
            return namespace;
        } else {
            return variantId.get().getNamespace();
        }
    }

    public static String getModName(ItemStack stack) {
        final String modId = getModId(stack);
        return CACHE.computeIfAbsent(modId, id -> {
            if ("minecraft".equals(id)) {
                return "Minecraft";
            }
            return TooltipOverhaul.PLATFORM.getModDisplayName(id).orElseGet(() -> capitalize(id));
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
        ((ClientTextTooltipAccessor) text).getText().accept((index, style, codePoint) -> {
            stringBuilder.appendCodePoint(codePoint);
            return true;
        });

        return stringBuilder.toString();
    }

    private static String capitalize(String namespace) {
        return namespace.isEmpty() ? namespace : Character.toUpperCase(namespace.charAt(0)) + namespace.substring(1);
    }

}
