package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameData;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameLoader;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameManager;
import dev.xylonity.tooltipoverhaul.client.render.TooltipAnimationState;
import dev.xylonity.tooltipoverhaul.client.render.TooltipContext;
import dev.xylonity.tooltipoverhaul.client.render.TooltipRenderer;
import dev.xylonity.tooltipoverhaul.client.render.gui.ColorModulator;
import dev.xylonity.tooltipoverhaul.client.style.animation.TooltipAnimator;
import dev.xylonity.tooltipoverhaul.client.style.preview.renderer.PreviewEntityCache;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import dev.xylonity.tooltipoverhaul.client.util.PositionUtils;
import dev.xylonity.tooltipoverhaul.client.util.RenderUtils;
import dev.xylonity.tooltipoverhaul.client.util.TextAxis;
import dev.xylonity.tooltipoverhaul.client.util.TextUtils;
import dev.xylonity.tooltipoverhaul.client.util.TooltipScrollState;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

final class FramePreviewPanel {
    private static final FramePreviewPanel.PreviewBounds PLACEHOLDER_BOUNDS = new FramePreviewPanel.PreviewBounds(150.0F, 46.0F, 0.0F);
    private static final int STRIP_CAP = 12;
    private final int accent;
    private final List<ItemStack> stacks = new ArrayList<>();
    private final List<FramePreviewPanel.PreviewBounds> sizes = new ArrayList<>();
    private final Set<Item> brokenItems = new HashSet<>();
    private final List<String> unresolvedIds = new ArrayList<>();
    @Nullable
    private CustomFrameData data;
    private boolean hasEntry;
    private boolean globalDefaults;
    private boolean broken;
    private int totalItems;
    private float contentWidth;
    private float contentHeight;
    private double panX;
    private double panY;
    private double zoom = 1.0;
    private int selectedItem;
    private boolean comparison;
    private float fittedScale = 1.0F;
    private boolean panning;
    private long iconAnimationAt = Util.getMillis();
    private long tooltipAnimationAt = this.iconAnimationAt;
    private boolean tooltipAnimationOut;
    private int x;
    private int y;
    private int width;
    private int height;

    FramePreviewPanel(int accent) {
        this.accent = accent;
    }

    String refresh(JsonObject root, @Nullable JsonObject entry) {
        this.globalDefaults = false;
        int previousIndex = this.selectedItem;
        Item previousItem = this.stacks.isEmpty() ? null : this.stacks.get(Math.min(this.selectedItem, this.stacks.size() - 1)).getItem();
        this.hasEntry = entry != null;
        this.broken = false;
        this.data = null;
        this.stacks.clear();
        this.sizes.clear();
        if (entry == null) {
            return "";
        } else {
            String error = "";

            try {
                this.data = CustomFrameLoader.parseFrame(root, entry);
            } catch (Exception var7) {
                this.broken = true;
                error = var7.getMessage() == null ? var7.toString() : var7.getMessage();
            }

            this.resolveStacks(entry);
            this.selectedItem = 0;
            if (previousItem != null) {
                if (previousIndex < this.stacks.size() && this.stacks.get(previousIndex).is(previousItem)) {
                    this.selectedItem = previousIndex;
                } else {
                    for (int i = 0; i < this.stacks.size(); i++) {
                        if (this.stacks.get(i).is(previousItem)) {
                            this.selectedItem = i;
                            break;
                        }
                    }
                }
            }

            for (int ix = 0; ix < this.stacks.size(); ix++) {
                this.sizes.add(null);
            }

            return error;
        }
    }

    void refreshGlobal() {
        JsonObject sample = new JsonObject();
        JsonArray items = new JsonArray();

        for (String item : List.of(
            "diamond_sword",
            "diamond_chestplate",
            "apple",
            "enchanted_golden_apple",
            "diamond",
            "glass",
            "netherite_helmet",
            "golden_apple",
            "totem_of_undying"
        )) {
            items.add("minecraft:" + item);
        }

        sample.add("items", items);
        this.refresh(new JsonObject(), sample);
        this.globalDefaults = true;
        this.data = null;
    }

    void resetViewAndAnimations() {
        this.panX = 0.0;
        this.panY = 0.0;
        this.zoom = 1.0;
        this.panning = false;
        this.iconAnimationAt = Util.getMillis();
        this.tooltipAnimationAt = this.iconAnimationAt;
    }

    void replayIconAnimation() {
        this.iconAnimationAt = Util.getMillis();
    }

    void replayTooltipAnimation() {
        this.tooltipAnimationAt = Util.getMillis();
        this.tooltipAnimationOut = false;
    }

    void replayTooltipDisappearAnimation() {
        this.tooltipAnimationAt = Util.getMillis();
        this.tooltipAnimationOut = true;
    }

    ItemStack stackFor(JsonObject entry) {
        if (entry.has("items") && entry.get("items").isJsonArray()) {
            for (JsonElement element : entry.getAsJsonArray("items")) {
                if (element.isJsonPrimitive()) {
                    Identifier id = Identifier.tryParse(element.getAsString().trim());
                    if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                        return new ItemStack((ItemLike)BuiltInRegistries.ITEM.getValue(id));
                    }
                }
            }
        }

        return new ItemStack(Items.DIAMOND_SWORD);
    }

    ItemStack selectedStack() {
        return this.stacks.isEmpty() ? new ItemStack(Items.DIAMOND_SWORD) : this.stacks.get(this.selectedItem).copy();
    }

    void selectStack(ItemStack stack) {
        for (int i = 0; i < this.stacks.size(); i++) {
            if (this.stacks.get(i).is(stack.getItem())) {
                this.selectItem(i);
                return;
            }
        }
    }

    void renderListIcon(GuiGraphicsExtractor graphics, JsonObject entry, int x, int y, float alpha) {
        ColorModulator.pushAlpha(Mth.clamp(alpha, 0.0F, 1.0F));

        try {
            this.renderItemSafe(graphics, this.stackFor(entry), x, y);
        } finally {
            ColorModulator.pop();
        }
    }

    void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.clampPan();
    }

    void render(GuiGraphicsExtractor graphics, Font font, int screenWidth, int screenHeight, int mouseX, int mouseY, String validationError) {
        int right = this.x + this.width;
        int bottom = this.y + this.height;
        ConfigScreenStyle.drawCard(graphics, this.x, this.y, right, bottom, -435352305, -14474457);
        graphics.text(
            font, font.plainSubstrByWidth(I18n.get(key("preview"), new Object[0]), Math.max(0, this.width - 78)), this.x + 8, this.y + 9, -6776670, false
        );
        this.renderViewButtons(graphics, mouseX, mouseY);
        if (this.hasEntry) {
            if (this.broken || !validationError.isEmpty()) {
                int errorY = this.y + 34;

                for (FormattedCharSequence line : font.split(
                    Component.literal(I18n.get(key("preview_error"), new Object[0]) + ": " + validationError), Math.max(20, this.width - 20)
                )) {
                    if (errorY + 9 > bottom - 8) {
                        break;
                    }

                    graphics.text(font, line, this.x + 10, errorY, -26215, false);
                    errorY += 9 + 2;
                }
            } else if (!this.stacks.isEmpty()) {
                int first = this.comparison ? this.selectedItem / 4 * 4 : this.selectedItem;
                int end = this.comparison ? Math.min(this.stacks.size(), first + 4) : first + 1;
                int virtualWidth = screenWidth + 4096;
                int virtualHeight = screenHeight + 4096;
                float previousCounter = TooltipRenderer.COUNTER;
                float previousIconCounter = TooltipRenderer.ICON_COUNTER;
                TooltipScrollState.Snapshot previousScroll = TooltipScrollState.snapshot();
                TooltipRenderer.COUNTER = (float)(Util.getMillis() - this.iconAnimationAt) / 1000.0F;
                TooltipRenderer.ICON_COUNTER = TooltipRenderer.COUNTER;
                graphics.enableScissor(this.x + 1, this.stageTop(), right - 1, this.stageBottom());

                try {
                    CustomFrameManager.setGlobalPreview(this.globalDefaults);
                    CustomFrameManager.setPreviewOverride(this.data);
                    TooltipAnimationState.setSuppressCapture(true);
                    List<FramePreviewLayout.Size> dimensions = new ArrayList<>();

                    for (int i = first; i < end; i++) {
                        if (this.sizes.get(i) == null) {
                            this.measureSlot(graphics, font, screenWidth, i, virtualWidth, virtualHeight);
                        }

                        FramePreviewPanel.PreviewBounds measured = this.sizes.get(i);
                        dimensions.add(new FramePreviewLayout.Size(measured.width(), measured.height()));
                    }

                    FramePreviewLayout.Layout layout = FramePreviewLayout.arrange(
                        dimensions, this.width, this.stageBottom() - this.stageTop(), this.comparison, this.zoom
                    );
                    this.contentWidth = layout.width();
                    this.contentHeight = layout.height();
                    this.fittedScale = layout.scale();
                    this.clampPan();

                    for (int i = first; i < end; i++) {
                        FramePreviewLayout.Slot slot = layout.slots().get(i - first);
                        float slotX = this.x + slot.x() + (float)this.panX;
                        float slotY = this.stageTop() + slot.y() + (float)this.panY;
                        this.renderSlot(graphics, font, screenWidth, virtualWidth, virtualHeight, i, slotX, slotY, layout.scale());
                    }
                } finally {
                    CustomFrameManager.setGlobalPreview(false);
                    CustomFrameManager.setPreviewOverride(null);
                    TooltipAnimationState.setSuppressCapture(false);
                    TooltipRenderer.COUNTER = previousCounter;
                    TooltipRenderer.ICON_COUNTER = previousIconCounter;
                    TooltipScrollState.restore(previousScroll);
                    graphics.disableScissor();
                }

                this.renderItemStrip(graphics, font, mouseX, mouseY);
                this.renderInfo(graphics, font, screenWidth, bottom, mouseX, mouseY);
                String var29 = Math.round(this.fittedScale * 100.0F) + "%";
                graphics.text(font, var29, right - 8 - font.width(var29), bottom - 11, -8947838, false);
                String var31 = I18n.get(key("preview_controls"), new Object[0]);
                if (font.width(var31) < this.width - 72) {
                    graphics.centeredText(font, var31, this.x + this.width / 2, bottom - 11, -10066319);
                }

                int control = this.headerControl(mouseX, mouseY);
                if (control >= 0) {
                    graphics.setTooltipForNextFrame(
                        font, Component.translatable(key(control == 0 ? "preview_focus" : (control == 1 ? "preview_compare" : "preview_fit"))), mouseX, mouseY
                    );
                }
            }
        }
    }

    private void renderSlot(
        GuiGraphicsExtractor graphics, Font font, int screenWidth, int virtualWidth, int virtualHeight, int index, float slotX, float slotY, float scale
    ) {
        ItemStack stack = this.stacks.get(index);
        if (this.brokenItems.contains(stack.getItem())) {
            this.renderBrokenSlot(graphics, font, stack, slotX, slotY, scale);
        } else {
            float targetX = slotX + this.sizes.get(index).insetLeft() * scale;
            float targetY = slotY;

            try {
                List<ClientTooltipComponent> components = TextUtils.getTooltipComponentsFrom(stack, font, screenWidth, 2.2F);
                TooltipContext context = new TooltipContext(
                    graphics, font, components, 100, 100, virtualWidth, virtualHeight, DefaultTooltipPositioner.INSTANCE, stack, true
                );
                TooltipRenderer renderer = new TooltipRenderer(context);
                renderer.init();
                this.sizes.set(index, measuredBounds(context));
                float offsetX = PositionUtils.getMainPanelPosition(context, TextAxis.X);
                float offsetY = PositionUtils.getMainPanelPosition(context, TextAxis.Y);
                Vec2 actual = context.getTooltipPosition();
                graphics.pose().pushMatrix();
                graphics.pose().translate(targetX + scale * (offsetX - actual.x), targetY + scale * (offsetY - actual.y));
                graphics.pose().scale(scale, scale);

                try {
                    if (renderer.canRender()) {
                        float progress = (float)(Util.getMillis() - this.tooltipAnimationAt) / 1000.0F / TooltipAnimator.duration(context);
                        if (this.tooltipAnimationOut) {
                            if (progress < 1.0F) {
                                TooltipAnimator.render(context, true, progress);
                            } else if (progress >= 1.5F) {
                                this.tooltipAnimationOut = false;
                                this.tooltipAnimationAt = Util.getMillis();
                            }
                        } else {
                            TooltipAnimator.render(context, false, progress);
                        }
                    }
                } finally {
                    graphics.pose().popMatrix();
                }
            } catch (Throwable var24) {
                this.flagBroken(stack, var24);
                this.sizes.set(index, PLACEHOLDER_BOUNDS);
            }
        }
    }

    private int stageTop() {
        return this.y + 28;
    }

    private int stageBottom() {
        return Math.max(this.stageTop() + 1, this.y + this.height - 58);
    }

    private int stripY() {
        return this.y + this.height - 39;
    }

    private int stripCapacity() {
        return Math.max(1, Math.min(12, (this.width - 52) / 24));
    }

    private int stripStart() {
        return this.selectedItem / this.stripCapacity() * this.stripCapacity();
    }

    private int stripCount() {
        return Math.min(this.stripCapacity(), this.stacks.size() - this.stripStart());
    }

    private int stripLeft() {
        return this.x + (this.width - this.stripCount() * 24) / 2;
    }

    private int headerButtonX(int control) {
        return this.x + this.width - 64 + control * 20;
    }

    private int headerControl(double mouseX, double mouseY) {
        if (!(mouseY < this.y + 5) && !(mouseY >= this.y + 23)) {
            for (int i = 0; i < 3; i++) {
                if (mouseX >= this.headerButtonX(i) && mouseX < this.headerButtonX(i) + 18) {
                    return i;
                }
            }

            return -1;
        } else {
            return -1;
        }
    }

    private void renderViewButtons(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int hovered = this.headerControl(mouseX, mouseY);

        for (int i = 0; i < 3; i++) {
            int bx = this.headerButtonX(i);
            int by = this.y + 5;
            boolean active = i == (this.comparison ? 1 : 0);
            ConfigScreenStyle.drawCard(
                graphics,
                bx,
                by,
                bx + 18,
                by + 18,
                active ? -14670288 : (hovered == i ? -14540249 : -15461354),
                active ? ColorUtils.withAlpha(this.accent, 170) : -13619144
            );
            int color = !active && hovered != i ? -7171426 : this.accent;
            if (i == 0) {
                ConfigScreenStyle.drawCard(graphics, bx + 4, by + 5, bx + 14, by + 13, 0, color);
            } else if (i != 1) {
                ConfigIconButton.drawIcon(graphics, ConfigIconButton.Icon.EXPAND, bx + 4, by + 4, color);
            } else {
                for (int row = 0; row < 2; row++) {
                    for (int col = 0; col < 2; col++) {
                        graphics.fill(bx + 4 + col * 6, by + 4 + row * 6, bx + 8 + col * 6, by + 8 + row * 6, color);
                    }
                }
            }
        }
    }

    private void renderItemStrip(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        int bottom = this.y + this.height;
        graphics.fill(this.x + 8, bottom - 57, this.x + this.width - 8, bottom - 56, -14540247);
        String counter = this.selectedItem + 1 + " / " + this.stacks.size();
        graphics.text(font, counter, this.x + this.width - 8 - font.width(counter), bottom - 51, -9145215, false);
        graphics.text(
            font,
            font.plainSubstrByWidth(this.stacks.get(this.selectedItem).getHoverName().getString(), Math.max(1, this.width - 26 - font.width(counter))),
            this.x + 8,
            bottom - 51,
            -4408122,
            false
        );
        graphics.centeredText(font, "<", this.x + 13, this.stripY() + 7, this.selectedItem > 0 ? -6250325 : -12500662);
        graphics.centeredText(font, ">", this.x + this.width - 13, this.stripY() + 7, this.selectedItem + 1 < this.stacks.size() ? -6250325 : -12500662);
        int hovered = -1;

        for (int i = 0; i < this.stripCount(); i++) {
            int index = this.stripStart() + i;
            int bx = this.stripLeft() + i * 24;
            int by = this.stripY();
            boolean selected = index == this.selectedItem;
            boolean over = mouseX >= bx && mouseX < bx + 22 && mouseY >= by && mouseY < by + 22;
            ConfigScreenStyle.drawCard(
                graphics,
                bx,
                by,
                bx + 22,
                by + 22,
                selected ? -14669773 : (over ? -14342868 : -15395559),
                selected ? ColorUtils.withAlpha(this.accent, 204) : -13619144
            );
            this.renderItemSafe(graphics, this.stacks.get(index), bx + 3, by + 3);
            if (over) {
                hovered = index;
            }
        }

        if (hovered >= 0) {
            graphics.setTooltipForNextFrame(font, this.stacks.get(hovered).getHoverName(), mouseX, mouseY);
        }
    }

    private static String key(String suffix) {
        return "tooltipoverhaul.config.frames." + suffix;
    }

    private void resolveStacks(JsonObject entry) {
        this.totalItems = 0;
        this.unresolvedIds.clear();
        if (entry.has("items") && entry.get("items").isJsonArray()) {
            for (JsonElement element : entry.getAsJsonArray("items")) {
                if (element.isJsonPrimitive()) {
                    String raw = element.getAsString().trim();
                    if (!raw.isEmpty()) {
                        Identifier id = Identifier.tryParse(raw);
                        if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                            this.totalItems++;
                            this.stacks.add(new ItemStack((ItemLike)BuiltInRegistries.ITEM.getValue(id)));
                        } else {
                            this.unresolvedIds.add(raw);
                        }
                    }
                }
            }
        }

        if (this.stacks.isEmpty()) {
            this.stacks.add(new ItemStack(Items.DIAMOND_SWORD));
        }
    }

    private void flagBroken(ItemStack stack, Throwable throwable) {
        if (throwable instanceof VirtualMachineError fatal) {
            throw fatal;
        } else {
            if (this.brokenItems.add(stack.getItem())) {
                TooltipOverhaul.LOGGER
                    .warn("Frame editor cannot preview {} on this screen: {}", BuiltInRegistries.ITEM.getKey(stack.getItem()), throwable.toString());
            }
        }
    }

    private void renderItemSafe(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        if (this.brokenItems.contains(stack.getItem())) {
            graphics.item(new ItemStack(Items.PAPER), x, y);
        } else {
            try {
                graphics.item(stack, x, y);
            } catch (Throwable var6) {
                this.flagBroken(stack, var6);
            }
        }
    }

    private void renderInfo(GuiGraphicsExtractor graphics, Font font, int screenWidth, int bottom, int mouseX, int mouseY) {
        int hidden = this.totalItems - this.stacks.size();
        boolean unknown = !this.unresolvedIds.isEmpty();
        if (hidden > 0 || unknown) {
            int badgeX = this.x + 8;
            int badgeY = bottom - 18;
            boolean hovered = mouseX >= badgeX && mouseX < badgeX + 11 && mouseY >= badgeY + 1 && mouseY < badgeY + 12;
            graphics.pose().pushMatrix();
            ConfigIconButton.drawIcon(graphics, ConfigIconButton.Icon.QUESTION, badgeX + 1, badgeY + 2, unknown ? -3375040 : (hovered ? this.accent : -5197648));
            if (hovered) {
                List<FormattedCharSequence> lines = new ArrayList<>();
                int maxWidth = Math.min(240, this.width - 24);
                if (hidden > 0) {
                    lines.addAll(font.split(Component.translatable("tooltipoverhaul.config.frames.preview_more", new Object[]{hidden}), maxWidth));
                }

                if (unknown) {
                    lines.addAll(
                        font.split(
                            Component.translatable("tooltipoverhaul.config.frames.preview_unknown", new Object[]{String.join(", ", this.unresolvedIds)}),
                            maxWidth
                        )
                    );
                }

                int textWidth = 0;

                for (FormattedCharSequence line : lines) {
                    textWidth = Math.max(textWidth, font.width(line));
                }

                int boxWidth = textWidth + 12;
                int boxHeight = lines.size() * (9 + 1) - 1 + 10;
                int popupX = Math.min(badgeX, screenWidth - 4 - boxWidth);
                int popupY = badgeY - boxHeight - 4;
                ConfigScreenStyle.drawCard(
                    graphics,
                    popupX,
                    popupY,
                    popupX + boxWidth,
                    popupY + boxHeight,
                    -233696748,
                    ColorUtils.withAlpha(ColorUtils.mixRgb(3026482, ColorUtils.dimAccent(this.accent), 0.4F), 255)
                );
                int lineY = popupY + 6;

                for (FormattedCharSequence line : lines) {
                    graphics.text(font, line, popupX + 6, lineY, -2236963, false);
                    lineY += 9 + 1;
                }
            }

            graphics.pose().popMatrix();
        }
    }

    private void measureSlot(GuiGraphicsExtractor graphics, Font font, int screenWidth, int index, int virtualWidth, int virtualHeight) {
        ItemStack stack = this.stacks.get(index);
        if (this.brokenItems.contains(stack.getItem())) {
            this.sizes.set(index, PLACEHOLDER_BOUNDS);
        } else {
            try {
                List<ClientTooltipComponent> components = TextUtils.getTooltipComponentsFrom(stack, font, screenWidth, 2.2F);
                TooltipContext context = new TooltipContext(
                    graphics, font, components, 100, 100, virtualWidth, virtualHeight, DefaultTooltipPositioner.INSTANCE, stack, true
                );
                new TooltipRenderer(context).init();
                this.sizes.set(index, measuredBounds(context));
            } catch (Throwable var10) {
                this.flagBroken(stack, var10);
                this.sizes.set(index, PLACEHOLDER_BOUNDS);
            }
        }
    }

    private static FramePreviewPanel.PreviewBounds measuredBounds(TooltipContext context) {
        Vec2 size = context.getTooltipSize();
        float inset = 0.0F;
        float panelHeight = 0.0F;
        if (RenderUtils.hasPreviewOfStack(context) || RenderUtils.hasPreviewOfArmorItem(context)) {
            inset = RenderUtils.calculateSecondPanelSize(context, TextAxis.X) + 30;
            panelHeight = RenderUtils.calculateSecondPanelSize(context, TextAxis.Y) + 4;
        }

        return new FramePreviewPanel.PreviewBounds(size.x + inset, Math.max(size.y, panelHeight), inset);
    }

    private void renderBrokenSlot(GuiGraphicsExtractor graphics, Font font, ItemStack stack, float slotX, float slotY, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(slotX, slotY);
        graphics.pose().scale(scale, scale);
        int cardWidth = (int)PLACEHOLDER_BOUNDS.width();
        ConfigScreenStyle.drawCard(graphics, 0, 0, cardWidth, (int)PLACEHOLDER_BOUNDS.height(), -434825961, -13750734);
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        graphics.text(font, font.plainSubstrByWidth(id, cardWidth - 16), 8, 11, -5197648, false);
        String reason = I18n.get("tooltipoverhaul.config.frames.preview_unrenderable", new Object[0]);
        graphics.text(font, font.plainSubstrByWidth(reason, cardWidth - 16), 8, 27, -7710139, false);
        graphics.pose().popMatrix();
    }

    boolean contains(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
    }

    boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (!this.contains(mouseX, mouseY)) {
            return false;
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            this.resetViewAndAnimations();
            return true;
        } else {
            if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                int control = this.headerControl(mouseX, mouseY);
                if (control >= 0) {
                    if (control < 2) {
                        this.comparison = control == 1;
                    }

                    this.resetViewAndAnimations();
                    return true;
                }

                if (!this.stacks.isEmpty() && mouseY >= this.stripY() && mouseY < this.stripY() + 22) {
                    if (mouseX < this.x + 24) {
                        this.selectItem(this.selectedItem - 1);
                    } else if (mouseX >= this.x + this.width - 24) {
                        this.selectItem(this.selectedItem + 1);
                    } else {
                        int index = (int)((mouseX - this.stripLeft()) / 24.0);
                        if (mouseX >= this.stripLeft() && index >= 0 && index < this.stripCount()) {
                            this.selectItem(this.stripStart() + index);
                        }
                    }

                    return true;
                }
            }

            if (button == InputConstants.MOUSE_BUTTON_LEFT && mouseY >= this.stageTop() && mouseY < this.stageBottom()) {
                this.panning = true;
                return true;
            } else {
                return true;
            }
        }
    }

    boolean mouseDragged(double deltaX, double deltaY) {
        if (!this.panning) {
            return false;
        } else {
            this.panX += deltaX;
            this.panY += deltaY;
            this.clampPan();
            return true;
        }
    }

    void mouseReleased() {
        this.panning = false;
    }

    boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!this.contains(mouseX, mouseY)) {
            return false;
        } else if (delta == 0.0) {
            return true;
        } else if (mouseY >= this.stripY() && mouseY < this.stripY() + 22 && !this.stacks.isEmpty()) {
            this.selectItem(this.selectedItem + (delta > 0.0 ? -1 : 1));
            return true;
        } else if (!(mouseY < this.stageTop()) && !(mouseY >= this.stageBottom())) {
            double nextZoom = Mth.clamp(this.zoom * (delta > 0.0 ? 1.15 : 0.8695652173913044), 0.4, 2.0);
            if (nextZoom != this.zoom) {
                this.panX = this.panX * (nextZoom / this.zoom);
                this.panY = this.panY * (nextZoom / this.zoom);
                this.zoom = nextZoom;
                this.clampPan();
            }

            return true;
        } else {
            return true;
        }
    }

    boolean isPanning() {
        return this.panning;
    }

    private void selectItem(int index) {
        int next = Mth.clamp(index, 0, this.stacks.size() - 1);
        if (next != this.selectedItem) {
            this.selectedItem = next;
            this.resetViewAndAnimations();
        }
    }

    void clampPan() {
        double limitX = Math.max(0.0, (this.contentWidth - this.width) / 2.0 + 24.0);
        double limitY = Math.max(0.0, (this.contentHeight - (this.stageBottom() - this.stageTop())) / 2.0 + 24.0);
        this.panX = Mth.clamp(this.panX, -limitX, limitX);
        this.panY = Mth.clamp(this.panY, -limitY, limitY);
    }

    void close() {
        PreviewEntityCache.clear();
        CustomFrameManager.setGlobalPreview(false);
        CustomFrameManager.setPreviewOverride(null);
        TooltipAnimationState.clear();
    }

    private record PreviewBounds(float width, float height, float insetLeft) {
    }
}
