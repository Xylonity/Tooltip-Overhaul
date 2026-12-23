package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.client.style.overlay.DefaultOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;

final class SelectionPopup implements ConfigModal {

    private static final int INSET = 8;
    private static final int PREVIEW_SIZE = 36;

    private final Minecraft client = Minecraft.getInstance();

    private final Component title;
    private final List<Option> options;
    private final List<String> searchIndex;
    private List<Option> filtered;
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

    private final SearchBox search;
    private final FlatButton done;
    private final ConfigScroll.Scroller scroller = new ConfigScroll.Scroller();
    private final Map<Option, Float> hoverAnimations = new HashMap<>();
    private final Map<Option, Float> checkAnimations = new HashMap<>();
    private int cursor;
    private long selectedCount;
    private final Set<Item> brokenIcons = new HashSet<>();
    private final Set<ResourceLocation> brokenTextures = new HashSet<>();

    private boolean selectedOnly;
    private float filterHoverAnimation;
    private boolean closed;

    SelectionPopup(int screenWidth, int screenHeight, Component title, List<Option> options, Predicate<String> selected, Consumer<String> choose, boolean multiple, int accent) {
        this.title = title;
        this.options = List.copyOf(options);
        this.searchIndex = options.stream().map(Option::searchText).toList();
        this.selected = selected;
        this.selectedCount = options.stream().filter(option -> selected.test(option.value())).count();
        this.choose = choose;
        this.multiple = multiple;
        this.hasFramePreviews = options.stream().anyMatch(option -> option.framePreview() != null);
        this.accent = accent;
        this.w = Math.min(360, screenWidth - 16);
        this.h = Math.min(320, screenHeight - 20);
        this.x = (screenWidth - w) / 2;
        this.y = (screenHeight - h) / 2;
        this.rowHeight = hasFramePreviews ? 42 : 28;
        this.search = new SearchBox(client.font, x + INSET, y + 25, w - INSET * 2, 16, accent);
        this.done = new FlatButton(x + w - INSET - 60, y + h - INSET - 16, 60, 16, Component.translatable("gui.done"), button -> closed = true, accent, true);
        search.setMaxLength(256);
        search.setFocused(true);
        search.setResponder(value -> filter());
        filter();
        layoutRows();
        if (!multiple) {
            for (int i = 0; i < filtered.size(); i++) {
                if (selected.test(filtered.get(i).value())) {
                    cursor = i;
                    scroller.jumpTo(i * rowHeight - (listBottom() - listTop() - rowHeight) / 2.0);
                }

            }

        }

    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private int listTop() {
        return y + 45;
    }

    private int listBottom() {
        return y + h - INSET - 16 - 5;
    }

    private void layoutRows() {
        scroller.layout(listTop(), listBottom(), x + w, filtered.size() * rowHeight);
    }

    private int listRight() {
        return x + w - (scroller.scrollable() ? SCROLLBAR_ZONE : 4);
    }

    private int rowAt(double mouseX, double mouseY) {
        if (mouseX < x + 4 || mouseX >= listRight() || mouseY < listTop() || mouseY >= listBottom()) {
            return -1;
        }

        final int index = ((int) mouseY - listTop() + scroller.offset()) / rowHeight;
        return index < filtered.size() ? index : -1;
    }

    private void filter() {
        final String[] words = normalize(search.getValue()).trim().split("\\s+");
        final ArrayList<Option> matches = new ArrayList<>();
        for (int i = 0; i < options.size(); i++) {
            Option option = options.get(i);
            if (selectedOnly && !selected.test(option.value())) {
                continue;
            }

            boolean match = true;
            for (String word : words) if (!searchIndex.get(i).contains(word)) { match = false; break; }
            if (match) {
                matches.add(option);
            }

        }

        filtered = matches;
        cursor = 0;
        scroller.jumpTo(0);
    }

    private void moveCursor(int steps) {
        cursor = Mth.clamp(cursor + steps, 0, Math.max(0, filtered.size() - 1));
        scroller.reveal(cursor * rowHeight, (cursor + 1) * rowHeight);
    }

    private void activate(int index) {
        if (index < 0 || index >= filtered.size()) {
            return;
        }

        final String value = filtered.get(index).value();
        final boolean wasSelected = selected.test(value);

        choose.accept(value);

        if (multiple) {
            selectedCount += selected.test(value) == wasSelected ? 0 : wasSelected ? -1 : 1;
        }

        playClickSound();
        if (!multiple) {
            closed = true;
        }
        else if (selectedOnly) {
            filter();
        }

    }

    @Override
    public boolean closed() {
        return closed;
    }

    @Override
    public int backdrop() {
        return 0x90000000;
    }

    @Override
    public void render(GuiGraphics graphics, int mx, int my, float delta) {
        graphics.pose().pushPose();

        graphics.pose().translate(0, 0, 450);

        frame(graphics, x, y, x + w, y + h, opaque(SURFACE), opaque(FIELD_BORDER), 2);
        graphics.drawString(client.font, title, x + INSET + 1, y + 10, opaque(TEXT), false);

        search.render(graphics, mx, my, delta);
        if (search.getValue().isEmpty()) {
            graphics.drawString(client.font, Component.translatable("tooltipoverhaul.config.frames.search"), search.getX() + SearchBox.TEXT_PADDING, search.getY() + 4, opaque(TEXT_FAINT), false);
        }

        layoutRows();

        ConfigMotion.enableScissor(graphics, x + 1, listTop(), x + w - 1, listBottom());
        final int hovered = rowAt(mx, my);
        final int first = scroller.offset() / rowHeight;
        for (int i = first; i < Math.min(filtered.size(), first + (listBottom() - listTop()) / rowHeight + 2); i++) {
            renderRow(graphics, filtered.get(i), listTop() + i * rowHeight - scroller.offset(), i == hovered || i == cursor);
        }

        if (filtered.isEmpty()) {
            final Component empty = Component.translatable("tooltipoverhaul.config.frames.search_empty");
            graphics.drawString(client.font, empty, x + (w - client.font.width(empty)) / 2, (listTop() + listBottom() - client.font.lineHeight) / 2, opaque(TEXT_MUTED), false);
        }

        // Above the icons which are drawn closer to the screen
        graphics.pose().pushPose();

        graphics.pose().translate(0, 0, 250);
        scroller.render(graphics, x + 1, x + w - 1, mx, my);

        graphics.pose().popPose();

        graphics.disableScissor();

        final Component count = multiple ? Component.translatable("tooltipoverhaul.config.frames.items_selected", selectedCount) : Component.literal(Integer.toString(filtered.size()));
        filterHoverAnimation = approach(filterHoverAnimation, multiple && overFooter(mx, my) && !done.isMouseOver(mx, my) ? 1f : 0f, 16f);
        graphics.drawString(client.font, count, x + INSET + 1, done.getY() + 4, opaque(selectedOnly ? accent : mixRgb(TEXT_MUTED, TEXT_SOFT, filterHoverAnimation)), false);
        done.render(graphics, mx, my, delta);

        graphics.pose().popPose();
    }

    private void renderRow(GuiGraphics graphics, Option option, int top, boolean lit) {
        final int left = x + 4;
        final int right = listRight();
        final boolean enabled = selected.test(option.value());
        final float hover = approach(hoverAnimations.getOrDefault(option, 0f), lit ? 1f : 0f, lit ? 20f : 10f);
        final float check = approach(checkAnimations.getOrDefault(option, enabled ? 1f : 0f), enabled ? 1f : 0f, 22f);
        hoverAnimations.put(option, hover);
        checkAnimations.put(option, check);

        if (hover > 0.01f) {
            rounded(graphics, left, top, right, top + rowHeight, withAlpha(0xFFFFFF, (int) (0x0C * hover)), 1);
        }

        int textX = left + 5;
        if (multiple) {
            renderCheckbox(graphics, textX, top + (rowHeight - 9) / 2, check);
            textX += 14;
        }

        if (option.framePreview() != null) {
            renderFramePreview(graphics, option, textX, top + (rowHeight - PREVIEW_SIZE) / 2);
            textX += PREVIEW_SIZE + 7;
        }
        else {
            renderIcon(graphics, option.icon(), textX, top + (rowHeight - 16) / 2);
            textX += 22;
        }

        final int textRight = right - (multiple ? 5 : 16);
        final int textY = top + (rowHeight - client.font.lineHeight * 2 - 2) / 2 + 1;
        graphics.drawString(client.font, ellipsize(client.font, option.label(), textRight - textX), textX, textY, opaque(mixRgb(mixRgb(TEXT_LABEL, TEXT, hover), 0xFFFFFF, check)), false);
        graphics.drawString(client.font, ellipsize(client.font, option.detail(), textRight - textX), textX, textY + client.font.lineHeight + 2, opaque(mixRgb(0x66666D, 0x7E7E86, hover)), false);

        if (!multiple && enabled) {
            PixelIcon.CHECK.draw(graphics, right - 6 - PixelIcon.CHECK.width, top + (rowHeight - PixelIcon.CHECK.height) / 2, opaque(accent));
        }

    }

    private void renderCheckbox(GuiGraphics graphics, int left, int top, float check) {
        frame(graphics, left, top, left + 9, top + 9, opaque(mixRgb(INPUT, accent, 0.25f * check)), opaque(mixRgb(FIELD_BORDER_HOVER, accent, check)), 1);
        if (check > 0.02f) {
            final int inset = Math.round((1f - check) * 3.5f);
            graphics.fill(left + 1 + inset, top + 1 + inset, left + 8 - inset, top + 8 - inset, opaque(accent));
        }

        if (check > 0.6f) {
            PixelIcon.CHECK.draw(graphics, left + 2, top + 3, withAlpha(onAccent(accent), (int) (0xFF * (check - 0.6f) / 0.4f)));
        }

    }

    private void renderIcon(GuiGraphics graphics, ItemStack icon, int left, int top) {
        if (icon.isEmpty() || brokenIcons.contains(icon.getItem()) || ConfigMotion.isTooFaint(icon)) {
            return;
        }

        final PoseStack.Pose savedPose = graphics.pose().last();
        try {
            graphics.renderItem(icon, left, top);
        }
        catch (RuntimeException ignored) {
            brokenIcons.add(icon.getItem());
        }
        finally {
            while (graphics.pose().last() != savedPose && !graphics.pose().clear()) {
                graphics.pose().popPose();
            }

        }

    }

    private boolean overFooter(double mx, double my) {
        return mx >= x && mx < x + w && my >= listBottom() && my < y + h;
    }

    private void renderFramePreview(GuiGraphics graphics, Option option, int px, int py) {
        final FramePreview preview = option.framePreview();
        if (preview == null || brokenTextures.contains(preview.texture())) {
            return;
        }

        final int size = PREVIEW_SIZE;
        final DefaultOverlay.OverlayTexture overlay = DefaultOverlay.textureOf(preview.texture());
        final int frameWidth = Math.max(1, Math.min(overlay.sheet().frameWidth(), preview.width()));
        final int frameHeight = overlay.sheet().frameHeight();
        final int frameOffset = overlay.currentFrame() * frameHeight;
        final int drawWidth = frameWidth >= frameHeight ? size : Math.max(1, size * frameWidth / frameHeight);
        final int drawHeight = frameHeight >= frameWidth ? size : Math.max(1, size * frameHeight / frameWidth);

        rounded(graphics, px, py, px + size, py + size, opaque(INPUT), 1);
        renderIcon(graphics, option.icon(), px + (size - 16) / 2, py + (size - 16) / 2);

        graphics.pose().pushPose();

        graphics.pose().translate(0, 0, 200);
        try {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            graphics.blit(preview.texture(), px + (size - drawWidth) / 2, py + (size - drawHeight) / 2, drawWidth, drawHeight, 0, frameOffset, frameWidth, frameHeight, preview.width(), preview.height());
        }
        catch (RuntimeException ignored) {
            brokenTextures.add(preview.texture());
        }

        graphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx < x || mx >= x + w || my < y || my >= y + h) {
            closed = true;
            return true;
        }

        if (button != 0) {
            return true;
        }

        if (done.mouseClicked(mx, my, button) || scroller.mouseClicked(mx, my)) {
            return true;
        }

        final int row = rowAt(mx, my);
        if (row >= 0) {
            cursor = row;
            activate(row);
        }
        else if (multiple && overFooter(mx, my)) {
            selectedOnly = !selectedOnly;
            filter();
            playClickSound();
        }
        else {
            search.mouseClicked(mx, my, button);
        }

        search.setFocused(true);

        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        return scroller.mouseDragged(mouseY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        scroller.mouseReleased();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroller.scrollBy(-delta * rowHeight * 2);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            closed = true;
        }
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            activate(cursor);
        }
        else if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            moveCursor(key == GLFW.GLFW_KEY_UP ? -1 : 1);
        }
        else if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            final int page = Math.max(1, (listBottom() - listTop()) / rowHeight);
            moveCursor(key == GLFW.GLFW_KEY_PAGE_UP ? -page : page);
        }
        else {
            search.keyPressed(key, scan, mods);
        }

        return true;
    }

    @Override
    public boolean charTyped(char chr, int mods) {
        search.charTyped(chr, mods);
        return true;
    }

    @Override
    public void tick() {
        search.tick();
    }

    record FramePreview(
            ResourceLocation texture,
            int width,
            int height
    ) {
        ;;
    }

    record Option(
            String value,
            String label,
            String detail,
            ItemStack icon,
            FramePreview framePreview
    ) {

        Option(String value, String label, String detail, ItemStack icon) {
            this(value, label, detail, icon, null);
        }

        String searchText() {
            return normalize(label + " " + value + " " + detail);
        }

    }

}