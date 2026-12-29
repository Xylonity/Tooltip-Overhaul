package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.client.util.Palette;
import dev.xylonity.tooltipoverhaul.config.ConfigManager;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.config.parser.ConfigColorParser;
import dev.xylonity.tooltipoverhaul.config.wrapper.AutoConfig;
import dev.xylonity.tooltipoverhaul.config.wrapper.ConfigEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.colorEntries;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.formatHex;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

public class TooltipOverhaulConfigScreen extends AbstractConfigScreen {

    private final Class<?> configClass;
    private final AutoConfig meta;

    private ConfigPanel panel;
    private ConfigCategorySidebar sidebar;
    private SearchBox searchBox;
    private FlatButton resetButton;

    private ConfigEntryRow pickerRow = null;
    private int pickerPartIndex = -1;

    private int framesX;
    private float searchAnim;
    private float changesAnim;
    private int shownChanges;

    private final Map<Field, Object> snapshot = new LinkedHashMap<>();

    // Preserved across resizes so the screen rebuilds in the same state
    private String selectedCategory = null;
    private String searchQuery = "";

    // Category each config screen was last left on
    private static final Map<Class<?>, String> REMEMBERED_CATEGORIES = new HashMap<>();

    public TooltipOverhaulConfigScreen(Screen parent, Class<?> configClass) {
        super(Component.literal(resolveTitle(configClass)), parent, accentFor(configClass));
        this.configClass = configClass;
        this.meta = configClass.getAnnotation(AutoConfig.class);
        if (TooltipsConfig.REMEMBER_LAST_PAGE) {
            selectedCategory = REMEMBERED_CATEGORIES.get(configClass);
        }

        takeSnapshot();
    }

    private static int accentFor(Class<?> configClass) {
        final AutoConfig config = configClass.getAnnotation(AutoConfig.class);
        return config != null ? config.accentColor() : DEFAULT_ACCENT;
    }

    private void takeSnapshot() {
        for (Field field : configClass.getDeclaredFields()) {
            if (field.getAnnotation(ConfigEntry.class) == null) {
                continue;
            }

            field.setAccessible(true);
            try {
                snapshot.put(field, field.get(null));
            }
            catch (Exception ignored) {
                ;;
            }

        }

    }

    private void restoreSnapshot() {
        for (Map.Entry<Field, Object> entry : snapshot.entrySet()) {
            try {
                ConfigManager.setPrimitive(entry.getKey(), entry.getValue());
            }
            catch (Exception ignored) {
                ;;
            }

        }

        Palette.reload();
    }

    @Override
    protected void initScreen() {
        final int panelTop = HEADER_HEIGHT + 6;
        final int panelBottom = this.height - FOOTER_HEIGHT;

        final List<Field> entryFields = new ArrayList<>();
        final Map<String, Integer> categoryCounts = new LinkedHashMap<>();
        for (Field field : configClass.getDeclaredFields()) {
            final ConfigEntry entry = field.getAnnotation(ConfigEntry.class);
            if (entry == null) {
                continue;
            }

            field.setAccessible(true);
            entryFields.add(field);
            categoryCounts.merge(entry.category().trim(), 1, Integer::sum);
        }

        final boolean hasSidebar = categoryCounts.size() >= 2;
        final int sidebarWidth = hasSidebar ? ConfigCategorySidebar.preferredWidth(categoryCounts, entryFields.size(), this.width / 4) : 0;
        final int panelLeft = hasSidebar ? MARGIN + sidebarWidth + 8 : MARGIN;

        final int formTop = panelTop + (hasSidebar ? 0 : 24);
        this.panel = new ConfigPanel(panelLeft, formTop, this.width - panelLeft - MARGIN, Math.max(0, panelBottom - formTop), accent, modals);
        this.panel.setSwatchClickListener(this::openColorPicker);

        if (hasSidebar) {
            this.sidebar = new ConfigCategorySidebar(MARGIN, panelTop, sidebarWidth,
                    Math.max(0, panelBottom - panelTop - 24), accent, categoryCounts, entryFields.size(),
                    key -> {
                        selectedCategory = key;
                        panel.setCategory(key);
                    });

            this.sidebar.setSelectedKey(selectedCategory);
            this.addRenderableWidget(this.sidebar);
        }
        else {
            this.sidebar = null;
            this.selectedCategory = null;
        }

        this.addRenderableWidget(this.panel);

        addRenderableWidget(new FlatButton(MARGIN, hasSidebar ? panelBottom - 18 : panelTop,
                hasSidebar ? sidebarWidth : 100, 18, Component.translatable("tooltipoverhaul.config.global_preview"), button -> {
            panel.applyToFields();
            Palette.reload();
            modals.open(new GlobalPreviewModal(width, height, accent));
        }, accent));

        final int searchWidth = Math.min(200, this.width / 3);
        final int searchX = this.width - searchWidth - MARGIN;
        final int searchY = (HEADER_HEIGHT - 16) / 2 - 1;

        final int framesWidth = this.font.width(I18n.get("tooltipoverhaul.config.custom_frames")) + 16;
        framesX = searchX - framesWidth - 6;
        addRenderableWidget(new FlatButton(framesX, searchY, framesWidth, 16, Component.translatable("tooltipoverhaul.config.custom_frames"),
                button -> {
                        panel.applyToFields();
                        minecraft.setScreen(FrameSourceScreen.editorOrSelector(this, accent));
                    },
                accent));

        this.searchBox = new SearchBox(this.font, searchX, searchY, searchWidth, 16, accent);
        this.searchBox.setResponder(q -> {
            searchQuery = q;
            if (this.panel != null) {
                this.panel.setQuery(q);
            }

            if (this.sidebar != null) {
                this.sidebar.setDimmed(!q.isBlank());
            }

        });

        this.addRenderableWidget(this.searchBox);

        for (final Field field : entryFields) {
            this.panel.addEntry(field, field.getAnnotation(ConfigEntry.class), snapshot.get(field));
        }

        this.panel.setCategory(selectedCategory);
        if (!searchQuery.isEmpty()) {
            this.searchBox.setValue(searchQuery);
        }

        resetButton = addCenteredFooterButtons(90,
                new FooterAction(CommonComponents.GUI_DONE, () -> {
                    panel.applyToFields();
                    ConfigManager.save(configClass);
                    returnToParent();
                }, true),
                new FooterAction(Component.translatable("tooltipoverhaul.config.cancel"), () -> {
                    restoreSnapshot();
                    returnToParent();
                }, false),
                new FooterAction(Component.translatable("tooltipoverhaul.config.reset_all"), this::confirmResetAll, false)).get(2);
    }

    private void confirmResetAll() {
        final int count = panel.countResettable();
        modals.open(new ConfirmModal(width, height, accent, Component.translatable("tooltipoverhaul.config.reset_title"),
                Component.translatable(count == 1 ? "tooltipoverhaul.config.reset_message_single" : "tooltipoverhaul.config.reset_message", count),
                Component.translatable("tooltipoverhaul.config.reset_all"), panel::resetAllToDefault));
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        if (panel != null) {
            panel.applyToFields();
        }

        super.resize(minecraft, width, height);
    }

    @Override
    protected void tickScreen() {
        if (searchBox != null) {
            searchBox.tick();
        }

        if (panel != null) {
            panel.tickPanel();
        }

        super.tickScreen();
    }

    @Override
    protected boolean handleKeyPressed(int key, int scancode, int modifiers) {
        if (key == GLFW.GLFW_KEY_F && hasControlDown() && searchBox != null) {
            this.setFocused(searchBox);
            searchBox.setFocused(true);
            return true;
        }

        if (key == GLFW.GLFW_KEY_ESCAPE && panel != null && panel.releaseEditing()) {
            return true;
        }

        return super.handleKeyPressed(key, scancode, modifiers);
    }

    @Override
    protected boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (panel != null && !panel.isMouseOver(mouseX, mouseY)) {
            panel.releaseEditing();
        }

        return super.handleMouseClicked(mouseX, mouseY, button);
    }

    private void openColorPicker(ConfigEntryRow row, int partIndex, ConfigPopup.Anchor anchor) {
        if (!(row.widget instanceof EditBox box)) {
            return;
        }

        if (partIndex == ConfigEntryRow.CATALOG_HIT) {
            final String current = box.getValue().trim();
            modals.open(new SelectionPopup(this.width, this.height, Component.translatable("tooltipoverhaul.config.frames.frame_catalog"), FrameEditorScreen.frameCatalogOptions(current), current::equals, box::setValue, false, accent));
            playClickSound();
            return;
        }

        int initial = 0xFFFFFFFF;
        final List<String> parts = colorEntries(box.getValue());
        if (partIndex >= 0 && partIndex < parts.size()) {
            initial = ConfigColorParser.parseColor(parts.get(partIndex));
        }

        pickerRow = row;
        pickerPartIndex = partIndex;
        modals.open(new ColorLevelPicker(anchor, accent, initial, false, argb -> applyPickedColor(pickerRow, pickerPartIndex, argb)));

        playClickSound();
    }

    private void applyPickedColor(ConfigEntryRow row, int partIndex, int argb) {
        if (row == null || !(row.widget instanceof EditBox box)) {
            return;
        }

        final List<String> parts = colorEntries(box.getValue());
        if (partIndex < 0 || partIndex >= parts.size()) {
            return;
        }

        parts.set(partIndex, formatHex(argb, false));
        box.setValue(String.join(", ", parts));
    }

    @Override
    public void onClose() {
        panel.applyToFields();
        ConfigManager.save(configClass);
        returnToParent();
    }

    @Override
    public void removed() {
        REMEMBERED_CATEGORIES.put(configClass, selectedCategory);
        super.removed();
    }

    @Override
    protected int titleX() {
        return sidebar != null ? super.titleX() : MARGIN + FORM_PADDING + ConfigFormEntry.TEXT_INSET;
    }

    @Override
    protected int titleRight() {
        return framesX - 12;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderScreenShell(graphics, meta != null ? meta.description() : "");
        renderHeaderInfo(graphics);

        if (panel != null) {
            resetButton.active = panel.countResettable() > 0;
        }

        // Nothing underneath reacts to the cursor while a modal is open
        final boolean blocked = modals.isOpen();
        super.render(graphics, blocked ? -10000 : mouseX, blocked ? -10000 : mouseY, partialTick);

        renderModifiedCounter(graphics);

        if (panel != null && !blocked) {
            panel.renderPendingTooltip(graphics, font, width, height);
        }

        renderModalLayer(graphics, mouseX, mouseY, partialTick);

    }

    private void renderHeaderInfo(GuiGraphics graphics) {
        if (panel == null) {
            return;
        }

        searchAnim = approach(searchAnim, searchQuery.isBlank() ? 0f : 1f, 14f);

        final int count = panel.visibleCount();
        final String results = I18n.get(count == 1 ? "tooltipoverhaul.config.result" : "tooltipoverhaul.config.results", count);
        drawRising(graphics, font, results, width - MARGIN - font.width(results), searchBox.getY() + searchBox.getHeight() + 4, TEXT_MUTED, searchAnim);
    }

    private void renderModifiedCounter(GuiGraphics graphics) {
        if (panel == null) {
            return;
        }

        // Keeps the last count while it fades out
        final int modified = panel.countModified();
        if (modified > 0) {
            shownChanges = modified;
        }

        changesAnim = approach(changesAnim, modified > 0 ? 1f : 0f, 12f);
        if (changesAnim < 0.03f) {
            return;
        }

        final String text = I18n.get(shownChanges == 1 ? "tooltipoverhaul.config.change" : "tooltipoverhaul.config.changes", shownChanges);
        graphics.pose().pushPose();
        graphics.pose().translate((1f - changesAnim) * 6f, 0f, 0f);
        graphics.drawString(font, text, width - MARGIN - font.width(text) + 1, height - FOOTER_BUTTONS + 5, withAlpha(TEXT_MUTED, (int) (0xFF * changesAnim)), false);
        graphics.pose().popPose();
    }

}
