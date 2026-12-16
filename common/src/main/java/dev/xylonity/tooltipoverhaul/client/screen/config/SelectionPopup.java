package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.tooltipoverhaul.client.style.overlay.DefaultOverlay;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class SelectionPopup implements ConfigModal {
    private final Minecraft client = Minecraft.getInstance();
    private final Component title;
    private final List<SelectionPopup.Option> options;
    private final List<String> searchIndex;
    private List<SelectionPopup.Option> filtered;
    private final Predicate<String> selected;
    private final Consumer<String> choose;
    private final boolean multiple;
    private final boolean hasFramePreviews;
    private final int x;
    private final int y;
    private final int w;
    private final int h;
    private final int rowHeight;
    private final int accent;
    private final StyledEditBox search;
    private int scroll;
    private int cursor;
    private boolean draggingScrollbar;
    private double scrollbarDragOffset;
    private long selectedCount;
    private final Set<Item> brokenIcons = new HashSet<>();
    private final Set<Identifier> brokenTextures = new HashSet<>();
    private boolean selectedOnly;
    private boolean closed;
    private float doneHoverAnimation;
    private long doneRenderedAt = Util.getMillis();

    SelectionPopup(
        int screenWidth,
        int screenHeight,
        Component title,
        List<SelectionPopup.Option> options,
        Predicate<String> selected,
        Consumer<String> choose,
        boolean multiple,
        int accent
    ) {
        this.title = title;
        this.options = List.copyOf(options);
        this.searchIndex = options.stream().map(SelectionPopup.Option::searchText).toList();
        this.selected = selected;
        this.selectedCount = options.stream().filter(option -> selected.test(option.value())).count();
        this.choose = choose;
        this.multiple = multiple;
        this.hasFramePreviews = options.stream().anyMatch(option -> option.framePreview() != null);
        this.accent = accent;
        this.w = Math.min(360, screenWidth - 16);
        this.h = Math.min(320, screenHeight - 20);
        this.x = (screenWidth - this.w) / 2;
        this.y = (screenHeight - this.h) / 2;
        this.rowHeight = this.hasFramePreviews ? 42 : (multiple ? 30 : 22);
        this.search = new StyledEditBox(
            this.client.font, this.x + 10, this.y + 28, this.w - 20, 18, Component.translatable("tooltipoverhaul.config.frames.search"), accent
        );
        this.search.setMaxLength(256);
        this.search.setFocused(true);
        this.search.setResponder(value -> this.filter());
        this.filter();
        if (!multiple) {
            for (int i = 0; i < this.filtered.size(); i++) {
                if (selected.test(this.filtered.get(i).value())) {
                    this.cursor = i;
                }
            }

            this.revealCursor();
        }
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private int rowsTop() {
        return this.y + 54;
    }

    private int visibleRows() {
        return Math.max(1, (this.h - 84) / this.rowHeight);
    }

    private int maximumScroll() {
        return Math.max(0, this.filtered.size() - this.visibleRows());
    }

    private ConfigScroll.Geometry scrollbarGeometry() {
        if (this.filtered.size() <= this.visibleRows()) {
            return null;
        } else {
            int trackHeight = this.visibleRows() * this.rowHeight;
            return ConfigScroll.fromContent(this.rowsTop(), this.rowsTop() + trackHeight, this.filtered.size() * this.rowHeight, this.scroll * this.rowHeight);
        }
    }

    private void setScrollFromPixels(double pixels) {
        this.scroll = Mth.clamp((int)Math.round(pixels / this.rowHeight), 0, this.maximumScroll());
        this.cursor = Mth.clamp(this.cursor, this.scroll, Math.max(this.scroll, Math.min(this.filtered.size() - 1, this.scroll + this.visibleRows() - 1)));
    }

    private void filter() {
        String[] words = normalize(this.search.getValue()).trim().split("\\s+");
        ArrayList<SelectionPopup.Option> matches = new ArrayList<>();

        for (int i = 0; i < this.options.size(); i++) {
            SelectionPopup.Option option = this.options.get(i);
            if (!this.selectedOnly || this.selected.test(option.value())) {
                boolean match = true;

                for (String word : words) {
                    if (!this.searchIndex.get(i).contains(word)) {
                        match = false;
                        break;
                    }
                }

                if (match) {
                    matches.add(option);
                }
            }
        }

        this.filtered = matches;
        this.scroll = this.cursor = 0;
        this.draggingScrollbar = false;
    }

    private void revealCursor() {
        this.cursor = Mth.clamp(this.cursor, 0, Math.max(0, this.filtered.size() - 1));
        this.scroll = Mth.clamp(this.scroll, Math.max(0, this.cursor - this.visibleRows() + 1), this.cursor);
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, this.filtered.size() - this.visibleRows()));
    }

    private void activate(int index) {
        if (index >= 0 && index < this.filtered.size()) {
            String value = this.filtered.get(index).value();
            boolean wasSelected = this.selected.test(value);
            this.choose.accept(value);
            if (this.multiple) {
                this.selectedCount = this.selectedCount + (this.selected.test(value) == wasSelected ? 0L : (wasSelected ? -1L : 1L));
            }

            ConfigScreenStyle.playClickSound();
            if (!this.multiple) {
                this.closed = true;
            } else if (this.selectedOnly) {
                this.filter();
            }
        }
    }

    @Override
    public boolean closed() {
        return this.closed;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float delta) {
        graphics.pose().pushMatrix();
        graphics.fill(0, 0, this.client.getWindow().getGuiScaledWidth(), this.client.getWindow().getGuiScaledHeight(), -1610612736);
        ConfigScreenStyle.drawRoundedCard(graphics, this.x, this.y, this.x + this.w, this.y + this.h, -15658731, -13750734);
        this.updateDoneHover(mx, my);
        graphics.text(this.client.font, this.title, this.x + 10, this.y + 10, -1, false);
        this.search.extractRenderState(graphics, mx, my, delta);
        if (this.search.getValue().isEmpty()) {
            graphics.text(this.client.font, Component.translatable("tooltipoverhaul.config.frames.search"), this.x + 16, this.y + 33, -10066320, false);
        }

        for (int i = this.scroll; i < Math.min(this.filtered.size(), this.scroll + this.visibleRows()); i++) {
            SelectionPopup.Option option = this.filtered.get(i);
            int ry = this.rowsTop() + (i - this.scroll) * this.rowHeight;
            boolean enabled = this.selected.test(option.value());
            boolean hover = mx >= this.x + 6 && mx < this.x + this.w - 9 && my >= ry && my < ry + this.rowHeight;
            graphics.fill(
                this.x + 6, ry, this.x + this.w - 9, ry + this.rowHeight - 2, !hover && i != this.cursor ? (enabled ? -15194314 : -15263972) : -14342867
            );
            int tx = this.x + 14;
            if (option.framePreview() != null) {
                this.renderFramePreview(graphics, option, tx, ry + 2);
                tx += 43;
            } else if (this.multiple) {
                if (!option.icon().isEmpty() && !this.brokenIcons.contains(option.icon().getItem())) {
                    try {
                        graphics.item(option.icon(), tx, ry + 5);
                    } catch (RuntimeException var12) {
                        this.brokenIcons.add(option.icon().getItem());
                    }
                }

                tx += 23;
            }

            int color = enabled ? -9390081 : -3092264;
            graphics.text(
                this.client.font,
                this.client.font.plainSubstrByWidth(option.label(), this.x + this.w - 28 - tx),
                tx,
                ry + (this.hasFramePreviews ? 7 : (this.multiple ? 5 : 7)),
                color,
                false
            );
            if (this.multiple || this.hasFramePreviews) {
                graphics.text(
                    this.client.font,
                    this.client.font.plainSubstrByWidth(option.detail(), this.x + this.w - 28 - tx),
                    tx,
                    ry + (this.hasFramePreviews ? 23 : 17),
                    -8947837,
                    false
                );
            }

            if (enabled) {
                ConfigIconButton.drawDiamond(graphics, this.x + this.w - 21, ry + this.rowHeight / 2 - 1, -9390081);
            }
        }

        if (this.filtered.isEmpty()) {
            graphics.text(
                this.client.font, Component.translatable("tooltipoverhaul.config.frames.search_empty"), this.x + 14, this.rowsTop() + 8, -7829356, false
            );
        }

        if (this.filtered.size() > this.visibleRows()) {
            ConfigScroll.render(graphics, this.x + this.w, this.scrollbarGeometry(), this.accent, mx, my, this.draggingScrollbar);
        }

        String count = this.multiple
            ? Component.translatable("tooltipoverhaul.config.frames.items_selected", new Object[]{this.selectedCount}).getString()
            : Integer.toString(this.filtered.size());
        graphics.text(this.client.font, count, this.x + 10, this.y + this.h - 18, this.selectedOnly ? -9390081 : -6710877, false);
        graphics.text(
            this.client.font,
            Component.translatable("gui.done"),
            this.x + this.w - 52,
            this.y + this.h - 18,
            ColorUtils.withAlpha(ColorUtils.mixRgb(13684952, this.accent, this.doneHoverAnimation), 255),
            false
        );
        graphics.pose().popMatrix();
    }

    private boolean isDoneHovered(double mx, double my) {
        return mx >= this.x + this.w - 64 && mx < this.x + this.w && my >= this.y + this.h - 26 && my < this.y + this.h;
    }

    private void updateDoneHover(int mx, int my) {
        long now = Util.getMillis();
        boolean hovered = this.isDoneHovered(mx, my);
        float step = (float)Math.min(50L, now - this.doneRenderedAt) / 160.0F;
        this.doneRenderedAt = now;
        this.doneHoverAnimation = Mth.clamp(this.doneHoverAnimation + (hovered ? step : -step), 0.0F, 1.0F);
    }

    private void renderFramePreview(GuiGraphicsExtractor graphics, SelectionPopup.Option option, int px, int py) {
        SelectionPopup.FramePreview preview = option.framePreview();
        if (preview != null && !this.brokenTextures.contains(preview.texture())) {
            int size = 36;
            DefaultOverlay.OverlayTexture overlay = DefaultOverlay.textureOf(preview.texture());
            int frameWidth = Math.max(1, Math.min(overlay.sheet().frameWidth(), preview.width()));
            int frameHeight = overlay.sheet().frameHeight();
            int frameOffset = overlay.currentFrame() * frameHeight;
            int drawWidth = frameWidth >= frameHeight ? 36 : Math.max(1, 36 * frameWidth / frameHeight);
            int drawHeight = frameHeight >= frameWidth ? 36 : Math.max(1, 36 * frameHeight / frameWidth);
            graphics.fill(px, py, px + 36, py + 36, -15987696);
            if (!option.icon().isEmpty() && !this.brokenIcons.contains(option.icon().getItem())) {
                try {
                    graphics.item(option.icon(), px + 10, py + 10);
                } catch (RuntimeException var12) {
                    this.brokenIcons.add(option.icon().getItem());
                }
            }

            graphics.pose().pushMatrix();

            try {
                graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    preview.texture(),
                    px + (36 - drawWidth) / 2,
                    py + (36 - drawHeight) / 2,
                    0.0F,
                    frameOffset,
                    drawWidth,
                    drawHeight,
                    frameWidth,
                    frameHeight,
                    preview.width(),
                    preview.height()
                );
            } catch (RuntimeException var11) {
                this.brokenTextures.add(preview.texture());
            }

            graphics.pose().popMatrix();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        if (mx < this.x || mx >= this.x + this.w || my < this.y || my >= this.y + this.h) {
            this.closed = true;
            return true;
        } else if (button != InputConstants.MOUSE_BUTTON_LEFT) {
            return true;
        } else if (my >= this.y + this.h - 26) {
            if (this.isDoneHovered(mx, my)) {
                this.closed = true;
            } else if (this.multiple) {
                this.selectedOnly = !this.selectedOnly;
                this.filter();
            }

            return true;
        } else {
            ConfigScroll.Geometry scrollbar = this.scrollbarGeometry();
            if (scrollbar != null && ConfigScroll.isHovered(this.x + this.w, scrollbar, mx, my)) {
                if (my >= scrollbar.thumbTop() && my < scrollbar.thumbTop() + scrollbar.thumbHeight()) {
                    this.draggingScrollbar = true;
                    this.scrollbarDragOffset = my - scrollbar.thumbTop();
                } else {
                    this.setScrollFromPixels(ConfigScroll.valueFromMouse(my, scrollbar, this.maximumScroll() * this.rowHeight));
                }

                return true;
            } else {
                if (mx >= this.x + 6 && mx < this.x + this.w - 9 && my >= this.rowsTop() && my < this.rowsTop() + this.visibleRows() * this.rowHeight) {
                    this.cursor = this.scroll + (int)(my - this.rowsTop()) / this.rowHeight;
                    this.activate(this.cursor);
                } else {
                    this.search.mouseClicked(event, doubleClick);
                }

                this.search.setFocused(true);
                return true;
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.draggingScrollbar && button == InputConstants.MOUSE_BUTTON_LEFT) {
            ConfigScroll.Geometry scrollbar = this.scrollbarGeometry();
            if (scrollbar != null) {
                this.setScrollFromPixels(ConfigScroll.valueFromDrag(mouseY, this.scrollbarDragOffset, scrollbar, this.maximumScroll() * this.rowHeight));
            }
        }

        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            this.draggingScrollbar = false;
        }

        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        this.scroll = Mth.clamp(this.scroll - (int)Math.signum(delta) * 3, 0, this.maximumScroll());
        this.cursor = Mth.clamp(this.cursor, this.scroll, Math.max(this.scroll, Math.min(this.filtered.size() - 1, this.scroll + this.visibleRows() - 1)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int scan = event.keycode();
        int mods = event.modifiers();
        if (key == InputConstants.KEY_ESCAPE) {
            this.closed = true;
        } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            this.activate(this.cursor);
        } else if (key == InputConstants.KEY_UP || key == InputConstants.KEY_DOWN) {
            this.cursor += key == InputConstants.KEY_UP ? -1 : 1;
            this.revealCursor();
        } else if (key != InputConstants.KEY_PAGEUP && key != InputConstants.KEY_PAGEDOWN) {
            this.search.keyPressed(event);
        } else {
            this.cursor = this.cursor + (key == InputConstants.KEY_PAGEUP ? -this.visibleRows() : this.visibleRows());
            this.revealCursor();
        }

        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        char chr = (char)event.codepoint();
        int mods = 0;
        this.search.charTyped(event);
        return true;
    }

    @Override
    public void tick() {
    }

    record FramePreview(Identifier texture, int width, int height) {
    }

    record Option(String value, String label, String detail, ItemStack icon, SelectionPopup.FramePreview framePreview) {
        Option(String value, String label, String detail, ItemStack icon) {
            this(value, label, detail, icon, null);
        }

        String searchText() {
            return SelectionPopup.normalize(this.label + " " + this.value + " " + this.detail);
        }
    }
}
