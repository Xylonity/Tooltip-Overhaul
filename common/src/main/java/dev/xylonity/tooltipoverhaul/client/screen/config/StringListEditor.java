package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.approach;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.ease;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.mixRgb;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

/// Edits a comma separated list with one text field per value
final class StringListEditor extends ConfigPopup {

    private static final int ROW = 20;
    private static final int ADD = 16;
    private static final int REMOVE = 14;
    private static final int VISIBLE_ROWS = 7;

    private final List<Row> rows = new ArrayList<>();
    private final Consumer<String> update;
    private final ConfigScroll.Scroller scroller = new ConfigScroll.Scroller();
    private @Nullable Row focused;
    private float addHoverAnimation;

    private int listTop;
    private int listBottom;

    StringListEditor(Anchor anchor, int accent, String initial, Consumer<String> update) {
        super(anchor, accent);
        this.update = update;
        for (final String part : initial.split(",")) {
            if (!part.isBlank()) {
                addRow(part.trim(), openedAt + Math.min(rows.size(), 8) * 18L);
            }

        }

        if (rows.isEmpty()) {
            focus(addRow("", openedAt));
        }

    }

    private Row addRow(String text, long appearAt) {
        final StyledEditBox box = new StyledEditBox(font, 0, 0, 100, 16, Component.empty(), accent);
        box.setMaxLength(256);
        box.setValue(text);
        box.setResponder(changed -> sync());

        final Row row = new Row(box, appearAt);
        rows.add(row);

        return row;
    }

    private void addAndFocus() {
        focus(addRow("", Util.getMillis()));
        scroller.jumpTo(rows.size() * ROW);
    }

    private void remove(Row row) {
        final int index = rows.indexOf(row);
        rows.remove(row);
        if (row == focused) {
            focus(rows.isEmpty() ? null : rows.get(Math.max(0, index - 1)));
        }

        sync();
    }

    private void focus(@Nullable Row row) {
        for (final Row other : rows) {
            other.box.setFocused(other == row);
        }

        focused = row;
        final int index = rows.indexOf(row);
        if (index >= 0) {
            scroller.reveal(index * ROW, (index + 1) * ROW);
        }

    }

    private void sync() {
        update.accept(rows.stream().map(row -> row.box.getValue().trim()).filter(value -> !value.isEmpty()).collect(Collectors.joining(", ")));
    }

    @Override
    protected int desiredWidth() {
        return 200;
    }

    @Override
    protected int desiredHeight() {
        return PADDING * 2 + Math.min(rows.size(), VISIBLE_ROWS) * ROW + ADD + 1;
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, int top, int bottom) {
        listTop = top + PADDING;
        listBottom = bottom - PADDING - ADD - 1;
        scroller.layout(listTop, listBottom, x + width + 2, rows.size() * ROW);

        final int left = x + PADDING;
        final int right = x + width - PADDING - (scroller.scrollable() ? 5 : 0);
        final long now = Util.getMillis();

        ConfigMotion.enableScissor(graphics, x + 1, listTop, x + width - 1, listBottom);

        for (int i = 0; i < rows.size(); i++) {
            final Row row = rows.get(i);
            final int y = listTop + i * ROW - scroller.offset();
            row.box.setX(left);
            row.box.setY(y + 2);
            row.box.setWidth(right - REMOVE - 4 - left);
            if (y + ROW < listTop || y > listBottom) {
                continue;
            }

            // New values slide in from the left
            graphics.pose().pushPose();
            graphics.pose().translate((1f - ease((now - row.appearAt) / 200f)) * -6f, 0f, 0f);
            row.box.render(graphics, mouseX, mouseY, 0f);

            final int removeX = right - REMOVE;
            final int removeY = y + (ROW - REMOVE) / 2;
            row.removeHover = approach(row.removeHover, overRemove(row, mouseX, mouseY) ? 1f : 0f, 18f);
            frame(graphics, removeX, removeY, right, removeY + REMOVE, opaque(mixRgb(FIELD, mixRgb(FIELD, ERROR, 0.35f), row.removeHover)), opaque(mixRgb(FIELD_BORDER, ERROR, row.removeHover * 0.8f)), 1);
            PixelIcon.CLEAR.draw(graphics, removeX + (REMOVE - PixelIcon.CLEAR.width) / 2, removeY + (REMOVE - PixelIcon.CLEAR.height) / 2, opaque(mixRgb(0x8A8A92, 0xFFFFFF, row.removeHover)));
            graphics.pose().popPose();
        }

        scroller.render(graphics, x + 1, right, mouseX, mouseY);
        graphics.disableScissor();

        renderAdd(graphics, left, listBottom + 1, mouseX, mouseY);
    }

    private void renderAdd(GuiGraphics graphics, int left, int top, int mouseX, int mouseY) {
        final int right = x + width - PADDING;
        final boolean hovered = isInside(mouseX, mouseY) && mouseY >= top;
        addHoverAnimation = approach(addHoverAnimation, hovered ? 1f : 0f, 18f);
        rounded(graphics, left, top, right, top + ADD, withAlpha(0xFFFFFF, (int) (0x0C * addHoverAnimation)), 1);

        PixelIcon.PLUS.draw(graphics, left + 5, top + (ADD - PixelIcon.PLUS.height) / 2, opaque(mixRgb(accent, 0xFFFFFF, addHoverAnimation * 0.4f)));
        graphics.drawString(font, I18n.get("tooltipoverhaul.config.add"), left + 10 + PixelIcon.PLUS.width, top + (ADD - font.lineHeight) / 2 + 1, opaque(mixRgb(TEXT_DIM, 0xFFFFFF, addHoverAnimation)), false);
    }

    private boolean overRemove(Row row, double mouseX, double mouseY) {
        final int removeX = row.box.getX() + row.box.getWidth() + 4;
        final int removeY = row.box.getY() + 1;
        return mouseX >= removeX && mouseX < removeX + REMOVE && mouseY >= removeY && mouseY < removeY + REMOVE && mouseY >= listTop && mouseY < listBottom;
    }

    @Override
    protected void contentClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || scroller.mouseClicked(mouseX, mouseY)) {
            return;
        }

        if (mouseY > listBottom) {
            playClickSound();
            addAndFocus();
            return;
        }

        for (final Row row : rows) {
            if (overRemove(row, mouseX, mouseY)) {
                playClickSound();
                remove(row);
                return;
            }

            if (row.box.isMouseOver(mouseX, mouseY)) {
                focus(row);
                row.box.mouseClicked(mouseX, mouseY, button);
                return;
            }

        }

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
        scroller.scrollBy(-delta * ROW);
        return true;
    }

    @Override
    protected void contentKeyPressed(int key, int scanCode, int modifiers) {
        final boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (focused == null) {
            if (enter) {
                addAndFocus();
            }

            return;
        }

        final int index = rows.indexOf(focused);
        if ((enter || key == GLFW.GLFW_KEY_DOWN) && index < rows.size() - 1) {
            focus(rows.get(index + 1));
        }
        else if (enter && focused.box.getValue().isBlank()) {
            close();
        }
        else if (enter) {
            addAndFocus();
        }
        else if (key == GLFW.GLFW_KEY_UP && index > 0) {
            focus(rows.get(index - 1));
        }
        else if (key == GLFW.GLFW_KEY_BACKSPACE && focused.box.getValue().isEmpty()) {
            remove(focused);
        }
        else {
            focused.box.keyPressed(key, scanCode, modifiers);
        }

    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        return focused != null && focused.box.charTyped(character, modifiers);
    }

    @Override
    public void tick() {
        for (final Row row : rows) {
            row.box.tick();
        }

    }

    private static final class Row {

        final StyledEditBox box;
        final long appearAt;
        float removeHover;

        Row(StyledEditBox box, long appearAt) {
            this.box = box;
            this.appearAt = appearAt;
        }

    }

}