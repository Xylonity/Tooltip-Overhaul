package dev.xylonity.tooltipoverhaul.client.screen.config;

import com.mojang.blaze3d.platform.NativeImage;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameLoader;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameManager;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameSource;
import dev.xylonity.tooltipoverhaul.client.frame.FrameTemplates;
import dev.xylonity.tooltipoverhaul.client.style.preview.PreviewPanelDecorations;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.config.parser.ConfigColorParser;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.util.*;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigMotion.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.screen.config.FrameFieldSchema.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.*;

/**
 * Visual editor shared by user, mod and resourcepack custom frame values
 */
public class FrameEditorScreen extends AbstractConfigScreen {

    private static final int MAX_LIST_COLORS = 3;

    private final FrameEditorDocument document;
    private final FrameEditorHistory history;
    private final CustomFrameSource source;
    private final JsonObject root;
    private final List<JsonObject> frameEntries;
    private final List<JsonObject> templateEntries;
    private List<JsonObject> entries;
    private boolean editingTemplates;
    private String searchQuery = "";
    private String validationError = "";
    private int selected = -1;
    private boolean dirty = false;
    private long nextDraftSaveAt;
    private String draftError = "";
    private final boolean loadFailed;

    private final List<FieldRow> rows = new ArrayList<>();
    private final List<FieldRow> visibleRows = new ArrayList<>();
    private double formScroll = 0;
    private @Nullable ConfigNavigationList<JsonObject> entryList;
    private @Nullable SearchBox searchBox;
    private @Nullable EditBox focusedBox = null;

    private final ConfigThreePaneLayout panelLayout = new ConfigThreePaneLayout(MARGIN, 8, HEADER_HEIGHT + 6,
            FOOTER_HEIGHT + 22, FOOTER_HEIGHT, 130, 96, 220, 140);

    private boolean draggingListSplitter = false;
    private boolean draggingPreviewSplitter = false;
    private float listSplitterAnimation;
    private float previewSplitterAnimation;
    private @Nullable ConfigIconButton createEntryButton = null;
    private @Nullable ConfigIconButton cloneEntryButton = null;
    private @Nullable ConfigIconButton deleteEntryButton = null;
    private @Nullable ConfigIconButton libraryEntryButton = null;
    private @Nullable FlatButton discardButton = null;

    private final FramePreviewPanel previewPanel = new FramePreviewPanel(accent);

    // Scrollbar dragging
    private boolean draggingFormBar = false;
    private float formBarAnimation;
    private double barDragOffset = 0;

    // Field and color index the open picker writes into
    private @Nullable FieldRow pickerRow = null;
    private int pickerPartIndex = -1;

    // Field help tooltip
    private @Nullable FieldRow hoveredRow = null;

    private boolean swatchHintHovered;
    private long hoveredRowSince = 0;
    private int hoverMouseX;
    private int hoverMouseY;

    private long formRevealAt = -1L;
    private long savedFlashAt = 0;

    private static final String[] BOOL_OPTIONS = { "inherit", "true", "false" };
    private static final Set<String> TEMPLATE_HIDDEN_FIELDS = Set.of("items", "tags", "namespace", "rarity", "priority", "createTemplate");

    private final ConfigSectionTabs sectionTabs = new ConfigSectionTabs(accent);

    // Where the editor was left the last time it closed
    private static @Nullable ResourceLocation rememberedSource = null;
    private static boolean rememberedTemplates = false;
    private static int rememberedSelected = -1;
    private static @Nullable String rememberedSection = null;
    private static double rememberedScroll = 0;

    public FrameEditorScreen(Screen parent, int accent) {
        this(parent, accent, CustomFrameLoader.discoverSources(Minecraft.getInstance().getResourceManager(), TooltipOverhaul.PLATFORM.getConfigPath()).get(0));
    }

    public FrameEditorScreen(Screen parent, int accent, CustomFrameSource source) {
        super(Component.literal("Tooltip Overhaul"), parent, accent);
        this.source = source;
        this.document = new FrameEditorDocument(source);
        this.root = document.root();
        this.frameEntries = document.frames();
        this.templateEntries = document.templates();
        this.entries = frameEntries;
        this.loadFailed = document.loadFailed();
        this.history = new FrameEditorHistory(document.snapshot());

        updateDirty();

        if (TooltipsConfig.REMEMBER_LAST_PAGE && source.location().equals(rememberedSource)) {
            editingTemplates = rememberedTemplates;
            entries = editingTemplates ? templateEntries : frameEntries;
            select(rememberedSelected);
            sectionTabs.select(rememberedSection);
            rebuildVisibleRows();
            formScroll = rememberedScroll;
        }
        else if (!entries.isEmpty()) {
            select(0);
        }

    }

    private void rememberPage() {
        rememberedSource = source.location();
        rememberedTemplates = editingTemplates;
        rememberedSelected = selected;
        rememberedSection = sectionTabs.selected();
        rememberedScroll = formScroll;
    }

    private void save() {
        if (loadFailed) {
            return;
        }

        String error = document.save();
        if (error != null) {
            validationError = error;
            return;
        }

        validationError = "";
        dirty = false;
        draftError = "";
        savedFlashAt = Util.getMillis();
        CustomFrameManager.reset();
        CustomFrameManager.initialize();
    }

    private void syncRoot() {
        document.syncRoot();
    }

    private JsonObject selectedEntry() {
        return selected >= 0 && selected < entries.size() ? entries.get(selected) : null;
    }

    private void extractTemplate() {
        if (editingTemplates || selectedEntry() == null) {
            return;
        }

        applyFocused();
        JsonObject entry = selectedEntry();
        String name = uniqueTemplateName("style");

        final JsonObject style = FrameTemplates.styleOf(entry);
        for (String key : new ArrayList<>(style.keySet())) {
            entry.remove(key);
        }

        style.addProperty("name", name);
        templateEntries.add(style);
        entry.addProperty("extends", name);

        markDirty(null);
        rebuildRows();
    }

    private String uniqueTemplateName(String base) {
        Set<String> names = new HashSet<>();
        for (JsonObject template : templateEntries) {
            if (template.has("name")) {
                names.add(template.get("name").getAsString());
            }

        }

        String name = base;
        for (int i = 2; names.contains(name); i++) {
            name = base + "_" + i;
        }

        return name;
    }

    private String[] templateOptions(JsonObject entry) {
        final List<String> names = new ArrayList<>(List.of("inherit"));
        for (JsonObject template : templateEntries) {
            if (template != entry && template.has("name")) {
                names.add(template.get("name").getAsString());
            }

        }

        if (entry.has("extends") && !names.contains(entry.get("extends").getAsString())) {
            names.add(entry.get("extends").getAsString());
        }

        return names.toArray(String[]::new);
    }

    private void moveEntry(int target) {
        if (selected < 0 || target == selected || target < 0 || target >= entries.size()) {
            return;
        }

        final int from = selected;
        final JsonObject entry = entries.remove(selected);
        entries.add(target, entry);
        selected = target;
        if (!editingTemplates) {
            for (int i = 0; i < entries.size(); i++) {
                entries.get(i).addProperty("priority", entries.size() - i);
            }

        }

        recordChange(from, null);

        refreshPreview();
    }

    private static int identityIndexOf(List<JsonObject> haystack, @Nullable JsonObject needle) {
        if (needle == null) {
            return -1;
        }

        for (int i = 0; i < haystack.size(); i++) {
            if (haystack.get(i) == needle) {
                return i;
            }

        }

        return -1;
    }

    private void refreshEntryList(boolean resetScroll) {
        if (entryList == null) {
            return;
        }

        entryList.setItems(entries);
        entryList.setReorderingEnabled(true);
        entryList.setSelectedIndex(selected);
        if (resetScroll) {
            entryList.resetScroll();
        }

    }

    private void select(int index) {
        selected = Mth.clamp(index, -1, entries.size() - 1);
        formRevealAt = -1L;
        formScroll = 0;
        focusedBox = null;
        modals.clear();
        previewPanel.resetViewAndAnimations();
        if (entryList != null) {
            entryList.setSelectedIndex(selected);
        }

        rebuildRows();
        refreshPreview();
    }

    private void markDirty(@Nullable String field) {
        recordChange(selected, field == null ? null : selected + "/" + field);
        refreshPreview();
    }

    private void recordChange(int selectedBefore, @Nullable String field) {
        history.record(document.snapshot(), editingTemplates, selectedBefore, selected, field);
        updateDirty();
    }

    private void updateDirty() {
        dirty = document.isFileChanged();
        if (!dirty) {
            final String error = document.deleteDraft();
            draftError = error == null ? "" : error;
        }

    }

    private void moveThroughHistory(boolean back) {
        applyFocused();

        final FrameEditorHistory.Step step = back ? history.undo() : history.redo();
        if (step == null) {
            return;
        }

        document.restore(step.state());
        updateDirty();

        if (step.templates() == editingTemplates && step.selected() == selected) {
            modals.clear();
            rebuildRows();
            refreshPreview();
        }
        else {
            showEntry(step.templates(), step.selected());
        }

        if (entryList != null) {
            entryList.setSelectedIndex(selected);
        }

        playClickSound();
    }

    private void showEntry(boolean templates, int index) {
        final boolean sameList = editingTemplates == templates;
        editingTemplates = templates;
        entries = templates ? templateEntries : frameEntries;
        if (!sameList) {
            refreshEntryList(true);
        }

        select(index);
        if (entryList != null) {
            entryList.revealSelected();
        }

    }

    private void confirmDiscard() {
        applyFocused();
        modals.open(new ConfirmModal(width, height, accent, Component.translatable("tooltipoverhaul.config.frames.discard_title"), Component.translatable("tooltipoverhaul.config.frames.discard_message"), Component.translatable("tooltipoverhaul.config.frames.discard"), this::discardChanges));
    }

    private void discardChanges() {
        final int before = selected;
        document.revertContent();
        validationError = "";
        select(entries.isEmpty() ? -1 : Math.max(0, selected));
        recordChange(before, null);
    }

    private void refreshPreview() {
        syncRoot();
        validationError = previewPanel.refresh(root, selectedEntry());
    }

    private ItemStack resolveListStack(JsonObject entry) {
        return previewPanel.stackFor(entry);
    }

    private int listLeft() {
        return panelLayout.left();
    }

    private int listTop() {
        return panelLayout.top();
    }

    private int listBottom() {
        return panelLayout.leftBottom();
    }

    private int listWidth() {
        return panelLayout.leftWidth();
    }

    private int previewWidth() {
        return panelLayout.rightWidth();
    }

    private int previewLeft() {
        return panelLayout.rightLeft();
    }

    private int formLeft() {
        return panelLayout.centerLeft();
    }

    private int formRight() {
        return panelLayout.centerRight();
    }

    private int listSplitterX() {
        return panelLayout.leftSplitter();
    }

    private int previewSplitterX() {
        return panelLayout.rightSplitter();
    }

    private boolean overListSplitter(double mouseX, double mouseY) {
        return panelLayout.overLeftSplitter(mouseX, mouseY);
    }

    private boolean overPreviewSplitter(double mouseX, double mouseY) {
        return panelLayout.overRightSplitter(mouseX, mouseY);
    }

    private void clampPanelWidths() {
        panelLayout.resize(width, height);
    }

    private int formTop() {
        return panelLayout.top();
    }

    private int formViewportTop() {
        return formTop() + 1;
    }

    /**
     * Space above the first row taken by the section tabs
     */
    private int formTopPad() {
        sectionTabs.layout(formLeft() + 1, formViewportTop() - (int) formScroll, formRight() - formLeft() - 2);
        return selectedEntry() == null || !sectionTabs.visible() ? FORM_PADDING : sectionTabs.height() + 3;
    }

    private int formRowsAnchor() {
        return formTop() + formTopPad() - (int) formScroll;
    }

    private int formBottom() {
        return panelLayout.contentBottom();
    }

    @Override
    protected void initScreen() {
        draggingListSplitter = false;
        draggingPreviewSplitter = false;
        clampPanelWidths();
        rebuildRows();
        entryList = createEntryList();
        entryList.revealSelected();

        discardButton = addCenteredFooterButtons(90,
                new FooterAction(Component.translatable("tooltipoverhaul.config.frames.save"), () -> {applyFocused();save();}, true),
                new FooterAction(Component.translatable("tooltipoverhaul.config.frames.discard"), this::confirmDiscard, false),
                new FooterAction(Component.translatable("tooltipoverhaul.config.frames.back"), this::onClose, false)
        ).get(1);

        final int manageY = listBottom() + 4;
        final int buttonWidth = Math.max(1, (listWidth() - 12) / 4);
        libraryEntryButton = addRenderableWidget(new ConfigIconButton(listLeft() + (buttonWidth + 4) * 3, manageY, buttonWidth, ConfigIconButton.Icon.TEMPLATES,
                Component.translatable("tooltipoverhaul.config.frames.templates_hint"), button -> {
            applyFocused();
            editingTemplates = !editingTemplates;
            entries = editingTemplates ? templateEntries : frameEntries;
            refreshEntryList(true);
            select(entries.isEmpty() ? -1 : 0);
        }));

        createEntryButton = addRenderableWidget(new ConfigIconButton(listLeft(), manageY, buttonWidth, ConfigIconButton.Icon.ADD,
                Component.translatable("tooltipoverhaul.config.frames.create"), button -> {
            JsonObject entry = new JsonObject();
            if (editingTemplates) {
                entry.addProperty("name", uniqueTemplateName("style"));
            }
            else {
                entry.add("items", new JsonArray());
            }

            final int before = selected;
            entries.add(entry);
            refreshEntryList(false);
            entryList.reveal();
            select(entries.size() - 1);
            recordChange(before, null);
        }));

        cloneEntryButton = addRenderableWidget(new ConfigIconButton(listLeft() + buttonWidth + 4, manageY, buttonWidth, ConfigIconButton.Icon.COPY,
                Component.translatable("tooltipoverhaul.config.frames.clone"), button -> {
            JsonObject entry = selectedEntry();
            if (entry != null) {
                final JsonObject copy = entry.deepCopy();
                copy.remove("id");
                if (editingTemplates) {
                    copy.addProperty("name", uniqueTemplateName(entry.get("name").getAsString()));
                }

                final int before = selected;
                entries.add(selected + 1, copy);
                refreshEntryList(false);
                entryList.reveal();
                select(selected + 1);
                recordChange(before, null);
            }

        }));

        deleteEntryButton = addRenderableWidget(new ConfigIconButton(listLeft() + (buttonWidth + 4) * 2, manageY, buttonWidth, ConfigIconButton.Icon.TRASH,
                Component.translatable("tooltipoverhaul.config.frames.delete"), button -> {
            if (selected >= 0 && selected < entries.size()) {
                final int before = selected;
                entries.remove(selected);
                refreshEntryList(false);
                select(Math.min(selected, entries.size() - 1));
                recordChange(before, null);
            }

        }));

        final int searchWidth = Math.min(200, this.width / 3);
        final int searchX = this.width - searchWidth - MARGIN;
        final int searchY = (HEADER_HEIGHT - 16) / 2 - 1;
        searchBox = new SearchBox(font, searchX, searchY, searchWidth, 16, accent);
        searchBox.setResponder(query -> {
            searchQuery = query;
            sectionTabs.setHidden(!query.isBlank());
            rebuildVisibleRows();
            formScroll = 0;
            formRevealAt = -1L;
            hoveredRow = null;
        });

        addRenderableWidget(searchBox);

        if (!searchQuery.isEmpty()) {
            searchBox.setValue(searchQuery);
        }

        sectionTabs.setHidden(!searchQuery.isBlank());
        layoutEntryButtons();

    }

    private ConfigNavigationList<JsonObject> createEntryList() {
        ConfigNavigationList.Adapter<JsonObject> adapter = new ConfigNavigationList.Adapter<>() {

            @Override
            public Component label(JsonObject entry, int index) {
                final int sourceIndex = identityIndexOf(entries, entry);
                return Component.literal(labelFor(entry, sourceIndex >= 0 ? sourceIndex : index));
            }

            @Override
            public int rowHeight(JsonObject entry, int index, int contentWidth) {
                final int textWidth = Math.max(4, contentWidth - 15 - leadingWidth(entry, index) - trailingWidth(entry, index));
                final int lines = Math.max(1, font.split(label(entry, index), textWidth).size());
                return Math.max(22, lines * (font.lineHeight + 1) + 8);
            }

            @Override
            public int leadingWidth(JsonObject entry, int index) {
                return 20;
            }

            @Override
            public int trailingWidth(JsonObject entry, int index) {
                final String count = targetCount(entry);
                return ConfigIconButton.Icon.ALIGN.width + (count.isEmpty() ? 0 : font.width(count) + 5);
            }

            @Override
            public boolean wrapLabel(JsonObject entry, int index) {
                return true;
            }

            @Override
            public void renderLeading(GuiGraphics graphics, JsonObject entry, int index, int x, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
                previewPanel.renderListIcon(graphics, entry, x, y + (rowHeight - 16) / 2, alpha / 255f);
            }

            @Override
            public void renderTrailing(GuiGraphics graphics, JsonObject entry, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
                ConfigIconButton.drawIcon(graphics, ConfigIconButton.Icon.ALIGN, right - ConfigIconButton.Icon.ALIGN.width, y + (rowHeight - ConfigIconButton.Icon.ALIGN.height) / 2, withAlpha(selected || hovered ? TEXT_DIM : TEXT_FAINT, alpha));

                final String count = targetCount(entry);
                if (!count.isEmpty()) {
                    graphics.drawString(font, count, right - ConfigIconButton.Icon.ALIGN.width - 5 - font.width(count), y + (rowHeight - font.lineHeight) / 2 + 1, withAlpha(selected ? TEXT_DIM : TEXT_FAINT, alpha), false);
                }

            }

        };
        ConfigNavigationList<JsonObject> list = new ConfigNavigationList<>(listLeft(), listTop(), listWidth(), listBottom() - listTop(), Component.translatable("tooltipoverhaul.config.frames.entries"),
                accent, entries, adapter, index -> {
            applyFocused();
            if (index >= 0 && index < entries.size()) {
                select(index);
            }

        }, (from, target) -> {
            moveEntry(target);
            rebuildRows();
        });

        list.setReorderingEnabled(true);
        list.setSelectedIndex(selected);

        return list;
    }

    private void layoutEntryButtons() {
        if (createEntryButton == null || cloneEntryButton == null || deleteEntryButton == null || libraryEntryButton == null) {
            return;
        }

        final int buttonWidth = Math.max(1, (listWidth() - 12) / 4);
        final int y = listBottom() + 4;
        final ConfigIconButton[] buttons = { createEntryButton, cloneEntryButton, deleteEntryButton, libraryEntryButton };
        for (int i = 0; i < buttons.length; i++) {
            buttons[i].setX(listLeft() + (buttonWidth + 4) * i);
            buttons[i].setY(y);
            buttons[i].setWidth(buttonWidth);
        }

    }

    private final class FieldRow extends ConfigFormEntry {

        final @Nullable FieldSpec spec;
        final @Nullable String section;
        final String containingSection;
        final String searchIndex;

        final @Nullable JsonObject entry;
        @Nullable ConfigIconButton replay;

        final List<int[]> swatchHits = new ArrayList<>();

        FieldRow(String section) {
            this.spec = null;
            this.section = section;
            this.containingSection = section;
            this.entry = null;
            this.searchIndex = normalizeSearch(section + " " + I18n.get("tooltipoverhaul.config.frames.section." + section));
            initialize(Component.empty(), "", null, section, FrameEditorScreen.this.accent, SECTION_HEIGHT);
        }

        FieldRow(FieldSpec spec, JsonObject entry, String containingSection) {
            super(Component.literal(fieldLabel(spec.key())), fieldDescription(spec.key()), null, spec.key(), FrameEditorScreen.this.accent);
            this.spec = spec;
            this.section = null;
            this.containingSection = containingSection;
            this.entry = entry;
            this.searchIndex = normalizeSearch(spec.key() + " " + fieldLabel(spec.key()) + " "
                    + fieldDescription(spec.key()) + " " + containingSection + " " + I18n.get("tooltipoverhaul.config.frames.section." + containingSection));

            if (spec.key().equals("createTemplate")) {
                this.widget = new FlatButton(0, 0, widgetWidth(), 18, Component.translatable("tooltipoverhaul.config.frames.extract_template"), button -> extractTemplate(), accent);
            }
            else if (spec.key().equals("specialEffect")) {
                this.widget = new FlatButton(0, 0, widgetWidth(), 18, Component.translatable("tooltipoverhaul.config.frames.effect_editor"), button -> {
                    applyFocused();
                    syncRoot();
                    try {
                        minecraft.setScreen(new EffectEditorScreen(FrameEditorScreen.this, root, entry, previewPanel.selectedStack(), accent, draft -> {
                            for (String key : List.of("specialEffect", "effectSettings")) {
                                if (draft.has(key)) {
                                    entry.add(key, draft.get(key).deepCopy());
                                }
                                else {
                                    entry.remove(key);
                                }

                            }

                            markDirty(null);
                        }));

                    }
                    catch (RuntimeException exception) {
                        validationError = exception.getMessage();
                    }

                }, accent);
            }
            else if (spec.key().equals("vignettes")) {
                this.widget = new FlatButton(0, 0, widgetWidth(), 18, Component.translatable("tooltipoverhaul.config.frames.vignette_editor"), button -> {
                    applyFocused();
                    syncRoot();
                    try {
                        minecraft.setScreen(new VignetteEditorScreen(FrameEditorScreen.this, root, entry, previewPanel.selectedStack(), accent, draft -> {
                            if (draft.has("vignettes")) {
                                entry.add("vignettes", draft.get("vignettes").deepCopy());
                            }
                            else {
                                entry.remove("vignettes");
                            }

                            markDirty(null);
                        }));

                    }
                    catch (RuntimeException exception) {
                        validationError = exception.getMessage();
                    }

                }, accent);
            }
            else if (spec.kind() == Kind.BOOL || spec.kind() == Kind.CHOICE) {
                final String[] options = spec.key().equals("extends") ? templateOptions(entry) : spec.kind() == Kind.BOOL ? BOOL_OPTIONS : withInherit(spec.options());
                final ConfigOptionButton<String> button = new ConfigOptionButton<>(0, 0, widgetWidth(), 18,
                        Arrays.asList(options), readChoice(entry, spec, options), accent,
                        value -> value, FrameEditorScreen::optionLabel,
                        value -> writeChoice(entry, spec, value), () -> { }, modals);
                this.widget = spec.key().equals("extends") ? button.withDropdown() : button;
            }
            else {
                final StyledEditBox box = spec.key().equals("itemRating") ? new LocalizedEditBox(minecraft.font, widgetWidth(), accent)
                        : new StyledEditBox(minecraft.font, 0, 0, widgetWidth(), 18, Component.empty(), accent);
                box.setMaxLength(spec.kind() == Kind.LIST ? 32767 : 1024);
                box.setValue(readText(entry, spec));
                box.setResponder(value -> writeText(entry, spec, value));
                box.setExpandable(spec.kind() != Kind.INT && spec.kind() != Kind.FLOAT);
                box.setValidator(raw -> isReadable(spec.kind(), raw.trim()));
                box.showEmptyHint();
                this.widget = box;
            }

            if (spec.key().equals("tooltipAppearAnimation") || spec.key().equals("tooltipDisappearAnimation") || spec.key().equals("iconAppearAnimation")) {
                replay = new ConfigIconButton(0, 0, 18, ConfigIconButton.Icon.PLAY,
                        Component.translatable("tooltipoverhaul.config.frames.replay_animation"), button -> {
                    applyFocused();
                    if (spec.key().equals("iconAppearAnimation")) {
                        previewPanel.replayIconAnimation();
                    }
                    else if (spec.key().equals("tooltipDisappearAnimation")) {
                        previewPanel.replayTooltipDisappearAnimation();
                    }
                    else {
                        previewPanel.replayTooltipAnimation();
                    }

                });

            }

        }

        @Override
        protected void prepareWidgetWidth(int rowWidth) {
            fitWidget(widgetWidth());
        }

        @Override
        protected int accessoryWidth() {
            if (replay != null) {
                return 22;
            }

            if (spec == null || !(widget instanceof EditBox)) {
                return 0;
            }

            return switch (spec.kind()) {
                case LIST -> 22;
                case COLOR, COLOR_INT -> 16;
                case COLOR_LIST -> MAX_LIST_COLORS * 14 + 2;
                default -> spec.key().equals("texture") ? 22 : 0;
            };

        }

        @Override
        boolean isModified() {
            return spec != null && entry != null && entry.has(spec.key());
        }

        @Override
        protected boolean canReset() {
            return isModified();
        }

        @Override
        protected void reset() {
            resetRow(this);
        }

        @Override
        void hide() {
            super.hide();
            swatchHits.clear();
            if (replay != null) {
                replay.setY(-1000);
            }

        }

        @Override
        protected int renderAccessories(GuiGraphics graphics, int mouseX, int mouseY, int widgetX, int widgetY) {
            int leftmost = widgetX;
            if (replay != null) {
                leftmost = widgetX - 22;
                replay.setX(leftmost);
                replay.setY(widgetY);
                replay.render(graphics, mouseX, mouseY, 0);
            }

            renderRowSwatches(graphics, this, mouseX, mouseY, widgetX, widgetY);
            for (int[] hit : swatchHits) {
                leftmost = Math.min(leftmost, hit[0]);
            }

            return leftmost;
        }

        int widgetWidth() {
            final int formW = formRight() - formLeft();
            return Mth.clamp((int) (formW / 3.5f), Math.min(88, (int) (formW * 0.42f)), 130);
        }

        boolean matchesSearch(String query) {
            for (String term : normalizeSearch(query).split("\\s+")) {
                if (!term.isEmpty() && !searchIndex.contains(term)) {
                    return false;
                }

            }

            return true;
        }

    }

    private static String normalizeSearch(String value) {
        return value.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String fieldDescription(String key) {
        final String descriptionKey = "tooltipoverhaul.config.frames.field." + key + ".desc";
        return I18n.exists(descriptionKey) ? I18n.get(descriptionKey) : "";
    }

    private static String[] withInherit(String[] options) {
        final String[] all = new String[options.length + 1];
        all[0] = "inherit";
        System.arraycopy(options, 0, all, 1, options.length);
        return all;
    }

    static String fieldLabel(String key) {
        final String langKey = "tooltipoverhaul.config.frames.field." + key;
        if (I18n.exists(langKey)) {
            return I18n.get(langKey);
        }

        return prettify(key.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT));
    }

    private static String optionLabel(String value) {
        String key = "tooltipoverhaul.config.frames.option." + value;
        return I18n.exists(key) ? I18n.get(key) : prettify(value);
    }

    private String readChoice(JsonObject entry, FieldSpec spec, String[] options) {
        if (!entry.has(spec.key()) || !entry.get(spec.key()).isJsonPrimitive()) {
            return options[0];
        }

        final String raw = spec.key().equals("extends") ? entry.get(spec.key()).getAsString().trim() : entry.get(spec.key()).getAsString().trim().toLowerCase(Locale.ROOT);
        if (spec.key().equals("previewPanelSideTriangles")) {
            return PreviewPanelDecorations.SideTriangles.fromString(raw).name().toLowerCase(Locale.ROOT);
        }

        for (String option : options) {
            if (option.equals(raw)) {
                return option;
            }

        }

        return options[0];
    }

    private static boolean isReadable(Kind kind, String value) {
        if (value.isEmpty() || kind != Kind.INT && kind != Kind.FLOAT) {
            return true;
        }

        try {
            if (kind == Kind.INT) {
                Integer.parseInt(value);
            }
            else {
                Float.parseFloat(value);
            }

            return true;
        }
        catch (NumberFormatException ignored) {
            return false;
        }

    }

    private void writeChoice(JsonObject entry, FieldSpec spec, String value) {
        if ("inherit".equals(value)) {
            entry.remove(spec.key());
        }
        else if (spec.kind() == Kind.BOOL) {
            entry.addProperty(spec.key(), Boolean.parseBoolean(value));
        }
        else {
            entry.addProperty(spec.key(), value);
        }

        markDirty(null);
        refreshInheritedText();
    }

    private String readText(JsonObject entry, FieldSpec spec) {
        return FrameFieldDefaults.read(root, entry, spec.key(), resolveListStack(entry));
    }

    private void writeText(JsonObject entry, FieldSpec spec, String raw) {
        final String value = raw.trim();
        if (editingTemplates && spec.key().equals("name") && entry.has("name") && !value.isEmpty()) {
            final String old = entry.get("name").getAsString();
            for (List<JsonObject> group : List.of(frameEntries, templateEntries)) {
                for (JsonObject dependent : group) {
                    if (dependent.has("extends") && dependent.get("extends").getAsString().equals(old)) {
                        dependent.addProperty("extends", value);
                    }

                }

            }

        }

        if (value.isEmpty()) {
            entry.remove(spec.key());
            markDirty(spec.key());
            return;
        }

        switch (spec.kind()) {
            case LIST, COLOR_LIST -> {
                final JsonArray array = new JsonArray();
                for (String part : value.split(",")) {
                    if (!part.trim().isEmpty()) {
                        array.add(part.trim());
                    }

                }

                entry.add(spec.key(), array);
            }

            case TUPLE_LIST -> {
                final JsonArray array = new JsonArray();
                for (String part : value.split("(?<=\\))\\s*[,;]\\s*")) {
                    if (!part.trim().isEmpty()) {
                        array.add(part.trim());
                    }

                }

                entry.add(spec.key(), array);
            }

            case INT -> {
                try {
                    entry.addProperty(spec.key(), Integer.parseInt(value));
                }
                catch (NumberFormatException ignored) {
                    return;
                }

            }

            case FLOAT -> {
                try {
                    entry.addProperty(spec.key(), Float.parseFloat(value));
                }
                catch (NumberFormatException ignored) {
                    return;
                }

            }

            case COLOR_INT -> {
                if (value.startsWith("#") || value.startsWith("0x") || value.startsWith("0X")) {
                    entry.addProperty(spec.key(), ConfigColorParser.parseColor(value));
                }
                else {
                    return;
                }

            }

            default -> entry.addProperty(spec.key(), raw);
        }

        markDirty(spec.key());
    }

    private void rebuildRows() {
        syncRoot();
        rows.clear();
        visibleRows.clear();

        final JsonObject entry = selectedEntry();
        if (entry == null) {
            return;
        }

        final List<ConfigSectionTabs.Tab> tabs = new ArrayList<>();
        tabs.add(new ConfigSectionTabs.Tab(null, I18n.get("tooltipoverhaul.config.category.all")));

        String currentSection = "";
        FieldRow pendingSection = null;
        for (Object item : SECTIONS_AND_FIELDS) {
            if (item instanceof String section) {
                currentSection = section;
                pendingSection = new FieldRow(section);
            }
            else if (item instanceof FieldSpec spec) {
                if (editingTemplates && TEMPLATE_HIDDEN_FIELDS.contains(spec.key())) {
                    continue;
                }

                if (pendingSection != null) {
                    rows.add(pendingSection);
                    tabs.add(new ConfigSectionTabs.Tab(currentSection, I18n.get("tooltipoverhaul.config.frames.section." + currentSection)));
                    pendingSection = null;
                }

                rows.add(new FieldRow(spec, entry, currentSection));
            }

        }

        sectionTabs.setTabs(tabs);
        rebuildVisibleRows();

    }

    private void rebuildVisibleRows() {
        visibleRows.clear();
        if (searchQuery.isBlank()) {
            final String section = sectionTabs.selected();
            for (FieldRow row : rows) {
                if (section == null || section.equals(row.containingSection)) {
                    visibleRows.add(row);
                }
                else {
                    row.hide();
                }

            }

            return;
        }

        FieldRow sectionRow = null;
        boolean sectionMatches = false;
        boolean sectionAdded = false;
        for (FieldRow row : rows) {
            if (row.section != null) {
                sectionRow = row;
                sectionMatches = row.matchesSearch(searchQuery);
                sectionAdded = false;
                continue;
            }

            if (!sectionMatches && !row.matchesSearch(searchQuery)) {
                row.hide();
                continue;
            }

            if (sectionRow != null && !sectionAdded) {
                visibleRows.add(sectionRow);
                sectionAdded = true;
            }

            visibleRows.add(row);
        }

        for (FieldRow row : rows) {
            if (!visibleRows.contains(row)) {
                row.hide();
            }

        }

    }

    @Override
    protected int titleRight() {
        return searchBox == null ? super.titleRight() : searchBox.getX() - 12;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        restoreGuiRenderState(graphics);
        clampPanelWidths();
        layoutEntryButtons();
        if (discardButton != null) {
            discardButton.active = dirty;
        }

        final String sourceLabel = source.primary() ? I18n.get("tooltipoverhaul.config.frames.subtitle") : source.location().toString();
        renderScreenShell(graphics, sourceLabel);

        renderHeader(graphics);
        renderList(graphics, mouseX, mouseY, partialTick);
        renderForm(graphics, mouseX, mouseY, partialTick);

        restoreGuiRenderState(graphics);
        renderPreview(graphics, mouseX, mouseY);
        restoreGuiRenderState(graphics);
        renderPanelSplitters(graphics, mouseX, mouseY);

        super.render(graphics, mouseX, mouseY, partialTick);

        renderFieldTooltip(graphics);

        renderModalLayer(graphics, mouseX, mouseY, partialTick);

    }

    private void renderPanelSplitters(GuiGraphics graphics, int mouseX, int mouseY) {
        final boolean free = !modals.isOpen();
        listSplitterAnimation = approach(listSplitterAnimation, draggingListSplitter || free && overListSplitter(mouseX, mouseY) ? 1f : 0f, 16f);
        previewSplitterAnimation = approach(previewSplitterAnimation, draggingPreviewSplitter || free && overPreviewSplitter(mouseX, mouseY) ? 1f : 0f, 16f);
        renderPanelSplitter(graphics, listSplitterX(), listSplitterAnimation);
        renderPanelSplitter(graphics, previewSplitterX(), previewSplitterAnimation);
    }

    private void renderPanelSplitter(GuiGraphics graphics, int x, float active) {
        final int middleY = (formTop() + formBottom()) / 2;
        final int half = Math.round(Mth.lerp(active, 7f, (formBottom() - formTop()) / 2f - 4f));
        graphics.fill(x, middleY - half, x + 1, middleY + half, opaque(mixRgb(FIELD_BORDER, accent, active)));

        if (active > 0.05f) {
            final ConfigIconButton.Icon icon = ConfigIconButton.Icon.RESIZE_PANEL;
            ConfigIconButton.drawIcon(graphics, icon, x - (icon.width - 1) / 2, middleY - icon.height / 2, withAlpha(accent, (int) (0xFF * active)));
        }

    }

    private void renderHeader(GuiGraphics graphics) {
        final int tagY = searchBox == null ? HEADER_HEIGHT - font.lineHeight : searchBox.getY() + searchBox.getHeight() + 4;
        if (dirty) {
            final String tag = !draftError.isEmpty() ? I18n.get("tooltipoverhaul.config.frames.draft_error") : I18n.get("tooltipoverhaul.config.frames." + (document.hasDraft() ? "draft_saved" : "unsaved"));
            graphics.drawString(font, tag, this.width - font.width(tag) - MARGIN, tagY, opaque(draftError.isEmpty() ? WARNING : ERROR), false);
            return;
        }

        final float fade = savedFlashAt > 0 ? 1f - Mth.clamp((Util.getMillis() - savedFlashAt) / 1600f, 0f, 1f) : 0f;
        if (fade > 0.06f) {
            final String tag = I18n.get("tooltipoverhaul.config.frames.saved");
            graphics.drawString(font, tag, this.width - font.width(tag) - MARGIN, tagY, withAlpha(0x5FCB6A, (int) (0xFF * fade)), false);
        }

    }

    private void renderList(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (entryList == null) {
            return;
        }

        entryList.setBounds(listLeft(), listTop(), listWidth(), listBottom() - listTop());
        entryList.render(graphics, mouseX, mouseY, partialTick);
    }

    private String labelFor(JsonObject entry, int index) {
        if (entry.has("name") && entry.get("name").isJsonPrimitive()) {
            final String name = entry.get("name").getAsString().trim();
            if (!name.isEmpty()) {
                return name;
            }

        }

        return I18n.get("tooltipoverhaul.config.frames.entry", index + 1);
    }

    /// How many items, tags and such the entry appplies to
    private String targetCount(JsonObject entry) {
        if (listWidth() < 120) {
            return "";
        }

        int count = 0;
        for (String key : List.of("items", "tags", "namespace", "rarity")) {
            final JsonElement value = entry.get(key);
            if (value != null && value.isJsonArray()) {
                count += value.getAsJsonArray().size();
            }
            else if (value != null && value.isJsonPrimitive() && !value.getAsString().isBlank()) {
                count++;
            }

        }

        return count == 0 ? "" : "+" + count;
    }

    private void renderForm(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        swatchHintHovered = false;
        final int x0 = formLeft();
        final int y0 = formTop();
        final int x1 = formRight();
        final int y1 = formBottom();

        renderPanel(graphics, x0, y0, x1, y1);

        if (selectedEntry() == null) {
            final String empty = I18n.get(loadFailed ? "tooltipoverhaul.config.frames.load_failed" : "tooltipoverhaul.config.frames.no_selection");
            graphics.drawString(font, empty, x0 + (x1 - x0 - font.width(empty)) / 2, (y0 + y1) / 2 - 4, opaque(TEXT_MUTED), false);
            return;
        }

        final long now = Util.getMillis();
        if (formRevealAt < 0L) {
            formRevealAt = now;
        }

        if (visibleRows.isEmpty()) {
            final String empty = I18n.get("tooltipoverhaul.config.empty_search", searchQuery);
            graphics.drawString(font, empty, x0 + (x1 - x0 - font.width(empty)) / 2, (formViewportTop() + y1) / 2 - 4, opaque(TEXT_MUTED), false);
            return;
        }

        formScroll = Mth.clamp(formScroll, 0, maxFormScroll());
        final int viewportTop = formViewportTop();
        final int rowsAnchor = formRowsAnchor();
        final int tabsAlpha = Math.round(0xFF * ease((now - openedAt) / 300f));

        graphics.enableScissor(x0 + 1, viewportTop, x1 - 1, y1 - 1);

        sectionTabs.render(graphics, mouseX, mouseY, tabsAlpha);

        final boolean mouseInForm = mouseX >= x0 && mouseX < x1 - SCROLLBAR_ZONE && mouseY >= viewportTop && mouseY < y1;
        FieldRow hoverCandidate = null;

        for (FieldRow row : visibleRows) {
            row.tickExpand();
        }

        int overflow = 0;
        int y = rowsAnchor;
        for (int rowIndex = 0; rowIndex < visibleRows.size(); rowIndex++) {
            y += rowGapBefore(rowIndex);

            final FieldRow row = visibleRows.get(rowIndex);

            row.currentY = y;

            final int baseRowLeft = x0 + FORM_PADDING;
            final int baseRowRight = x1 - SCROLLBAR_ZONE;
            if (row.widget != null) {
                row.recalcHeight(baseRowRight - baseRowLeft);
            }

            if (y + row.fullHeight() >= viewportTop && y <= y1) {
                final float entrance = rowEntrance(now, formRevealAt, rowIndex);
                if (row.section != null) {
                    final String label = I18n.get("tooltipoverhaul.config.frames.section." + row.section);
                    renderSectionHeader(graphics, font, label, baseRowLeft, y, entrance);
                }
                else if (row.spec != null && row.widget != null) {
                    final boolean rowHovered = mouseInForm && mouseX >= baseRowLeft && mouseX < baseRowRight && mouseY >= y && mouseY < y + row.fullHeight();
                    row.render(graphics, y, baseRowLeft, baseRowRight - baseRowLeft, mouseX, mouseY, rowHovered, entrance, partialTick);

                    if (rowHovered && mouseX < row.widget.getX() - 20) {
                        hoverCandidate = row;
                    }

                    overflow = Math.max(overflow, row.overflowBelow(y1));
                }

            }
            else {
                row.hide();
            }

            y += row.fullHeight();
        }

        formScroll = approach((float) formScroll, (float) formScroll + overflow, 20f);

        ConfigScroll.renderEdges(graphics, x0 + 2, viewportTop, x1 - 2, y1 - 1, formScroll, maxFormScroll());
        graphics.disableScissor();

        if (hoverCandidate != hoveredRow) {
            hoveredRow = hoverCandidate;
            hoveredRowSince = Util.getMillis();
        }

        if (hoveredRow != null) {
            hoverMouseX = mouseX;
            hoverMouseY = mouseY;
        }

        final ConfigScroll.Geometry bar = formBarGeometry();
        final boolean barActive = draggingFormBar || !modals.isOpen() && ConfigScroll.isHovered(x1, bar, mouseX, mouseY);
        formBarAnimation = approach(formBarAnimation, barActive ? 1f : 0f, 14f);
        ConfigScroll.render(graphics, x1, bar, formBarAnimation);
    }

    private void resetRow(FieldRow row) {
        if (row.spec == null || row.entry == null) {
            return;
        }

        if (row.widget instanceof EditBox box && focusedBox == box) {
            box.setFocused(false);
            focusedBox = null;
        }

        row.entry.remove(row.spec.key());
        if (row.widget instanceof ConfigOptionButton<?> options) {
            options.setCurrent("inherit");
        }

        markDirty(null);
        refreshInheritedText();
    }

    private void renderRowSwatches(GuiGraphics graphics, FieldRow row, int mouseX, int mouseY, int widgetX, int widgetY) {
        row.swatchHits.clear();
        if (row.spec == null || row.widget == null) {
            return;
        }

        final Kind kind = row.spec.kind();

        if ("texture".equals(row.spec.key()) && row.widget instanceof EditBox) {
            final int catalogX = widgetX - 22;
            final int catalogY = widgetY;
            final boolean hovered = mouseX >= catalogX && mouseX < catalogX + 18 && mouseY >= catalogY && mouseY < catalogY + 18;
            ConfigIconButton.drawFace(graphics, ConfigIconButton.Icon.MENU, catalogX, catalogY, 18, 18, hovered ? 1f : 0f, 0xFF);
            row.swatchHits.add(new int[] { catalogX, catalogY, -3, 18 });
            return;
        }

        // Lists fields to specify multiple matching items in a better way
        if (kind == Kind.LIST && row.widget instanceof EditBox) {
            final int listX = widgetX - 22;
            final int listY = widgetY;
            final boolean hovered = mouseX >= listX && mouseX < listX + 18 && mouseY >= listY && mouseY < listY + 18;
            ConfigIconButton.drawFace(graphics, ConfigIconButton.Icon.MENU, listX, listY, 18, 18, hovered ? 1f : 0f, 0xFF);
            row.swatchHits.add(new int[] { listX, listY, -2, 18 });

            return;
        }

        if ((kind != Kind.COLOR && kind != Kind.COLOR_INT && kind != Kind.COLOR_LIST) || !(row.widget instanceof EditBox box)) {
            return;
        }

        final List<String> parts = colorParts(box.getValue(), kind);
        int swatchX = widgetX - 16;
        final int swatchY = widgetY + 3;

        // Color append
        if ((kind == Kind.COLOR_LIST && parts.size() < MAX_LIST_COLORS) || parts.isEmpty()) {
            final boolean hovered = mouseX >= swatchX && mouseX < swatchX + 12 && mouseY >= swatchY && mouseY < swatchY + 12;
            frame(graphics, swatchX, swatchY, swatchX + 12, swatchY + 12, opaque(hovered ? FIELD_HOVER : FIELD), opaque(FIELD_BORDER_HOVER), 1);
            PixelIcon.PLUS.draw(graphics, swatchX + (12 - PixelIcon.PLUS.width) / 2, swatchY + (12 - PixelIcon.PLUS.height) / 2, opaque(hovered ? 0xFFFFFF : TEXT_DIM));
            row.swatchHits.add(new int[] { swatchX, swatchY, -1, 12 });
            swatchX -= 14;
        }

        for (int i = parts.size() - 1; i >= 0; i--) {
            final boolean hovered = mouseX >= swatchX && mouseX < swatchX + 12 && mouseY >= swatchY && mouseY < swatchY + 12;
            swatchHintHovered |= hovered;
            drawColorSwatch(graphics, swatchX, swatchY, 12, ConfigColorParser.parseColor(parts.get(i)), hovered);
            row.swatchHits.add(new int[] { swatchX, swatchY, i, 12 });
            swatchX -= 14;
        }

    }

    private static List<String> colorParts(String raw, Kind kind) {
        return kind == Kind.COLOR_LIST ? colorTokens(raw) : raw.isBlank() ? new ArrayList<>() : new ArrayList<>(List.of(raw.trim()));
    }

    private int totalFormHeight() {
        int total = formTopPad() + FORM_PADDING;
        for (int rowIndex = 0; rowIndex < visibleRows.size(); rowIndex++) {
            final FieldRow row = visibleRows.get(rowIndex);
            if (row.widget != null) {
                row.recalcHeight(Math.max(1, formRight() - formLeft() - FORM_PADDING - SCROLLBAR_ZONE));
            }

            total += rowGapBefore(rowIndex) + row.fullHeight();
        }

        return total;
    }

    private int rowGapBefore(int rowIndex) {
        return rowIndex > 0 && visibleRows.get(rowIndex - 1).section == null ? ConfigFormEntry.ROW_GAP : 0;
    }

    private @Nullable ConfigScroll.Geometry formBarGeometry() {
        return selectedEntry() == null ? null : ConfigScroll.fromContent(formViewportTop(), formBottom(), totalFormHeight(), formScroll);
    }

    private double maxFormScroll() {
        return Math.max(0, totalFormHeight() - (formBottom() - formViewportTop()));
    }

    private void renderPreview(GuiGraphics graphics, int mouseX, int mouseY) {
        previewPanel.setBounds(previewLeft(), formTop(), previewWidth(), formBottom() - formTop());
        previewPanel.render(graphics, font, width, height, mouseX, mouseY, validationError);
    }

    private void renderFieldTooltip(GuiGraphics graphics) {
        if (hoveredRow == null || hoveredRow.spec == null || modals.isOpen() || previewPanel.isPanning() || draggingFormBar || entryList != null && entryList.isDraggingEntry() || draggingListSplitter || draggingPreviewSplitter) {
            return;
        }

        if (swatchHintHovered) {
            ConfigTooltipRenderer.render(graphics, font, Component.translatable("tooltipoverhaul.config.swatch_hint"), hoverMouseX, hoverMouseY, width, height);
            return;
        }

        if (Util.getMillis() - hoveredRowSince < 400) {
            return;
        }

        final String key = hoveredRow.spec.key();
        final List<ConfigTooltipRenderer.Line> lines = hoveredRow.hiddenTexts();
        lines.add(ConfigTooltipRenderer.Line.of(Component.translatable("tooltipoverhaul.config.frames.tooltip.key", key), TEXT_MUTED));

        if (hoveredRow.entry != null && hoveredRow.widget instanceof EditBox) {
            if (hoveredRow.isModified()) {
                final JsonObject withoutOverride = hoveredRow.entry.deepCopy();
                withoutOverride.remove(key);
                final String fallback = FrameFieldDefaults.read(root, withoutOverride, key, resolveListStack(hoveredRow.entry));
                lines.add(ConfigTooltipRenderer.Line.of(fallback.isBlank() ? Component.translatable("tooltipoverhaul.config.frames.tooltip.overridden")
                        : Component.translatable("tooltipoverhaul.config.frames.tooltip.default", fallback), TEXT_SOFT));
            }
            else {
                lines.add(ConfigTooltipRenderer.Line.of(Component.translatable("tooltipoverhaul.config.frames.tooltip.using_default"), TEXT_DIM));
            }

        }

        ConfigTooltipRenderer.render(graphics, font, lines, hoverMouseX, hoverMouseY, width, height, ease((Util.getMillis() - hoveredRowSince - 400) / 160f));
    }

    @Override
    protected boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && overListSplitter(mouseX, mouseY)) {
            applyFocused();
            draggingListSplitter = true;
            hoveredRow = null;
            return true;
        }

        if (button == 0 && overPreviewSplitter(mouseX, mouseY)) {
            applyFocused();
            draggingPreviewSplitter = true;
            hoveredRow = null;
            return true;
        }

        if (previewPanel.contains(mouseX, mouseY)) {
            applyFocused();
            return previewPanel.mouseClicked(mouseX, mouseY, button);
        }

        if (entryList != null && entryList.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        // Form scrollbar
        final ConfigScroll.Geometry formBar = formBarGeometry();
        if (formBar != null && button == 0 && mouseX >= formRight() - SCROLLBAR_ZONE && mouseX < formRight() && mouseY >= formBar.top() && mouseY < formBar.bottom()) {
            if (mouseY >= formBar.thumbTop() && mouseY < formBar.thumbTop() + formBar.thumbHeight()) {
                draggingFormBar = true;
                barDragOffset = mouseY - formBar.thumbTop();
            }
            else {
                formScroll = ConfigScroll.valueFromMouse(mouseY, formBar, maxFormScroll());
            }

            return true;
        }

        // Form
        if (mouseX >= formLeft() && mouseX < formRight() && mouseY >= formTop() && mouseY < formBottom()) {
            if (button == 0 && selectedEntry() != null && sectionTabs.mouseClicked(mouseX, mouseY)) {
                applyFocused();
                applySection(sectionTabs.selected());
                playClickSound();
                return true;
            }

            for (final FieldRow row : visibleRows) {
                if (row.clickedReset(mouseX, mouseY, button)) {
                    return true;
                }

                for (int[] hit : row.swatchHits) {
                    if (mouseX >= hit[0] && mouseX < hit[0] + hit[3]
                            && mouseY >= hit[1] && mouseY < hit[1] + hit[3] && button == 0) {
                        final ConfigPopup.Anchor anchor = new ConfigPopup.Anchor(hit[0], hit[1], hit[3], hit[3]);
                        if (hit[2] == -2) {
                            openListEditor(row, anchor);
                        }
                        else if (hit[2] == -3) {
                            openFrameCatalog(row);
                        }
                        else {
                            openPicker(row, hit[2], anchor);
                        }

                        playClickSound();

                        return true;
                    }

                }

            }

            for (final FieldRow row : visibleRows) {
                if (row.widget == null) {
                    continue;
                }

                if (row.replay != null && row.replay.mouseClicked(mouseX, mouseY, button)) {
                    return true;
                }

                if (row.widget.mouseClicked(mouseX, mouseY, button)) {
                    if (row.widget instanceof EditBox box) {
                        if (focusedBox != null && focusedBox != box) {
                            focusedBox.setFocused(false);
                        }

                        focusedBox = box;
                        box.setFocused(true);
                    }
                    else {
                        applyFocused();
                    }

                    return true;
                }

            }

            applyFocused();

            return true;
        }

        applyFocused();

        return super.handleMouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean handleMouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingListSplitter && button == 0) {
            panelLayout.resizeLeft(mouseX);
            layoutEntryButtons();
            formScroll = Mth.clamp(formScroll, 0, maxFormScroll());
            return true;
        }

        if (draggingPreviewSplitter && button == 0) {
            panelLayout.resizeRight(mouseX);
            previewPanel.setBounds(previewLeft(), formTop(), previewWidth(), formBottom() - formTop());
            previewPanel.clampPan();
            formScroll = Mth.clamp(formScroll, 0, maxFormScroll());
            return true;
        }

        if (entryList != null && entryList.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }

        if (previewPanel.mouseDragged(dragX, dragY)) {
            return true;
        }

        if (draggingFormBar) {
            final ConfigScroll.Geometry bar = formBarGeometry();
            if (bar != null) {
                formScroll = ConfigScroll.valueFromDrag(mouseY, barDragOffset, bar, maxFormScroll());

            }

            return true;
        }

        return super.handleMouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    protected boolean handleMouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && (draggingListSplitter || draggingPreviewSplitter)) {
            draggingListSplitter = false;
            draggingPreviewSplitter = false;
            return true;
        }

        if (entryList != null && entryList.mouseReleased(mouseX, mouseY, button)) {
            return true;
        }

        previewPanel.mouseReleased();
        draggingFormBar = false;

        return super.handleMouseReleased(mouseX, mouseY, button);
    }

    @Override
    protected boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
        if (previewPanel.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }

        if (entryList != null && entryList.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }

        if (mouseX >= formLeft() && mouseX < formRight()) {
            formScroll = Mth.clamp(formScroll - delta * 28, 0, maxFormScroll());
            return true;
        }

        return super.handleMouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    protected boolean handleKeyPressed(int key, int scancode, int modifiers) {
        if (entryList != null && entryList.isDraggingEntry() && key == GLFW.GLFW_KEY_ESCAPE) {
            entryList.cancelDrag();
            return true;
        }

        if (key == GLFW.GLFW_KEY_F && hasControlDown() && searchBox != null) {
            applyFocused();
            setFocused(searchBox);
            searchBox.setFocused(true);
            return true;
        }

        if (hasControlDown() && key == GLFW.GLFW_KEY_S) {
            applyFocused();
            save();
            return true;
        }

        if (hasControlDown() && !hasAltDown()) {
            final int letter = printedKey(key, scancode);
            if (letter == GLFW.GLFW_KEY_Z || letter == GLFW.GLFW_KEY_Y) {
                moveThroughHistory(letter == GLFW.GLFW_KEY_Z && !hasShiftDown());
                return true;
            }

        }

        if (hasAltDown() && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
            moveEntry(selected + (key == GLFW.GLFW_KEY_UP ? -1 : 1));
            rebuildRows();
            if (entryList != null) {
                entryList.setSelectedIndex(selected);
                entryList.revealSelected();
            }

            return true;
        }

        if (hasControlDown() && (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN)) {
            applyFocused();
            if (sectionTabs.cycle(key == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1)) {
                applySection(sectionTabs.selected());
                playClickSound();
            }

            return true;
        }

        if (focusedBox != null && focusedBox.keyPressed(key, scancode, modifiers)) {
            return true;
        }

        if (focusedBox != null && focusedBox.isFocused() && key != GLFW.GLFW_KEY_ESCAPE) {
            return true;
        }

        return super.handleKeyPressed(key, scancode, modifiers);
    }

    private static int printedKey(int key, int scancode) {
        final String name = GLFW.glfwGetKeyName(key, scancode);
        final char letter = name != null && name.length() == 1 ? Character.toUpperCase(name.charAt(0)) : 0;
        return letter >= GLFW.GLFW_KEY_A && letter <= GLFW.GLFW_KEY_Z ? letter : key;
    }

    private void applySection(@Nullable String section) {
        sectionTabs.select(section);
        rebuildVisibleRows();
        formScroll = 0;
        formRevealAt = -1L;
        hoveredRow = null;
    }

    @Override
    protected boolean handleCharTyped(char chr, int modifiers) {
        if (focusedBox != null && focusedBox.charTyped(chr, modifiers)) {
            return true;
        }

        return super.handleCharTyped(chr, modifiers);
    }

    @Override
    protected void tickBeforeModals() {
        if (entryList != null) {
            entryList.tickDrag();
        }

    }

    @Override
    protected void tickScreen() {
        if (dirty && Util.getMillis() >= nextDraftSaveAt) {
            preserveDraft();
            nextDraftSaveAt = Util.getMillis() + 2000;
        }

        if (searchBox != null) {
            searchBox.tick();
        }

        if (focusedBox != null) {
            focusedBox.tick();
        }

        super.tickScreen();
    }

    private void applyFocused() {
        if (searchBox != null && searchBox.isFocused()) {
            searchBox.setFocused(false);
            if (getFocused() == searchBox) {
                setFocused(null);
            }

        }

        if (focusedBox != null) {
            focusedBox.setFocused(false);
            focusedBox = null;
            refreshInheritedText();
        }

    }

    private void refreshInheritedText() {
        final JsonObject entry = selectedEntry();
        if (entry == null) {
            return;
        }

        for (FieldRow row : rows) {
            if (row.spec == null || entry.has(row.spec.key()) || !(row.widget instanceof EditBox box) || box.isFocused()) {
                continue;
            }

            box.setResponder(null);
            box.setValue(readText(entry, row.spec));
            box.setResponder(value -> writeText(entry, row.spec, value));
        }

    }

    @Override
    public void onClose() {
        applyFocused();
        if (!preserveDraft()) {
            return;
        }

        previewPanel.close();
        returnToParent();
    }

    private boolean preserveDraft() {
        if (!dirty || loadFailed) {
            return true;
        }

        final String error = document.saveDraft();
        draftError = error == null ? "" : error;
        return error == null;
    }

    @Override
    public void removed() {
        applyFocused();
        rememberPage();
        preserveDraft();
        previewPanel.close();
        super.removed();
    }

    void selectPreviewItem(ItemStack stack) {
        previewPanel.selectStack(stack);
    }

    private void openListEditor(FieldRow row, ConfigPopup.Anchor anchor) {
        if (row.spec == null || !(row.widget instanceof EditBox)) {
            return;
        }

        applyFocused();
        modals.clear();
        if (("items".equals(row.spec.key()) || "enchantments".equals(row.spec.key())) && row.widget instanceof EditBox box) {
            final boolean enchantments = "enchantments".equals(row.spec.key());
            final Set<String> values = new LinkedHashSet<>();
            for (String part : box.getValue().split(",")) {
                if (part.isBlank()) {
                    continue;
                }

                ResourceLocation id = ResourceLocation.tryParse(part.trim());
                final String value = id != null ? id.toString() : part.trim();
                if (!values.contains(value)) {
                    values.add(value);
                }

            }

            List<SelectionPopup.Option> options = new ArrayList<>();
            if (enchantments) {
                for (final Enchantment enchantment : BuiltInRegistries.ENCHANTMENT) {
                    String id = BuiltInRegistries.ENCHANTMENT.getKey(enchantment).toString();
                    ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1));
                    options.add(new SelectionPopup.Option(id, Component.translatable(enchantment.getDescriptionId()).getString(), id, book));
                }

            }
            else for (Item item : BuiltInRegistries.ITEM) {
                if (item == Items.AIR) {
                    continue;
                }

                final String id = BuiltInRegistries.ITEM.getKey(item).toString();
                final ItemStack stack = new ItemStack(item);
                String name;
                try {
                    name = stack.getHoverName().getString();
                }
                catch (RuntimeException ignored) {
                    name = id;
                }

                options.add(new SelectionPopup.Option(id, name, id, stack));
            }

            final Set<String> known = new HashSet<>();
            for (final SelectionPopup.Option option : options) known.add(option.value());
            for (String value : values) if (!known.contains(value)) options.add(new SelectionPopup.Option(value, value, value, ItemStack.EMPTY));
            options.sort(Comparator.comparing(SelectionPopup.Option::label, String.CASE_INSENSITIVE_ORDER).thenComparing(SelectionPopup.Option::value));
            modals.open(new SelectionPopup(width, height, Component.translatable("tooltipoverhaul.config.frames." + (enchantments ? "enchantment_catalog" : "item_catalog")),
                    options, values::contains, value -> {
                if (!values.remove(value)) {
                    values.add(value);
                }

                box.setValue(String.join(", ", values));
            }, true, accent));

            return;
        }

        final EditBox box = (EditBox) row.widget;
        modals.open(new StringListEditor(anchor, accent, box.getValue(), box::setValue));
    }

    private void openFrameCatalog(FieldRow row) {
        if (row.spec == null || !(row.widget instanceof EditBox box)) {
            return;
        }

        applyFocused();
        modals.clear();

        final String current = box.getValue().trim();
        modals.open(new SelectionPopup(width, height,
                Component.translatable("tooltipoverhaul.config.frames.frame_catalog"), frameCatalogOptions(current), current::equals, box::setValue, false, accent));
    }

    static List<SelectionPopup.Option> frameCatalogOptions(String current) {
        final List<SelectionPopup.Option> options = new ArrayList<>();
        final Map<ResourceLocation, Resource> textures = Minecraft.getInstance().getResourceManager()
                .listResources("textures/overlay", location -> location.getPath().endsWith(".png"));
        for (Map.Entry<ResourceLocation, Resource> entry : textures.entrySet()) {
            final ResourceLocation location = entry.getKey();
            SelectionPopup.FramePreview preview = null;
            try (InputStream stream = entry.getValue().open(); NativeImage image = NativeImage.read(stream)) {
                preview = new SelectionPopup.FramePreview(location, image.getWidth(), image.getHeight());

            }
            catch (Exception exception) {
                TooltipOverhaul.LOGGER.warn("Frame editor could not preview {}: {}", location, exception.getMessage());
            }

            String filename = location.getPath().substring(location.getPath().lastIndexOf('/') + 1);
            if (filename.endsWith(".png")) {
                filename = filename.substring(0, filename.length() - 4);
            }

            if (filename.endsWith("_frame")) {
                filename = filename.substring(0, filename.length() - 6);
            }

            options.add(new SelectionPopup.Option(location.toString(), prettify(filename), location.toString(), new ItemStack(Items.DIAMOND_SWORD), preview));
        }

        if (!current.isEmpty() && options.stream().noneMatch(option -> option.value().equals(current))) {
            options.add(new SelectionPopup.Option(current, current, current, ItemStack.EMPTY));
        }

        options.sort(Comparator.comparing(SelectionPopup.Option::label, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(SelectionPopup.Option::value));

        return options;
    }

    private void openPicker(FieldRow row, int partIndex, ConfigPopup.Anchor anchor) {
        if (row.spec == null || !(row.widget instanceof EditBox box)) {
            return;
        }

        applyFocused();

        int initial = 0xFFFFFFFF;
        if (partIndex >= 0) {
            final List<String> parts = colorParts(box.getValue(), row.spec.kind());
            if (partIndex < parts.size()) {
                initial = ConfigColorParser.parseColor(parts.get(partIndex));
            }

        }

        pickerRow = row;
        pickerPartIndex = partIndex;
        modals.open(new ColorLevelPicker(anchor, accent, initial, row.spec.kind() == Kind.COLOR_INT, argb -> pickerPartIndex = applyPickedColor(pickerRow, pickerPartIndex, argb)));
    }

    private int applyPickedColor(FieldRow row, int partIndex, int argb) {
        if (row.spec == null || !(row.widget instanceof EditBox box)) {
            return partIndex;
        }

        final Kind kind = row.spec.kind();
        final String formatted = formatHex(argb, kind == Kind.COLOR_INT);

        if (kind != Kind.COLOR_LIST) {
            box.setValue(formatted);
            return 0;
        }

        final List<String> parts = colorParts(box.getValue(), kind);
        int index = partIndex;
        if (index < 0 || index >= parts.size()) {
            if (parts.size() < MAX_LIST_COLORS) {
                parts.add(formatted);
                index = parts.size() - 1;
            }
            else {
                index = parts.size() - 1;
                parts.set(index, formatted);
            }

        }
        else {
            parts.set(index, formatted);
        }

        box.setValue(String.join(", ", parts));

        return index;
    }

}