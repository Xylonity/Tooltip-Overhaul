package dev.xylonity.tooltipoverhaul.client.render;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.layout.TooltipLayout;
import dev.xylonity.tooltipoverhaul.client.screen.config.EffectEditorScreen;
import dev.xylonity.tooltipoverhaul.client.screen.config.FrameEditorScreen;
import dev.xylonity.tooltipoverhaul.client.screen.config.TooltipOverhaulConfigScreen;
import dev.xylonity.tooltipoverhaul.client.style.animation.TooltipAnimator;
import dev.xylonity.tooltipoverhaul.client.util.Constants;
import dev.xylonity.tooltipoverhaul.client.util.GuiInput;
import dev.xylonity.tooltipoverhaul.client.util.TextUtils;
import dev.xylonity.tooltipoverhaul.client.util.TooltipScrollState;
import dev.xylonity.tooltipoverhaul.compat.proxy.ScreenTypeProxy;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.registry.TooltipOverhaulKeyMappings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;

public final class PinnedTooltipState {
    private static final int BADGE_HEIGHT = 16;
    private static Screen owner;
    private static ItemStack hovered = ItemStack.EMPTY;
    private static List<ClientTooltipComponent> hoveredComponents = List.of();
    private static final List<PinnedTooltipState.Pin> pins = new ArrayList<>();
    private static long lastHover;
    private static Player pinnedPlayer;
    private static PinnedTooltipState.Pin dragging;
    private static int consumedButton = -1;
    private static double dragX;
    private static double dragY;

    private static boolean allowed(Screen screen) {
        boolean inventoryLike = screen instanceof AbstractContainerScreen
            || ScreenTypeProxy.isJei(screen)
            || ScreenTypeProxy.isEmi(screen)
            || ScreenTypeProxy.isFtbQuests(screen)
            || ScreenTypeProxy.isFtbLibrary(screen);
        return Minecraft.getInstance().player != null
            && inventoryLike
            && !(screen instanceof FrameEditorScreen)
            && !(screen instanceof EffectEditorScreen)
            && !(screen instanceof TooltipOverhaulConfigScreen);
    }

    private static void attach(Screen screen) {
        if (owner != screen) {
            owner = screen;
            hovered = ItemStack.EMPTY;
            hoveredComponents = List.of();
            lastHover = 0L;
            dragging = null;
            consumedButton = -1;
        }
    }

    public static void capture(TooltipContext context) {
        Screen screen = Minecraft.getInstance().gui.screen();
        if (allowed(screen) && !context.getStack().isEmpty()) {
            attach(screen);
            hovered = context.getStack();
            hoveredComponents = context.getComponents();
            lastHover = System.nanoTime();
        }
    }

    public static void clear() {
        owner = null;
        hovered = ItemStack.EMPTY;
        hoveredComponents = List.of();
        pins.clear();
        lastHover = 0L;
        pinnedPlayer = null;
        dragging = null;
        consumedButton = -1;
    }

    public static void screenChanged(Screen screen) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            clear();
        } else {
            attach(allowed(screen) ? screen : null);
        }
    }

    private static void unpin(PinnedTooltipState.Pin pin) {
        pins.remove(pin);
        if (dragging == pin) {
            dragging = null;
        }

        if (pins.isEmpty()) {
            pinnedPlayer = null;
        }
    }

    private static void pinHovered() {
        Minecraft client = Minecraft.getInstance();

        while (pins.size() >= Math.max(1, TooltipsConfig.MAX_PINNED_TOOLTIPS)) {
            unpin(pins.get(0));
        }

        pinnedPlayer = client.player;
        pins.add(new PinnedTooltipState.Pin(hovered.copy(), List.copyOf(hoveredComponents), (float)(24 + pins.size() * 16), (float)(40 + pins.size() * 16)));
    }

    private static PinnedTooltipState.Pin pinAt(double mx, double my) {
        Minecraft client = Minecraft.getInstance();
        if (!allowed(client.gui.screen())) {
            return null;
        } else {
            for (int i = pins.size() - 1; i >= 0; i--) {
                if (pins.get(i).contains(mx, my)) {
                    return pins.get(i);
                }
            }

            return null;
        }
    }

    private static boolean toggle(double mx, double my) {
        Minecraft client = Minecraft.getInstance();
        if (!allowed(client.gui.screen())) {
            return false;
        } else {
            attach(client.gui.screen());
            PinnedTooltipState.Pin over = pinAt(mx, my);
            if (over != null) {
                unpin(over);
                return true;
            } else if (!hovered.isEmpty() && System.nanoTime() - lastHover <= 250000000L) {
                pinHovered();
                return true;
            } else if (!pins.isEmpty()) {
                unpin(pins.get(pins.size() - 1));
                return true;
            } else {
                return false;
            }
        }
    }

    private static double mouseX(Minecraft client) {
        return client.mouseHandler.xpos() * client.getWindow().getGuiScaledWidth() / client.getWindow().getScreenWidth();
    }

    private static double mouseY(Minecraft client) {
        return client.mouseHandler.ypos() * client.getWindow().getGuiScaledHeight() / client.getWindow().getScreenHeight();
    }

    public static boolean key(int key, int scanCode, int action) {
        Minecraft client = Minecraft.getInstance();
        if (allowed(client.gui.screen()) && action == 1) {
            if (!TooltipOverhaulKeyMappings.PIN_TOOLTIP.matches(GuiInput.key(key, scanCode, 0))) {
                return false;
            } else {
                return client.gui.screen().getFocused() instanceof EditBox ? false : toggle(mouseX(client), mouseY(client));
            }
        } else {
            return false;
        }
    }

    public static boolean mouseButton(double mx, double my, int button, int action) {
        if (action == 0 && consumedButton == button) {
            consumedButton = -1;
            dragging = null;
            return true;
        } else if (action != 1) {
            return false;
        } else if (TooltipOverhaulKeyMappings.PIN_TOOLTIP.matchesMouse(GuiInput.click(mx, my, button)) && toggle(mx, my)) {
            consumedButton = button;
            return true;
        } else {
            PinnedTooltipState.Pin pin = pinAt(mx, my);
            if (pin == null) {
                return false;
            } else {
                consumedButton = button;
                if (button == InputConstants.MOUSE_BUTTON_LEFT && my < pin.top) {
                    if (mx >= pin.right - 16.0F) {
                        unpin(pin);
                    } else {
                        pins.remove(pin);
                        pins.add(pin);
                        dragging = pin;
                        dragX = mx - pin.x;
                        dragY = my - pin.y;
                    }
                }

                return true;
            }
        }
    }

    public static boolean scroll(double mx, double my, double delta) {
        PinnedTooltipState.Pin pin = pinAt(mx, my);
        if (pin == null) {
            return false;
        } else {
            TooltipScrollState.Snapshot previous = TooltipScrollState.snapshot();

            try {
                TooltipScrollState.restore(pin.scrolling);
                TooltipScrollState.onRawScroll(delta);
                pin.scrolling = TooltipScrollState.snapshot();
            } finally {
                TooltipScrollState.restore(previous);
            }

            return true;
        }
    }

    public static void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Minecraft client = Minecraft.getInstance();
        if (!pins.isEmpty() && allowed(client.gui.screen())) {
            if (pinnedPlayer != null && pinnedPlayer != client.player) {
                pins.clear();
                pinnedPlayer = null;
                dragging = null;
            } else {
                attach(client.gui.screen());
                if (dragging != null) {
                    dragging.x = (float)(mouseX - dragX);
                    dragging.y = (float)(mouseY - dragY);
                }

                List<PinnedTooltipState.Pin> visiblePins = new ArrayList<>(pins);
                float depthScale = 1.0F / visiblePins.size();

                for (int index = 0; index < visiblePins.size(); index++) {
                    render(graphics, visiblePins.get(index), index, depthScale);
                }
            }
        }
    }

    private static void render(GuiGraphicsExtractor graphics, PinnedTooltipState.Pin pin, int index, float depthScale) {
        Minecraft client = Minecraft.getInstance();
        int width = client.getWindow().getGuiScaledWidth();
        int height = client.getWindow().getGuiScaledHeight();
        TooltipScrollState.Snapshot previous = TooltipScrollState.snapshot();
        float previousCounter = TooltipRenderer.COUNTER;
        float previousIconCounter = TooltipRenderer.ICON_COUNTER;
        graphics.pose().pushMatrix();

        try {
            TooltipScrollState.restore(pin.scrolling);
            TooltipRenderer.COUNTER = (float)Math.max(0L, System.nanoTime() - pin.pinnedAtNano) / 1.0E9F;
            TooltipRenderer.ICON_COUNTER = TooltipRenderer.COUNTER;
            List<ClientTooltipComponent> components = liveComponents(graphics, pin, width, height);
            TooltipContext context = new TooltipContext(
                graphics, client.font, components, 0, 0, width, Math.max(30, height - 24), DefaultTooltipPositioner.INSTANCE, pin.stack, false
            );
            context.setPinned(true);
            TooltipRenderer renderer = new TooltipRenderer(context);
            renderer.init();
            if (renderer.canRender()) {
                float tooltipWidth = context.getTooltipSize().x;
                float tooltipHeight = context.getTooltipSize().y;

                for (int pass = 0; pass < 2; pass++) {
                    context.setTooltipPosition(new Vec2(pin.x, pin.y));
                    bounds(context, pin, tooltipWidth, tooltipHeight);
                    pin.x = pin.x + Math.max(4.0F - pin.left, Math.min(0.0F, width - 4 - pin.right));
                    pin.y = pin.y + Math.max(22.0F - pin.top, Math.min(0.0F, height - 4 - pin.bottom));
                }

                context.setTooltipPosition(new Vec2(pin.x, pin.y));
                bounds(context, pin, tooltipWidth, tooltipHeight);
                TooltipAnimator.render(context, false, 1.0F);
                int badgeTop = (int)pin.top - 16 - 2;
                int badgeBottom = (int)pin.top - 2;
                graphics.fill((int)pin.left, badgeTop, (int)pin.right, badgeBottom, -265012406);
                graphics.fill((int)pin.left + 1, badgeTop + 1, (int)pin.right - 1, badgeBottom - 1, -266196941);
                graphics.text(
                    client.font,
                    client.font
                        .plainSubstrByWidth(
                            Component.translatable("tooltipoverhaul.pinned.title").getString(), Math.max(1, (int)(pin.right - pin.left - 25.0F))
                        ),
                    (int)pin.left + 4,
                    badgeTop + 4,
                    -4204556,
                    false
                );
                graphics.text(client.font, "x", (int)pin.right - 11, badgeTop + 4, -1, false);
                pin.scrolling = TooltipScrollState.snapshot();
                return;
            }
        } catch (RuntimeException var20) {
            TooltipOverhaul.LOGGER.warn("Could not render pinned tooltip", var20);
            unpin(pin);
            return;
        } finally {
            graphics.pose().popMatrix();
            TooltipRenderer.COUNTER = previousCounter;
            TooltipRenderer.ICON_COUNTER = previousIconCounter;
            TooltipScrollState.restore(previous);
        }
    }

    private static List<ClientTooltipComponent> liveComponents(GuiGraphicsExtractor graphics, PinnedTooltipState.Pin pin, int width, int height) {
        try {
            List<ClientTooltipComponent> components = TextUtils.getTooltipComponentsFrom(pin.stack, Minecraft.getInstance().font, width, 2.2F);
            int var10005 = (int)pin.x;
            int var10006 = (int)pin.y;
            components = TooltipOverhaul.PLATFORM
                .gatherTooltipComponents(
                    graphics, pin.stack, components, Minecraft.getInstance().font, var10005, var10006, width, height, DefaultTooltipPositioner.INSTANCE
                );
            if (!components.isEmpty()) {
                pin.components = List.copyOf(components);
                pin.refreshWarningShown = false;
                return components;
            }
        } catch (RuntimeException var5) {
            if (!pin.refreshWarningShown) {
                TooltipOverhaul.LOGGER.warn("Could not refresh pinned tooltip contents", var5);
                pin.refreshWarningShown = true;
            }
        }

        return pin.components;
    }

    private static void bounds(TooltipContext context, PinnedTooltipState.Pin pin, float width, float height) {
        pin.left = pin.x - 4.0F;
        pin.top = pin.y - 4.0F;
        pin.right = pin.x + width + 4.0F;
        pin.bottom = pin.y + height + 4.0F;
        if (TooltipLayout.hasExternalIcon(context)) {
            float ix = pin.x + TooltipLayout.iconX(context);
            float iy = pin.y + TooltipLayout.iconY(context);
            pin.left = Math.min(pin.left, ix - 4.0F);
            pin.top = Math.min(pin.top, iy - 4.0F);
            pin.right = Math.max(pin.right, ix + Constants.getIconSize(context) + 4.0F);
            pin.bottom = Math.max(pin.bottom, iy + Constants.getIconSize(context) + 4.0F);
        }
    }

    private static final class Pin {
        private final ItemStack stack;
        private List<ClientTooltipComponent> components;
        private final long pinnedAtNano;
        private boolean refreshWarningShown;
        private float x;
        private float y;
        private float left;
        private float top;
        private float right;
        private float bottom;
        private TooltipScrollState.Snapshot scrolling = new TooltipScrollState.Snapshot(0, 0, false, 0.0F, 0.0F, 0L);

        private Pin(ItemStack stack, List<ClientTooltipComponent> components, float x, float y) {
            this.stack = stack;
            this.components = components;
            this.pinnedAtNano = System.nanoTime();
            this.x = x;
            this.y = y;
        }

        private boolean contains(double mx, double my) {
            return mx >= this.left && mx <= this.right && my >= this.top - 16.0F - 2.0F && my <= this.bottom;
        }
    }
}
