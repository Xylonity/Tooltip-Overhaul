package dev.xylonity.tooltipoverhaul.client.screen.config;

import net.minecraft.locale.Language;
import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameLoader;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameManager;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameSource;
import dev.xylonity.tooltipoverhaul.client.frame.FrameTemplates;
import dev.xylonity.tooltipoverhaul.client.style.preview.PreviewPanelDecorations;
import dev.xylonity.tooltipoverhaul.client.util.AnimationUtils;
import dev.xylonity.tooltipoverhaul.client.util.ColorUtils;
import dev.xylonity.tooltipoverhaul.client.util.Constants;
import dev.xylonity.tooltipoverhaul.client.util.GuiInput;
import dev.xylonity.tooltipoverhaul.config.TooltipsConfig;
import dev.xylonity.tooltipoverhaul.config.parser.ConfigColorParser;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.jetbrains.annotations.Nullable;

public class FrameEditorScreen extends AbstractConfigScreen {
    private static final int HEADER_HEIGHT = 46;
    private static final int FOOTER_HEIGHT = 32;
    private static final int MAX_LIST_COLORS = 3;
    private final FrameEditorDocument document;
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
    private final List<FrameEditorScreen.FieldRow> rows = new ArrayList<>();
    private final List<FrameEditorScreen.FieldRow> visibleRows = new ArrayList<>();
    private double formScroll = 0.0;
    @Nullable
    private ConfigNavigationList<JsonObject> entryList;
    @Nullable
    private SearchBox searchBox;
    @Nullable
    private EditBox focusedBox = null;
    private final ConfigThreePaneLayout panelLayout = new ConfigThreePaneLayout(10, 8, 52, 58, 36, 130, 96, 220, 140);
    private boolean draggingListSplitter = false;
    private boolean draggingPreviewSplitter = false;
    @Nullable
    private ConfigIconButton createEntryButton = null;
    @Nullable
    private ConfigIconButton cloneEntryButton = null;
    @Nullable
    private ConfigIconButton deleteEntryButton = null;
    @Nullable
    private ConfigIconButton libraryEntryButton = null;
    private final FramePreviewPanel previewPanel = new FramePreviewPanel(this.accent);
    private boolean draggingFormBar = false;
    private double barDragOffset = 0.0;
    @Nullable
    private FrameEditorScreen.FieldRow pickerRow = null;
    private int pickerPartIndex = -1;
    @Nullable
    private FrameEditorScreen.FieldRow hoveredRow = null;
    private boolean swatchHintHovered;
    private long hoveredRowSince = 0L;
    private int hoverMouseX;
    private int hoverMouseY;
    private long formRevealAt = -1L;
    private long savedFlashAt = 0L;
    private static final String[] BOOL_OPTIONS = new String[]{"inherit", "true", "false"};
    private static final Set<String> TEMPLATE_HIDDEN_FIELDS = Set.of("items", "tags", "namespace", "rarity", "priority", "createTemplate");
    private final ConfigSectionTabs sectionTabs = new ConfigSectionTabs(this.accent);
    @Nullable
    private static Identifier rememberedSource = null;
    private static boolean rememberedTemplates = false;
    private static int rememberedSelected = -1;
    @Nullable
    private static String rememberedSection = null;
    private static double rememberedScroll = 0.0;

    public FrameEditorScreen(Screen parent, int accent) {
        this(parent, accent, CustomFrameLoader.discoverSources(Minecraft.getInstance().getResourceManager(), TooltipOverhaul.PLATFORM.getConfigPath()).get(0));
    }

    public FrameEditorScreen(Screen parent, int accent, CustomFrameSource source) {
        super(Component.literal("Tooltip Overhaul"), parent, accent);
        this.source = source;
        this.document = new FrameEditorDocument(source);
        this.root = this.document.root();
        this.frameEntries = this.document.frames();
        this.templateEntries = this.document.templates();
        this.entries = this.frameEntries;
        this.loadFailed = this.document.loadFailed();
        this.dirty = this.document.hasDraft();
        if (TooltipsConfig.REMEMBER_LAST_PAGE && source.location().equals(rememberedSource)) {
            this.editingTemplates = rememberedTemplates;
            this.entries = this.editingTemplates ? this.templateEntries : this.frameEntries;
            this.select(rememberedSelected);
            this.sectionTabs.select(rememberedSection);
            this.rebuildVisibleRows();
            this.formScroll = rememberedScroll;
        } else if (!this.entries.isEmpty()) {
            this.select(0);
        }
    }

    private void rememberPage() {
        rememberedSource = this.source.location();
        rememberedTemplates = this.editingTemplates;
        rememberedSelected = this.selected;
        rememberedSection = this.sectionTabs.selected();
        rememberedScroll = this.formScroll;
    }

    private void save() {
        if (!this.loadFailed) {
            String error = this.document.save();
            if (error != null) {
                this.validationError = error;
            } else {
                this.validationError = "";
                this.dirty = false;
                this.draftError = "";
                this.savedFlashAt = Util.getMillis();
                CustomFrameManager.reset();
                CustomFrameManager.initialize();
            }
        }
    }

    private void syncRoot() {
        this.document.syncRoot();
    }

    private JsonObject selectedEntry() {
        return this.selected >= 0 && this.selected < this.entries.size() ? this.entries.get(this.selected) : null;
    }

    private void extractTemplate() {
        if (!this.editingTemplates && this.selectedEntry() != null) {
            this.applyFocused();
            JsonObject entry = this.selectedEntry();
            String name = this.uniqueTemplateName("style");
            JsonObject style = FrameTemplates.styleOf(entry);

            for (String key : new ArrayList<>(style.keySet())) {
                entry.remove(key);
            }

            style.addProperty("name", name);
            this.templateEntries.add(style);
            entry.addProperty("extends", name);
            this.markDirty();
            this.rebuildRows();
        }
    }

    private String uniqueTemplateName(String base) {
        Set<String> names = new HashSet<>();

        for (JsonObject template : this.templateEntries) {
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
        List<String> names = new ArrayList<>(List.of("inherit"));

        for (JsonObject template : this.templateEntries) {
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
        if (this.selected >= 0 && target != this.selected && target >= 0 && target < this.entries.size()) {
            JsonObject entry = this.entries.remove(this.selected);
            this.entries.add(target, entry);
            this.selected = target;
            if (!this.editingTemplates) {
                for (int i = 0; i < this.entries.size(); i++) {
                    this.entries.get(i).addProperty("priority", this.entries.size() - i);
                }
            }

            this.markDirty();
        }
    }

    private static int identityIndexOf(List<JsonObject> haystack, @Nullable JsonObject needle) {
        if (needle == null) {
            return -1;
        } else {
            for (int i = 0; i < haystack.size(); i++) {
                if (haystack.get(i) == needle) {
                    return i;
                }
            }

            return -1;
        }
    }

    private void refreshEntryList(boolean resetScroll) {
        if (this.entryList != null) {
            this.entryList.setItems(this.entries);
            this.entryList.setReorderingEnabled(true);
            this.entryList.setSelectedIndex(this.selected);
            if (resetScroll) {
                this.entryList.resetScroll();
            }
        }
    }

    private void select(int index) {
        this.selected = Mth.clamp(index, -1, this.entries.size() - 1);
        this.formRevealAt = -1L;
        this.formScroll = 0.0;
        this.focusedBox = null;
        this.modals.clear();
        this.previewPanel.resetViewAndAnimations();
        if (this.entryList != null) {
            this.entryList.setSelectedIndex(this.selected);
        }

        this.rebuildRows();
        this.refreshPreview();
    }

    private void markDirty() {
        this.dirty = true;
        this.refreshPreview();
    }

    private void refreshPreview() {
        this.syncRoot();
        this.validationError = this.previewPanel.refresh(this.root, this.selectedEntry());
    }

    private ItemStack resolveListStack(JsonObject entry) {
        return this.previewPanel.stackFor(entry);
    }

    private int listLeft() {
        return this.panelLayout.left();
    }

    private int listTop() {
        return this.panelLayout.top();
    }

    private int listBottom() {
        return this.panelLayout.leftBottom();
    }

    private int listWidth() {
        return this.panelLayout.leftWidth();
    }

    private int previewWidth() {
        return this.panelLayout.rightWidth();
    }

    private int previewLeft() {
        return this.panelLayout.rightLeft();
    }

    private int formLeft() {
        return this.panelLayout.centerLeft();
    }

    private int formRight() {
        return this.panelLayout.centerRight();
    }

    private int listSplitterX() {
        return this.panelLayout.leftSplitter();
    }

    private int previewSplitterX() {
        return this.panelLayout.rightSplitter();
    }

    private boolean overListSplitter(double mouseX, double mouseY) {
        return this.panelLayout.overLeftSplitter(mouseX, mouseY);
    }

    private boolean overPreviewSplitter(double mouseX, double mouseY) {
        return this.panelLayout.overRightSplitter(mouseX, mouseY);
    }

    private void clampPanelWidths() {
        this.panelLayout.resize(this.width, this.height);
    }

    private int formTop() {
        return this.panelLayout.top();
    }

    private int formViewportTop() {
        return this.formTop() + 2;
    }

    private int sectionNavigationOffset() {
        this.sectionTabs.layout(this.formLeft() + 6, this.formTop() + 6 - (int)this.formScroll, this.formRight() - this.formLeft() - 14);
        return this.selectedEntry() != null && this.sectionTabs.visible() ? this.sectionTabs.height() + 4 : 0;
    }

    private int formRowsAnchor() {
        return this.formTop() + 6 + this.sectionNavigationOffset() - (int)this.formScroll;
    }

    private int formBottom() {
        return this.panelLayout.contentBottom();
    }

    @Override
    protected void initScreen() {
        this.draggingListSplitter = false;
        this.draggingPreviewSplitter = false;
        this.clampPanelWidths();
        this.rebuildRows();
        this.entryList = this.createEntryList();
        this.entryList.revealSelected();
        this.addCenteredFooterButtons(
            92,
            8,
            new AbstractConfigScreen.FooterAction[]{new AbstractConfigScreen.FooterAction(Component.translatable("tooltipoverhaul.config.frames.save"), () -> {
                this.applyFocused();
                this.save();
            }, true), new AbstractConfigScreen.FooterAction(Component.translatable("tooltipoverhaul.config.frames.back"), this::onClose, false)}
        );
        int manageY = this.listBottom() + 4;
        int buttonWidth = Math.max(1, (this.listWidth() - 12) / 4);
        this.libraryEntryButton = (ConfigIconButton)this.addRenderableWidget(
            new ConfigIconButton(
                this.listLeft() + (buttonWidth + 4) * 3,
                manageY,
                buttonWidth,
                ConfigIconButton.Icon.TEMPLATES,
                Component.translatable("tooltipoverhaul.config.frames.templates_hint"),
                button -> {
                    this.applyFocused();
                    this.editingTemplates = !this.editingTemplates;
                    this.entries = this.editingTemplates ? this.templateEntries : this.frameEntries;
                    this.refreshEntryList(true);
                    this.select(this.entries.isEmpty() ? -1 : 0);
                },
                this.accent
            )
        );
        this.libraryEntryButton.setTooltip(Tooltip.create(Component.translatable("tooltipoverhaul.config.frames.templates_hint")));
        this.createEntryButton = (ConfigIconButton)this.addRenderableWidget(
            new ConfigIconButton(
                this.listLeft(), manageY, buttonWidth, ConfigIconButton.Icon.ADD, Component.translatable("tooltipoverhaul.config.frames.create"), button -> {
                    JsonObject entry = new JsonObject();
                    if (this.editingTemplates) {
                        entry.addProperty("name", this.uniqueTemplateName("style"));
                    } else {
                        entry.add("items", new JsonArray());
                    }

                    this.entries.add(entry);
                    this.dirty = true;
                    this.refreshEntryList(false);
                    this.entryList.reveal();
                    this.select(this.entries.size() - 1);
                }, this.accent
            )
        );
        this.cloneEntryButton = (ConfigIconButton)this.addRenderableWidget(
            new ConfigIconButton(
                this.listLeft() + buttonWidth + 4,
                manageY,
                buttonWidth,
                ConfigIconButton.Icon.COPY,
                Component.translatable("tooltipoverhaul.config.frames.clone"),
                button -> {
                    JsonObject entry = this.selectedEntry();
                    if (entry != null) {
                        JsonObject copy = entry.deepCopy();
                        copy.remove("id");
                        if (this.editingTemplates) {
                            copy.addProperty("name", this.uniqueTemplateName(entry.get("name").getAsString()));
                        }

                        this.entries.add(this.selected + 1, copy);
                        this.dirty = true;
                        this.refreshEntryList(false);
                        this.entryList.reveal();
                        this.select(this.selected + 1);
                    }
                },
                this.accent
            )
        );
        this.deleteEntryButton = (ConfigIconButton)this.addRenderableWidget(
            new ConfigIconButton(
                this.listLeft() + (buttonWidth + 4) * 2,
                manageY,
                buttonWidth,
                ConfigIconButton.Icon.TRASH,
                Component.translatable("tooltipoverhaul.config.frames.delete"),
                button -> {
                    if (this.selected >= 0 && this.selected < this.entries.size()) {
                        this.entries.remove(this.selected);
                        this.dirty = true;
                        this.refreshEntryList(false);
                        this.select(Math.min(this.selected, this.entries.size() - 1));
                    }
                },
                this.accent
            )
        );
        int searchWidth = Math.min(200, this.width / 3);
        int searchX = this.width - searchWidth - 14;
        int searchY = 14;
        this.searchBox = new SearchBox(this.font, searchX, 14, searchWidth, 16, this.accent);
        this.searchBox.setResponder(query -> {
            this.searchQuery = query;
            this.sectionTabs.setHidden(!query.isBlank());
            this.rebuildVisibleRows();
            this.formScroll = 0.0;
            this.formRevealAt = -1L;
            this.hoveredRow = null;
        });
        this.addRenderableWidget(this.searchBox);
        if (!this.searchQuery.isEmpty()) {
            this.searchBox.setValue(this.searchQuery);
        }

        this.sectionTabs.setHidden(!this.searchQuery.isBlank());
        this.layoutEntryButtons();
    }

    private ConfigNavigationList<JsonObject> createEntryList() {
        ConfigNavigationList.Adapter<JsonObject> adapter = new ConfigNavigationList.Adapter<JsonObject>() {
            {
                Objects.requireNonNull(FrameEditorScreen.this);
            }

            public Component label(JsonObject entry, int index) {
                int sourceIndex = FrameEditorScreen.identityIndexOf(FrameEditorScreen.this.entries, entry);
                return Component.literal(FrameEditorScreen.this.labelFor(entry, sourceIndex >= 0 ? sourceIndex : index));
            }

            public int rowHeight(JsonObject entry, int index, int contentWidth) {
                int textWidth = Math.max(4, contentWidth - 42);
                int lines = Math.max(1, FrameEditorScreen.this.font.split(this.label(entry, index), textWidth).size());
                return Math.max(22, lines * 9 + Math.max(0, lines - 1) + 6);
            }

            public int leadingWidth(JsonObject entry, int index) {
                return 20;
            }

            public int trailingWidth(JsonObject entry, int index) {
                return 14;
            }

            public boolean wrapLabel(JsonObject entry, int index) {
                return true;
            }

            public void renderLeading(
                GuiGraphicsExtractor graphics, JsonObject entry, int index, int x, int y, int rowHeight, int alpha, boolean selected, boolean hovered
            ) {
                FrameEditorScreen.this.previewPanel.renderListIcon(graphics, entry, x, y + (rowHeight - 2 - 16) / 2, alpha / 255.0F);
            }

            public void renderTrailing(
                GuiGraphicsExtractor graphics, JsonObject entry, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered
            ) {
                ConfigIconButton.drawIcon(
                    graphics,
                    ConfigIconButton.Icon.ALIGN,
                    right - ConfigIconButton.Icon.ALIGN.width,
                    y + (rowHeight - ConfigIconButton.Icon.ALIGN.height) / 2,
                    ColorUtils.withAlpha(selected ? FrameEditorScreen.this.accent : 5263440, alpha)
                );
            }
        };
        ConfigNavigationList<JsonObject> list = new ConfigNavigationList<>(
            this.listLeft(),
            this.listTop(),
            this.listWidth(),
            this.listBottom() - this.listTop(),
            Component.literal(I18n.get("tooltipoverhaul.config.frames.entries", new Object[0]).toUpperCase(Locale.ROOT)),
            this.accent,
            this.entries,
            adapter,
            index -> {
                this.applyFocused();
                if (index >= 0 && index < this.entries.size()) {
                    this.select(index);
                }
            },
            (from, target) -> {
                this.moveEntry(target);
                this.rebuildRows();
            }
        );
        list.setReorderingEnabled(true);
        list.setSelectedIndex(this.selected);
        return list;
    }

    private void layoutEntryButtons() {
        if (this.createEntryButton != null && this.cloneEntryButton != null && this.deleteEntryButton != null && this.libraryEntryButton != null) {
            int buttonWidth = Math.max(1, (this.listWidth() - 12) / 4);
            int y = this.listBottom() + 4;
            ConfigIconButton[] buttons = new ConfigIconButton[]{this.createEntryButton, this.cloneEntryButton, this.deleteEntryButton, this.libraryEntryButton};

            for (int i = 0; i < buttons.length; i++) {
                buttons[i].setX(this.listLeft() + (buttonWidth + 4) * i);
                buttons[i].setY(y);
                buttons[i].setWidth(buttonWidth);
            }
        }
    }

    private static String normalizeSearch(String value) {
        return value.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String fieldDescription(String key) {
        String descriptionKey = "tooltipoverhaul.config.frames.field." + key + ".desc";
        return Language.getInstance().has(descriptionKey) ? I18n.get(descriptionKey, new Object[0]) : "";
    }

    private static String[] withInherit(String[] options) {
        String[] all = new String[options.length + 1];
        all[0] = "inherit";
        System.arraycopy(options, 0, all, 1, options.length);
        return all;
    }

    static String fieldLabel(String key) {
        String langKey = "tooltipoverhaul.config.frames.field." + key;
        return Language.getInstance().has(langKey)
            ? I18n.get(langKey, new Object[0])
            : ConfigScreenStyle.prettify(key.replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT));
    }

    private static String optionLabel(String value) {
        String key = "tooltipoverhaul.config.frames.option." + value;
        return Language.getInstance().has(key) ? I18n.get(key, new Object[0]) : ConfigScreenStyle.prettify(value);
    }

    private String readChoice(JsonObject entry, FrameFieldSchema.FieldSpec spec, String[] options) {
        if (entry.has(spec.key()) && entry.get(spec.key()).isJsonPrimitive()) {
            String raw = spec.key().equals("extends")
                ? entry.get(spec.key()).getAsString().trim()
                : entry.get(spec.key()).getAsString().trim().toLowerCase(Locale.ROOT);
            if (spec.key().equals("previewPanelSideTriangles")) {
                return PreviewPanelDecorations.SideTriangles.fromString(raw).name().toLowerCase(Locale.ROOT);
            } else {
                for (String option : options) {
                    if (option.equals(raw)) {
                        return option;
                    }
                }

                return options[0];
            }
        } else {
            return options[0];
        }
    }

    private void writeChoice(JsonObject entry, FrameFieldSchema.FieldSpec spec, String value) {
        if ("inherit".equals(value)) {
            entry.remove(spec.key());
        } else if (spec.kind() == FrameFieldSchema.Kind.BOOL) {
            entry.addProperty(spec.key(), Boolean.parseBoolean(value));
        } else {
            entry.addProperty(spec.key(), value);
        }

        this.markDirty();
        this.refreshInheritedText();
    }

    private String readText(JsonObject entry, FrameFieldSchema.FieldSpec spec) {
        return FrameFieldDefaults.read(this.root, entry, spec.key(), this.resolveListStack(entry));
    }

    private void writeText(JsonObject entry, FrameFieldSchema.FieldSpec spec, String raw) {
        String value = raw.trim();
        if (this.editingTemplates && spec.key().equals("name") && entry.has("name") && !value.isEmpty()) {
            String old = entry.get("name").getAsString();

            for (List<JsonObject> group : List.of(this.frameEntries, this.templateEntries)) {
                for (JsonObject dependent : group) {
                    if (dependent.has("extends") && dependent.get("extends").getAsString().equals(old)) {
                        dependent.addProperty("extends", value);
                    }
                }
            }
        }

        if (value.isEmpty()) {
            entry.remove(spec.key());
            this.markDirty();
        } else {
            switch (spec.kind()) {
                case LIST:
                case COLOR_LIST:
                    JsonArray array = new JsonArray();

                    for (String partx : value.split(",")) {
                        if (!partx.trim().isEmpty()) {
                            array.add(partx.trim());
                        }
                    }

                    entry.add(spec.key(), array);
                    break;
                case TUPLE_LIST:
                    JsonArray tuples = new JsonArray();

                    for (String part : value.split("(?<=\\))\\s*[,;]\\s*")) {
                        if (!part.trim().isEmpty()) {
                            tuples.add(part.trim());
                        }
                    }

                    entry.add(spec.key(), tuples);
                    break;
                case INT:
                    try {
                        entry.addProperty(spec.key(), Integer.parseInt(value));
                        break;
                    } catch (NumberFormatException var11) {
                        return;
                    }
                case FLOAT:
                    try {
                        entry.addProperty(spec.key(), Float.parseFloat(value));
                        break;
                    } catch (NumberFormatException var10) {
                        return;
                    }
                case COLOR_INT:
                    if (!value.startsWith("#") && !value.startsWith("0x") && !value.startsWith("0X")) {
                        return;
                    }

                    entry.addProperty(spec.key(), ConfigColorParser.parseColor(value));
                    break;
                default:
                    entry.addProperty(spec.key(), raw);
            }

            this.markDirty();
        }
    }

    private void rebuildRows() {
        this.syncRoot();
        this.rows.clear();
        this.visibleRows.clear();
        JsonObject entry = this.selectedEntry();
        if (entry != null) {
            List<ConfigSectionTabs.Tab> tabs = new ArrayList<>();
            tabs.add(new ConfigSectionTabs.Tab(null, I18n.get("tooltipoverhaul.config.category.all", new Object[0])));
            String currentSection = "";
            FrameEditorScreen.FieldRow pendingSection = null;

            for (Object item : FrameFieldSchema.SECTIONS_AND_FIELDS) {
                if (item instanceof String section) {
                    currentSection = section;
                    pendingSection = new FrameEditorScreen.FieldRow(section);
                } else if (item instanceof FrameFieldSchema.FieldSpec spec && (!this.editingTemplates || !TEMPLATE_HIDDEN_FIELDS.contains(spec.key()))) {
                    if (pendingSection != null) {
                        this.rows.add(pendingSection);
                        tabs.add(new ConfigSectionTabs.Tab(currentSection, I18n.get("tooltipoverhaul.config.frames.section." + currentSection, new Object[0])));
                        pendingSection = null;
                    }

                    this.rows.add(new FrameEditorScreen.FieldRow(spec, entry, currentSection));
                }
            }

            this.sectionTabs.setTabs(tabs);
            this.rebuildVisibleRows();
        }
    }

    private void rebuildVisibleRows() {
        this.visibleRows.clear();
        if (this.searchQuery.isBlank()) {
            String section = this.sectionTabs.selected();

            for (FrameEditorScreen.FieldRow row : this.rows) {
                if (section != null && !section.equals(row.containingSection)) {
                    hideRow(row);
                } else {
                    this.visibleRows.add(row);
                }
            }
        } else {
            FrameEditorScreen.FieldRow sectionRow = null;
            boolean sectionMatches = false;
            boolean sectionAdded = false;

            for (FrameEditorScreen.FieldRow rowx : this.rows) {
                if (rowx.section != null) {
                    sectionRow = rowx;
                    sectionMatches = rowx.matchesSearch(this.searchQuery);
                    sectionAdded = false;
                } else if (!sectionMatches && !rowx.matchesSearch(this.searchQuery)) {
                    hideRow(rowx);
                } else {
                    if (sectionRow != null && !sectionAdded) {
                        this.visibleRows.add(sectionRow);
                        sectionAdded = true;
                    }

                    this.visibleRows.add(rowx);
                }
            }

            for (FrameEditorScreen.FieldRow rowxx : this.rows) {
                if (!this.visibleRows.contains(rowxx)) {
                    hideRow(rowxx);
                }
            }
        }
    }

    private static void hideRow(FrameEditorScreen.FieldRow row) {
        row.swatchHits.clear();
        if (row.widget != null) {
            row.widget.setY(-1000);
            if (row.replay != null) {
                row.replay.setY(-1000);
            }
        }
    }

    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        ConfigScreenStyle.restoreGuiRenderState(graphics);
        this.clampPanelWidths();
        this.layoutEntryButtons();
        String sourceLabel = this.source.primary() ? I18n.get("tooltipoverhaul.config.frames.subtitle", new Object[0]) : this.source.location().toString();
        this.renderScreenShell(
            graphics, this.font.plainSubstrByWidth(sourceLabel, Math.max(60, (this.searchBox == null ? this.width : this.searchBox.getX()) - 30))
        );
        this.renderHeader(graphics);
        this.renderList(graphics, mouseX, mouseY, partialTick);
        this.renderForm(graphics, mouseX, mouseY, partialTick);
        ConfigScreenStyle.restoreGuiRenderState(graphics);
        this.renderPreview(graphics, mouseX, mouseY);
        ConfigScreenStyle.restoreGuiRenderState(graphics);
        this.renderPanelSplitters(graphics, mouseX, mouseY);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.renderFieldTooltip(graphics);
        this.renderModalLayer(graphics, mouseX, mouseY, partialTick);
    }

    private void renderPanelSplitters(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.renderPanelSplitter(graphics, this.listSplitterX(), this.draggingListSplitter || this.overListSplitter(mouseX, mouseY));
        this.renderPanelSplitter(graphics, this.previewSplitterX(), this.draggingPreviewSplitter || this.overPreviewSplitter(mouseX, mouseY));
    }

    private void renderPanelSplitter(GuiGraphicsExtractor graphics, int x, boolean active) {
        int color = active ? ColorUtils.withAlpha(ColorUtils.dimAccent(this.accent), 208) : 808332850;
        graphics.fill(x, this.formTop() + 5, x + 1, this.formBottom() - 5, color);
        if (active) {
            int middleY = (this.formTop() + this.formBottom()) / 2;
            ConfigIconButton.Icon icon = ConfigIconButton.Icon.RESIZE_PANEL;
            ConfigIconButton.drawIcon(graphics, icon, x - (icon.width - 1) / 2, middleY - icon.height / 2, color);
        }
    }

    private void renderHeader(GuiGraphicsExtractor graphics) {
        int tagY = 46 - 9 + 1;
        if (this.dirty) {
            String tag = !this.draftError.isEmpty()
                ? I18n.get("tooltipoverhaul.config.frames.draft_error", new Object[0])
                : I18n.get("tooltipoverhaul.config.frames." + (this.document.hasDraft() ? "draft_saved" : "unsaved"), new Object[0]);
            graphics.text(this.font, tag, this.width - this.font.width(tag) - 14, tagY, -20416, false);
        } else {
            float fade = this.savedFlashAt > 0L ? 1.0F - Mth.clamp((float)(Util.getMillis() - this.savedFlashAt) / 1600.0F, 0.0F, 1.0F) : 0.0F;
            if (fade > 0.06F) {
                String tag = I18n.get("tooltipoverhaul.config.frames.saved", new Object[0]);
                graphics.text(this.font, tag, this.width - this.font.width(tag) - 14, tagY, ColorUtils.withAlpha(6277994, (int)(255.0F * fade)), false);
            }
        }
    }

    private void renderList(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.entryList != null) {
            this.entryList.setBounds(this.listLeft(), this.listTop(), this.listWidth(), this.listBottom() - this.listTop());
            this.entryList.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    private String labelFor(JsonObject entry, int index) {
        if (entry.has("name") && entry.get("name").isJsonPrimitive()) {
            String name = entry.get("name").getAsString().trim();
            if (!name.isEmpty()) {
                return name;
            }
        }

        return I18n.get("tooltipoverhaul.config.frames.entry", new Object[]{index + 1});
    }

    private void renderForm(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.swatchHintHovered = false;
        int x0 = this.formLeft();
        int y0 = this.formTop();
        int x1 = this.formRight();
        int y1 = this.formBottom();
        ConfigScreenStyle.drawCard(graphics, x0, y0, x1, y1, -435089133, -14474457);
        if (this.selectedEntry() == null) {
            String empty = I18n.get(this.loadFailed ? "tooltipoverhaul.config.frames.load_failed" : "tooltipoverhaul.config.frames.no_selection", new Object[0]);
            graphics.text(this.font, empty, x0 + (x1 - x0 - this.font.width(empty)) / 2, (y0 + y1) / 2 - 4, -11184811, false);
        } else {
            long now = Util.getMillis();
            if (this.formRevealAt < 0L) {
                this.formRevealAt = now;
            }

            if (this.visibleRows.isEmpty()) {
                String empty = I18n.get("tooltipoverhaul.config.empty_search", new Object[]{this.searchQuery});
                graphics.text(this.font, empty, x0 + (x1 - x0 - this.font.width(empty)) / 2, (this.formViewportTop() + y1) / 2 - 4, -11184811, false);
            } else {
                this.formScroll = Mth.clamp(this.formScroll, 0.0, this.maxFormScroll());
                int viewportTop = this.formViewportTop();
                int rowsAnchor = this.formRowsAnchor();
                int tabsAlpha = Math.round(255.0F * AnimationUtils.easeOutCubic(Mth.clamp((float)(now - this.openedAt) / 170.0F, 0.0F, 1.0F)));
                graphics.enableScissor(x0, viewportTop, x1, y1 - 2);
                this.sectionTabs.render(graphics, mouseX, mouseY, tabsAlpha);
                boolean mouseInForm = mouseX >= x0 && mouseX < x1 - 10 && mouseY >= viewportTop && mouseY < y1;
                FrameEditorScreen.FieldRow hoverCandidate = null;
                int y = rowsAnchor + 4;

                for (int rowIndex = 0; rowIndex < this.visibleRows.size(); rowIndex++) {
                    y += this.rowGapBefore(rowIndex);
                    FrameEditorScreen.FieldRow row = this.visibleRows.get(rowIndex);
                    row.currentY = y;
                    int baseRowLeft = x0 + 6;
                    int baseRowRight = x1 - 8;
                    if (row.widget != null) {
                        row.recalcHeight(baseRowRight - baseRowLeft);
                    }

                    if (y + row.height >= viewportTop && y <= y1) {
                        float entrance = AnimationUtils.easeOutCubic(
                            Mth.clamp((float)(now - this.formRevealAt - Math.min(rowIndex, 12) * 35L) / 170.0F, 0.0F, 1.0F)
                        );
                        int slide = Math.round((1.0F - entrance) * 16.0F);
                        int entranceAlpha = Math.round(255.0F * entrance);
                        if (row.section != null) {
                            String label = I18n.get("tooltipoverhaul.config.frames.section." + row.section, new Object[0]);
                            ConfigScreenStyle.renderSectionHeader(
                                graphics, this.font, label, baseRowLeft + slide, y, baseRowRight - baseRowLeft, this.accent, entranceAlpha
                            );
                        } else if (row.spec != null && row.widget != null) {
                            boolean rowHovered = mouseInForm && mouseX >= baseRowLeft && mouseX < baseRowRight && mouseY >= y && mouseY < y + row.height;
                            row.render(graphics, rowIndex, y, baseRowLeft, baseRowRight - baseRowLeft, mouseX, mouseY, rowHovered, entrance, partialTick);
                            if (rowHovered && mouseX < row.widget.getX() - 20) {
                                hoverCandidate = row;
                            }
                        }
                    } else {
                        row.swatchHits.clear();
                        if (row.widget != null) {
                            row.widget.setY(-1000);
                            if (row.replay != null) {
                                row.replay.setY(-1000);
                            }
                        }
                    }

                    y += row.height;
                }

                if (this.sectionTabs.visible()) {
                    graphics.fill(x0 + 6, rowsAnchor, x1 - 8, rowsAnchor + 1, Math.round(32 * tabsAlpha / 255.0F) << 24 | 16777215);
                }

                graphics.disableScissor();
                if (hoverCandidate != this.hoveredRow) {
                    this.hoveredRow = hoverCandidate;
                    this.hoveredRowSince = Util.getMillis();
                }

                if (this.hoveredRow != null) {
                    this.hoverMouseX = mouseX;
                    this.hoverMouseY = mouseY;
                }

                this.renderScrollbar(graphics, this.formBarGeometry(), x1, mouseX, mouseY);
            }
        }
    }

    private void renderRowReset(GuiGraphicsExtractor graphics, FrameEditorScreen.FieldRow row, int mouseX, int mouseY, int widgetX, float hover, float entrance) {
        if (row.spec != null && row.widget != null && !(hover <= 0.3F) && row.isModified() && !(entrance <= 0.0F)) {
            int leftmost = row.replay != null ? widgetX - 22 : widgetX;

            for (int[] hit : row.swatchHits) {
                leftmost = Math.min(leftmost, hit[0]);
            }

            int resetX = leftmost - 22;
            int resetY = row.widget.getY() + (row.widget.getHeight() - 18) / 2;
            boolean hovered = mouseX >= resetX && mouseX < resetX + 18 && mouseY >= resetY && mouseY < resetY + 18;
            int alpha = (int)(255.0F * entrance * (hover - 0.3F) / 0.7F);
            ConfigScreenStyle.drawCard(
                graphics,
                resetX,
                resetY,
                resetX + 18,
                resetY + 18,
                ColorUtils.withAlpha(hovered ? 2105380 : 1710620, alpha),
                ColorUtils.withAlpha(hovered ? ColorUtils.dimAccent(this.accent) : 3026482, alpha)
            );
            ConfigIconButton.drawIcon(
                graphics,
                ConfigIconButton.Icon.REPEAT,
                resetX + (18 - ConfigIconButton.Icon.REPEAT.width) / 2,
                resetY + (18 - ConfigIconButton.Icon.REPEAT.height) / 2,
                hovered ? ColorUtils.withAlpha(this.accent & 16777215, alpha) : ColorUtils.withAlpha(9079434, alpha)
            );
            row.swatchHits.add(new int[]{resetX, resetY, -4, 18});
        }
    }

    private void resetRow(FrameEditorScreen.FieldRow row) {
        if (row.spec != null && row.entry != null) {
            if (row.widget instanceof EditBox box && this.focusedBox == box) {
                box.setFocused(false);
                this.focusedBox = null;
            }

            row.entry.remove(row.spec.key());
            if (row.widget instanceof ConfigOptionButton<?> options) {
                options.setCurrent("inherit");
            }

            this.markDirty();
            this.refreshInheritedText();
        }
    }

    private void renderRowSwatches(GuiGraphicsExtractor graphics, FrameEditorScreen.FieldRow row, int mouseX, int mouseY, float textFade) {
        row.swatchHits.clear();
        if (row.spec != null && row.widget != null && !(textFade < 0.5F)) {
            FrameFieldSchema.Kind kind = row.spec.kind();
            if ("texture".equals(row.spec.key()) && row.widget instanceof EditBox) {
                int catalogX = row.widget.getX() - 22;
                int catalogY = row.widget.getY();
                boolean hovered = mouseX >= catalogX && mouseX < catalogX + 18 && mouseY >= catalogY && mouseY < catalogY + 18;
                int iconColor = hovered ? this.accent : -8355712;
                graphics.fill(catalogX, catalogY, catalogX + 18, catalogY + 18, hovered ? -14277078 : -15066596);
                ConfigScreenStyle.drawNotchedBorder(
                    graphics, catalogX, catalogY, catalogX + 18, catalogY + 18, ConfigScreenStyle.buttonBorder(this.accent, hovered ? 1.0F : 0.0F)
                );
                ConfigIconButton.drawIcon(
                    graphics,
                    ConfigIconButton.Icon.MENU,
                    catalogX + (18 - ConfigIconButton.Icon.MENU.width) / 2,
                    catalogY + (18 - ConfigIconButton.Icon.MENU.height) / 2,
                    iconColor
                );
                row.swatchHits.add(new int[]{catalogX, catalogY, -3, 18});
            } else if (kind == FrameFieldSchema.Kind.LIST && row.widget instanceof EditBox) {
                int listX = row.widget.getX() - 22;
                int listY = row.widget.getY();
                boolean hovered = mouseX >= listX && mouseX < listX + 18 && mouseY >= listY && mouseY < listY + 18;
                graphics.fill(listX, listY, listX + 18, listY + 18, hovered ? -14277078 : -15066596);
                ConfigScreenStyle.drawNotchedBorder(
                    graphics, listX, listY, listX + 18, listY + 18, ConfigScreenStyle.buttonBorder(this.accent, hovered ? 1.0F : 0.0F)
                );
                ConfigIconButton.drawIcon(
                    graphics,
                    ConfigIconButton.Icon.MENU,
                    listX + (18 - ConfigIconButton.Icon.MENU.width) / 2,
                    listY + (18 - ConfigIconButton.Icon.MENU.height) / 2,
                    hovered ? this.accent : -8355712
                );
                row.swatchHits.add(new int[]{listX, listY, -2, 18});
            } else if ((kind == FrameFieldSchema.Kind.COLOR || kind == FrameFieldSchema.Kind.COLOR_INT || kind == FrameFieldSchema.Kind.COLOR_LIST)
                && row.widget instanceof EditBox box) {
                List var15 = colorParts(box.getValue(), kind);
                int swatchX = row.widget.getX() - 16;
                int swatchY = row.widget.getY() + 3;
                if (kind == FrameFieldSchema.Kind.COLOR_LIST && var15.size() < 3 || var15.isEmpty()) {
                    boolean hovered = mouseX >= swatchX && mouseX < swatchX + 12 && mouseY >= swatchY && mouseY < swatchY + 12;
                    graphics.fill(swatchX, swatchY, swatchX + 12, swatchY + 12, hovered ? -14277078 : -15066596);
                    ConfigScreenStyle.drawNotchedBorder(
                        graphics, swatchX, swatchY, swatchX + 12, swatchY + 12, ConfigScreenStyle.buttonBorder(this.accent, hovered ? 1.0F : 0.0F)
                    );
                    graphics.text(this.font, "+", swatchX + 4, swatchY + 2, hovered ? this.accent : -8355712, false);
                    row.swatchHits.add(new int[]{swatchX, swatchY, -1, 12});
                    swatchX -= 14;
                }

                for (int i = var15.size() - 1; i >= 0; i--) {
                    boolean hovered = mouseX >= swatchX && mouseX < swatchX + 12 && mouseY >= swatchY && mouseY < swatchY + 12;
                    this.swatchHintHovered |= hovered;
                    ConfigScreenStyle.drawColorSwatch(
                        graphics, swatchX, swatchY, 12, ConfigColorParser.parseColor((String)var15.get(i)), this.accent, hovered, 255
                    );
                    row.swatchHits.add(new int[]{swatchX, swatchY, i, 12});
                    swatchX -= 14;
                }
            }
        }
    }

    private static List<String> colorParts(String raw, FrameFieldSchema.Kind kind) {
        return (List<String>)(kind == FrameFieldSchema.Kind.COLOR_LIST
            ? ColorUtils.colorTokens(raw)
            : (raw.isBlank() ? new ArrayList<>() : new ArrayList<>(List.of(raw.trim()))));
    }

    private int totalFormHeight() {
        int total = 10 + this.sectionNavigationOffset();

        for (int rowIndex = 0; rowIndex < this.visibleRows.size(); rowIndex++) {
            FrameEditorScreen.FieldRow row = this.visibleRows.get(rowIndex);
            if (row.widget != null) {
                row.recalcHeight(Math.max(1, this.formRight() - this.formLeft() - 14));
            }

            total += this.rowGapBefore(rowIndex) + row.height;
        }

        return total;
    }

    private int rowGapBefore(int rowIndex) {
        return rowIndex > 0 && this.visibleRows.get(rowIndex - 1).section == null ? 4 : 0;
    }

    @Nullable
    private ConfigScroll.Geometry formBarGeometry() {
        return this.selectedEntry() == null
            ? null
            : ConfigScroll.fromContent(this.formViewportTop(), this.formBottom(), this.totalFormHeight(), this.formScroll);
    }

    private void renderScrollbar(GuiGraphicsExtractor graphics, @Nullable ConfigScroll.Geometry bar, int rightEdge, int mouseX, int mouseY) {
        ConfigScroll.render(graphics, rightEdge, bar, this.accent, mouseX, mouseY, this.draggingFormBar);
    }

    private double maxFormScroll() {
        return Math.max(0, this.totalFormHeight() - (this.formBottom() - this.formViewportTop()));
    }

    private void renderPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.previewPanel.setBounds(this.previewLeft(), this.formTop(), this.previewWidth(), this.formBottom() - this.formTop());
        this.previewPanel.render(graphics, this.font, this.width, this.height, mouseX, mouseY, this.validationError);
    }

    private void renderFieldTooltip(GuiGraphicsExtractor graphics) {
        if (this.hoveredRow != null
            && this.hoveredRow.spec != null
            && !this.modals.isOpen()
            && !this.previewPanel.isPanning()
            && !this.draggingFormBar
            && (this.entryList == null || !this.entryList.isDraggingEntry())
            && !this.draggingListSplitter
            && !this.draggingPreviewSplitter) {
            int maxWidth = 200;
            if (this.swatchHintHovered) {
                ConfigTooltipRenderer.render(
                    graphics,
                    this.font,
                    List.of(new ConfigTooltipRenderer.Section(this.font.split(Component.translatable("tooltipoverhaul.config.swatch_hint"), 200), 16777215)),
                    this.hoverMouseX,
                    this.hoverMouseY,
                    this.width,
                    this.height,
                    50,
                    this.accent,
                    1.0F
                );
            } else if (Util.getMillis() - this.hoveredRowSince >= 400L) {
                String key = this.hoveredRow.spec.key();
                List<FormattedCharSequence> lines = new ArrayList<>(
                    this.font
                        .split(
                            Component.translatable("tooltipoverhaul.config.frames.tooltip.key", new Object[]{key}).withStyle(style -> style.withColor(7368826)),
                            200
                        )
                );
                if (this.hoveredRow.entry != null && this.hoveredRow.widget instanceof EditBox) {
                    if (this.hoveredRow.isModified()) {
                        JsonObject withoutOverride = this.hoveredRow.entry.deepCopy();
                        withoutOverride.remove(key);
                        String fallback = FrameFieldDefaults.read(this.root, withoutOverride, key, this.resolveListStack(this.hoveredRow.entry));
                        lines.addAll(
                            this.font
                                .split(
                                    fallback.isBlank()
                                        ? Component.translatable("tooltipoverhaul.config.frames.tooltip.overridden")
                                            .withStyle(style -> style.withColor(12895428))
                                        : Component.translatable("tooltipoverhaul.config.frames.tooltip.default", new Object[]{fallback})
                                            .withStyle(style -> style.withColor(12895428)),
                                    200
                                )
                        );
                    } else {
                        lines.addAll(
                            this.font
                                .split(
                                    Component.translatable("tooltipoverhaul.config.frames.tooltip.using_default").withStyle(style -> style.withColor(9211020)),
                                    200
                                )
                        );
                    }
                }

                float fade = AnimationUtils.easeOutQuad(Mth.clamp((float)(Util.getMillis() - this.hoveredRowSince - 400L) / 120.0F, 0.0F, 1.0F));
                ConfigTooltipRenderer.render(
                    graphics,
                    this.font,
                    List.of(new ConfigTooltipRenderer.Section(lines, 16777215)),
                    this.hoverMouseX,
                    this.hoverMouseY,
                    this.width,
                    this.height,
                    50,
                    this.accent,
                    fade
                );
            }
        }
    }

    @Override
    protected boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT && this.overListSplitter(mouseX, mouseY)) {
            this.applyFocused();
            this.draggingListSplitter = true;
            this.hoveredRow = null;
            return true;
        } else if (button == InputConstants.MOUSE_BUTTON_LEFT && this.overPreviewSplitter(mouseX, mouseY)) {
            this.applyFocused();
            this.draggingPreviewSplitter = true;
            this.hoveredRow = null;
            return true;
        } else if (this.previewPanel.contains(mouseX, mouseY)) {
            this.applyFocused();
            return this.previewPanel.mouseClicked(GuiInput.click(mouseX, mouseY, button), false);
        } else if (this.entryList != null && this.entryList.mouseClicked(GuiInput.click(mouseX, mouseY, button), false)) {
            return true;
        } else {
            ConfigScroll.Geometry formBar = this.formBarGeometry();
            if (formBar != null
                && button == InputConstants.MOUSE_BUTTON_LEFT
                && mouseX >= this.formRight() - 10
                && mouseX < this.formRight()
                && mouseY >= formBar.top()
                && mouseY < formBar.bottom()) {
                if (mouseY >= formBar.thumbTop() && mouseY < formBar.thumbTop() + formBar.thumbHeight()) {
                    this.draggingFormBar = true;
                    this.barDragOffset = mouseY - formBar.thumbTop();
                } else {
                    this.formScroll = ConfigScroll.valueFromMouse(mouseY, formBar, this.maxFormScroll());
                }

                return true;
            } else if (mouseX >= this.formLeft() && mouseX < this.formRight() && mouseY >= this.formTop() && mouseY < this.formBottom()) {
                if (button == InputConstants.MOUSE_BUTTON_LEFT && this.selectedEntry() != null && this.sectionTabs.mouseClicked(mouseX, mouseY)) {
                    this.applyFocused();
                    this.applySection(this.sectionTabs.selected());
                    ConfigScreenStyle.playClickSound();
                    return true;
                } else {
                    for (FrameEditorScreen.FieldRow row : this.visibleRows) {
                        for (int[] hit : row.swatchHits) {
                            if (mouseX >= hit[0] && mouseX < hit[0] + hit[3] && mouseY >= hit[1] && mouseY < hit[1] + hit[3] && button == InputConstants.MOUSE_BUTTON_LEFT) {
                                if (hit[2] == -4) {
                                    this.resetRow(row);
                                } else if (hit[2] == -2) {
                                    this.openListEditor(row, (int)mouseX, (int)mouseY);
                                } else if (hit[2] == -3) {
                                    this.openFrameCatalog(row);
                                } else {
                                    this.openPicker(row, hit[2], (int)mouseX, (int)mouseY);
                                }

                                ConfigScreenStyle.playClickSound();
                                return true;
                            }
                        }
                    }

                    for (FrameEditorScreen.FieldRow row : this.visibleRows) {
                        if (row.widget != null) {
                            if (row.replay != null && row.replay.mouseClicked(GuiInput.click(mouseX, mouseY, button), false)) {
                                return true;
                            }

                            if (row.widget.mouseClicked(GuiInput.click(mouseX, mouseY, button), false)) {
                                if (row.widget instanceof EditBox box) {
                                    if (this.focusedBox != null && this.focusedBox != box) {
                                        this.focusedBox.setFocused(false);
                                    }

                                    this.focusedBox = box;
                                    box.setFocused(true);
                                } else {
                                    this.applyFocused();
                                }

                                return true;
                            }
                        }
                    }

                    this.applyFocused();
                    return true;
                }
            } else {
                this.applyFocused();
                return super.handleMouseClicked(mouseX, mouseY, button);
            }
        }
    }

    @Override
    protected boolean handleMouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingListSplitter && button == InputConstants.MOUSE_BUTTON_LEFT) {
            this.panelLayout.resizeLeft(mouseX);
            this.layoutEntryButtons();
            this.formScroll = Mth.clamp(this.formScroll, 0.0, this.maxFormScroll());
            return true;
        } else if (this.draggingPreviewSplitter && button == InputConstants.MOUSE_BUTTON_LEFT) {
            this.panelLayout.resizeRight(mouseX);
            this.previewPanel.setBounds(this.previewLeft(), this.formTop(), this.previewWidth(), this.formBottom() - this.formTop());
            this.previewPanel.clampPan();
            this.formScroll = Mth.clamp(this.formScroll, 0.0, this.maxFormScroll());
            return true;
        } else if (this.entryList != null && this.entryList.mouseDragged(GuiInput.click(mouseX, mouseY, button), dragX, dragY)) {
            return true;
        } else if (this.previewPanel.mouseDragged(dragX, dragY)) {
            return true;
        } else if (this.draggingFormBar) {
            ConfigScroll.Geometry bar = this.formBarGeometry();
            if (bar != null) {
                this.formScroll = ConfigScroll.valueFromDrag(mouseY, this.barDragOffset, bar, this.maxFormScroll());
            }

            return true;
        } else {
            return super.handleMouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
    }

    @Override
    protected boolean handleMouseReleased(double mouseX, double mouseY, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !this.draggingListSplitter && !this.draggingPreviewSplitter) {
            if (this.entryList != null && this.entryList.mouseReleased(GuiInput.click(mouseX, mouseY, button))) {
                return true;
            } else {
                this.previewPanel.mouseReleased();
                this.draggingFormBar = false;
                return super.handleMouseReleased(mouseX, mouseY, button);
            }
        } else {
            this.draggingListSplitter = false;
            this.draggingPreviewSplitter = false;
            return true;
        }
    }

    @Override
    protected boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.previewPanel.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        } else if (this.entryList != null && this.entryList.mouseScrolled(mouseX, mouseY, 0.0, delta)) {
            return true;
        } else if (mouseX >= this.formLeft() && mouseX < this.formRight()) {
            this.formScroll = Mth.clamp(this.formScroll - delta * 18.0, 0.0, this.maxFormScroll());
            return true;
        } else {
            return super.handleMouseScrolled(mouseX, mouseY, delta);
        }
    }

    @Override
    protected boolean handleKeyPressed(int key, int scancode, int modifiers) {
        if (this.entryList != null && this.entryList.isDraggingEntry() && key == InputConstants.KEY_ESCAPE) {
            this.entryList.cancelDrag();
            return true;
        } else if (key == InputConstants.KEY_F && GuiInput.hasControlDown() && this.searchBox != null) {
            this.applyFocused();
            this.setFocused(this.searchBox);
            this.searchBox.setFocused(true);
            return true;
        } else if (GuiInput.hasControlDown() && key == InputConstants.KEY_S) {
            this.applyFocused();
            this.save();
            return true;
        } else if (!GuiInput.hasAltDown() || key != InputConstants.KEY_UP && key != InputConstants.KEY_DOWN) {
            if (!GuiInput.hasControlDown() || key != InputConstants.KEY_PAGEUP && key != InputConstants.KEY_PAGEDOWN) {
                if (this.focusedBox != null && this.focusedBox.keyPressed(GuiInput.key(key, scancode, modifiers))) {
                    return true;
                } else {
                    return this.focusedBox != null && this.focusedBox.isFocused() && key != InputConstants.KEY_ESCAPE ? true : super.handleKeyPressed(key, scancode, modifiers);
                }
            } else {
                this.applyFocused();
                if (this.sectionTabs.cycle(key == InputConstants.KEY_PAGEUP ? -1 : 1)) {
                    this.applySection(this.sectionTabs.selected());
                    ConfigScreenStyle.playClickSound();
                }

                return true;
            }
        } else {
            this.moveEntry(this.selected + (key == InputConstants.KEY_UP ? -1 : 1));
            this.rebuildRows();
            if (this.entryList != null) {
                this.entryList.setSelectedIndex(this.selected);
                this.entryList.revealSelected();
            }

            return true;
        }
    }

    private void applySection(@Nullable String section) {
        this.sectionTabs.select(section);
        this.rebuildVisibleRows();
        this.formScroll = 0.0;
        this.formRevealAt = -1L;
        this.hoveredRow = null;
    }

    @Override
    protected boolean handleCharTyped(char chr, int modifiers) {
        return this.focusedBox != null && this.focusedBox.charTyped(GuiInput.character(chr, modifiers)) ? true : super.handleCharTyped(chr, modifiers);
    }

    @Override
    protected void tickBeforeModals() {
        if (this.entryList != null) {
            this.entryList.tickDrag();
        }
    }

    @Override
    protected void tickScreen() {
        if (this.dirty && Util.getMillis() >= this.nextDraftSaveAt) {
            this.preserveDraft();
            this.nextDraftSaveAt = Util.getMillis() + 2000L;
        }

        super.tickScreen();
    }

    private void applyFocused() {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            this.searchBox.setFocused(false);
            if (this.getFocused() == this.searchBox) {
                this.setFocused(null);
            }
        }

        if (this.focusedBox != null) {
            this.focusedBox.setFocused(false);
            this.focusedBox = null;
            this.refreshInheritedText();
        }
    }

    private void refreshInheritedText() {
        JsonObject entry = this.selectedEntry();
        if (entry != null) {
            for (FrameEditorScreen.FieldRow row : this.rows) {
                if (row.spec != null && !entry.has(row.spec.key()) && row.widget instanceof EditBox box && !box.isFocused()) {
                    box.setResponder(null);
                    box.setValue(this.readText(entry, row.spec));
                    box.setResponder(value -> this.writeText(entry, row.spec, value));
                }
            }
        }
    }

    public void onClose() {
        this.applyFocused();
        if (this.preserveDraft()) {
            this.previewPanel.close();
            this.returnToParent();
        }
    }

    private boolean preserveDraft() {
        if (this.dirty && !this.loadFailed) {
            String error = this.document.saveDraft();
            this.draftError = error == null ? "" : error;
            return error == null;
        } else {
            return true;
        }
    }

    public void removed() {
        this.applyFocused();
        this.rememberPage();
        this.preserveDraft();
        this.previewPanel.close();
        super.removed();
    }

    void selectPreviewItem(ItemStack stack) {
        this.previewPanel.selectStack(stack);
    }

    private void openListEditor(FrameEditorScreen.FieldRow row, int anchorX, int anchorY) {
        if (row.spec != null && row.widget instanceof EditBox) {
            this.applyFocused();
            this.modals.clear();
            if (("items".equals(row.spec.key()) || "enchantments".equals(row.spec.key())) && row.widget instanceof EditBox box) {
                boolean enchantments = "enchantments".equals(row.spec.key());
                Set<String> values = new LinkedHashSet<>();

                for (String part : box.getValue().split(",")) {
                    if (!part.isBlank()) {
                        Identifier id = Identifier.tryParse(part.trim());
                        String value = id != null ? id.toString() : part.trim();
                        if (!values.contains(value)) {
                            values.add(value);
                        }
                    }
                }

                List<SelectionPopup.Option> options = new ArrayList<>();
                if (enchantments) {
                    RegistryAccess registries = (RegistryAccess)(this.minecraft.level != null
                        ? this.minecraft.level.registryAccess()
                        : (this.minecraft.getConnection() != null ? this.minecraft.getConnection().registryAccess() : null));
                    if (registries != null) {
                        for (Reference<Enchantment> enchantment : registries.lookupOrThrow(Registries.ENCHANTMENT).listElements().toList()) {
                            String id = enchantment.key().identifier().toString();
                            ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(enchantment, 1));
                            options.add(new SelectionPopup.Option(id, Enchantment.getFullname(enchantment, 1).getString(), id, book));
                        }
                    }
                } else {
                    for (Item item : BuiltInRegistries.ITEM) {
                        if (item != Items.AIR) {
                            String id = BuiltInRegistries.ITEM.getKey(item).toString();
                            ItemStack stack = new ItemStack(item);

                            String name;
                            try {
                                name = stack.getHoverName().getString();
                            } catch (RuntimeException var14) {
                                name = id;
                            }

                            options.add(new SelectionPopup.Option(id, name, id, stack));
                        }
                    }
                }

                Set<String> known = new HashSet<>();

                for (SelectionPopup.Option option : options) {
                    known.add(option.value());
                }

                for (String value : values) {
                    if (!known.contains(value)) {
                        options.add(new SelectionPopup.Option(value, value, value, ItemStack.EMPTY));
                    }
                }

                options.sort(Comparator.comparing(SelectionPopup.Option::label, String.CASE_INSENSITIVE_ORDER).thenComparing(SelectionPopup.Option::value));
                this.modals
                    .open(
                        new SelectionPopup(
                            this.width,
                            this.height,
                            Component.translatable("tooltipoverhaul.config.frames." + (enchantments ? "enchantment_catalog" : "item_catalog")),
                            options,
                            values::contains,
                            valuex -> {
                                if (!values.remove(valuex)) {
                                    values.add(valuex);
                                }

                                box.setValue(String.join(", ", values));
                            },
                            true,
                            this.accent
                        )
                    );
            } else {
                EditBox box = (EditBox)row.widget;
                this.modals
                    .open(
                        new StringListEditor(
                            this.width,
                            this.height,
                            anchorX,
                            anchorY,
                            this.accent,
                            Component.literal(fieldLabel(row.spec.key())),
                            box.getValue(),
                            null,
                            box::setValue
                        )
                    );
            }
        }
    }

    private void openFrameCatalog(FrameEditorScreen.FieldRow row) {
        if (row.spec != null && row.widget instanceof EditBox box) {
            this.applyFocused();
            this.modals.clear();
            String var4 = box.getValue().trim();
            this.modals
                .open(
                    new SelectionPopup(
                        this.width,
                        this.height,
                        Component.translatable("tooltipoverhaul.config.frames.frame_catalog"),
                        frameCatalogOptions(var4),
                        var4::equals,
                        box::setValue,
                        false,
                        this.accent
                    )
                );
        }
    }

    static List<SelectionPopup.Option> frameCatalogOptions(String current) {
        List<SelectionPopup.Option> options = new ArrayList<>();
        Map<Identifier, Resource> textures = Minecraft.getInstance()
            .getResourceManager()
            .listResources("textures/overlay", locationx -> locationx.getPath().endsWith(".png"));

        for (Entry<Identifier, Resource> entry : textures.entrySet()) {
            Identifier location = entry.getKey();
            SelectionPopup.FramePreview preview = null;

            try (InputStream stream = entry.getValue().open()) {
                NativeImage image = NativeImage.read(stream);

                try {
                    preview = new SelectionPopup.FramePreview(location, image.getWidth(), image.getHeight());
                } catch (Throwable var13) {
                    if (image != null) {
                        try {
                            image.close();
                        } catch (Throwable var12) {
                            var13.addSuppressed(var12);
                        }
                    }

                    throw var13;
                }

                if (image != null) {
                    image.close();
                }
            } catch (Exception var15) {
                TooltipOverhaul.LOGGER.warn("Frame editor could not preview {}: {}", location, var15.getMessage());
            }

            String filename = location.getPath().substring(location.getPath().lastIndexOf(47) + 1);
            if (filename.endsWith(".png")) {
                filename = filename.substring(0, filename.length() - 4);
            }

            if (filename.endsWith("_frame")) {
                filename = filename.substring(0, filename.length() - 6);
            }

            options.add(
                new SelectionPopup.Option(
                    location.toString(), ConfigScreenStyle.prettify(filename), location.toString(), new ItemStack(Items.DIAMOND_SWORD), preview
                )
            );
        }

        if (!current.isEmpty() && options.stream().noneMatch(option -> option.value().equals(current))) {
            options.add(new SelectionPopup.Option(current, current, current, ItemStack.EMPTY));
        }

        options.sort(Comparator.comparing(SelectionPopup.Option::label, String.CASE_INSENSITIVE_ORDER).thenComparing(SelectionPopup.Option::value));
        return options;
    }

    private void openPicker(FrameEditorScreen.FieldRow row, int partIndex, int anchorX, int anchorY) {
        if (row.spec != null && row.widget instanceof EditBox box) {
            this.applyFocused();
            int var8 = -1;
            if (partIndex >= 0) {
                List<String> parts = colorParts(box.getValue(), row.spec.kind());
                if (partIndex < parts.size()) {
                    var8 = ConfigColorParser.parseColor(parts.get(partIndex));
                }
            }

            this.pickerRow = row;
            this.pickerPartIndex = partIndex;
            this.modals
                .open(
                    new ColorLevelPicker(
                        anchorX,
                        anchorY,
                        50,
                        this.width,
                        this.height,
                        this.accent,
                        var8,
                        row.spec.kind() == FrameFieldSchema.Kind.COLOR_INT,
                        argb -> this.pickerPartIndex = this.applyPickedColor(this.pickerRow, this.pickerPartIndex, argb)
                    )
                );
        }
    }

    private int applyPickedColor(FrameEditorScreen.FieldRow row, int partIndex, int argb) {
        if (row.spec != null && row.widget instanceof EditBox box) {
            FrameFieldSchema.Kind var9 = row.spec.kind();
            String formatted = ColorUtils.formatHex(argb, var9 == FrameFieldSchema.Kind.COLOR_INT);
            if (var9 != FrameFieldSchema.Kind.COLOR_LIST) {
                box.setValue(formatted);
                return 0;
            } else {
                List<String> parts = colorParts(box.getValue(), var9);
                int index = partIndex;
                if (partIndex >= 0 && partIndex < parts.size()) {
                    parts.set(partIndex, formatted);
                } else if (parts.size() < 3) {
                    parts.add(formatted);
                    index = parts.size() - 1;
                } else {
                    index = parts.size() - 1;
                    parts.set(index, formatted);
                }

                box.setValue(String.join(", ", parts));
                return index;
            }
        } else {
            return partIndex;
        }
    }

    private final class FieldRow extends ConfigFormEntry {
        @Nullable
        final FrameFieldSchema.FieldSpec spec;
        @Nullable
        final String section;
        final String containingSection;
        final String searchIndex;
        @Nullable
        final JsonObject entry;
        @Nullable
        ConfigIconButton replay;
        final List<int[]> swatchHits;

        FieldRow(String section) {
            Objects.requireNonNull(FrameEditorScreen.this);
            super();
            this.swatchHits = new ArrayList<>();
            this.spec = null;
            this.section = section;
            this.containingSection = section;
            this.entry = null;
            this.searchIndex = FrameEditorScreen.normalizeSearch(section + " " + I18n.get("tooltipoverhaul.config.frames.section." + section, new Object[0]));
            this.initialize(Component.empty(), "", null, section, FrameEditorScreen.this.accent, 20);
        }

        FieldRow(FrameFieldSchema.FieldSpec spec, JsonObject entry, String containingSection) {
            Objects.requireNonNull(FrameEditorScreen.this);
            super(
                Component.literal(FrameEditorScreen.fieldLabel(spec.key())),
                FrameEditorScreen.fieldDescription(spec.key()),
                null,
                spec.key(),
                FrameEditorScreen.this.accent,
                32
            );
            this.swatchHits = new ArrayList<>();
            this.spec = spec;
            this.section = null;
            this.containingSection = containingSection;
            this.entry = entry;
            this.searchIndex = FrameEditorScreen.normalizeSearch(
                spec.key()
                    + " "
                    + FrameEditorScreen.fieldLabel(spec.key())
                    + " "
                    + FrameEditorScreen.fieldDescription(spec.key())
                    + " "
                    + containingSection
                    + " "
                    + I18n.get("tooltipoverhaul.config.frames.section." + containingSection, new Object[0])
            );
            if (spec.key().equals("createTemplate")) {
                this.widget = new FlatButton(
                    0,
                    0,
                    this.widgetWidth(),
                    18,
                    Component.translatable("tooltipoverhaul.config.frames.extract_template"),
                    button -> FrameEditorScreen.this.extractTemplate(),
                    this.accent
                );
            } else if (spec.key().equals("specialEffect")) {
                this.widget = new FlatButton(
                    0,
                    0,
                    this.widgetWidth(),
                    18,
                    Component.translatable("tooltipoverhaul.config.frames.effect_editor"),
                    button -> {
                        FrameEditorScreen.this.applyFocused();
                        FrameEditorScreen.this.syncRoot();

                        try {
                            FrameEditorScreen.this.minecraft
                                .gui
                                .setScreen(
                                    new EffectEditorScreen(
                                        FrameEditorScreen.this,
                                        FrameEditorScreen.this.root,
                                        entry,
                                        FrameEditorScreen.this.previewPanel.selectedStack(),
                                        this.accent,
                                        draft -> {
                                            for (String key : List.of("specialEffect", "effectSettings")) {
                                                if (draft.has(key)) {
                                                    entry.add(key, draft.get(key).deepCopy());
                                                } else {
                                                    entry.remove(key);
                                                }
                                            }

                                            FrameEditorScreen.this.markDirty();
                                        }
                                    )
                                );
                        } catch (RuntimeException var5x) {
                            FrameEditorScreen.this.validationError = var5x.getMessage();
                        }
                    },
                    this.accent
                );
            } else if (spec.key().equals("vignettes")) {
                this.widget = new FlatButton(
                    0,
                    0,
                    this.widgetWidth(),
                    18,
                    Component.translatable("tooltipoverhaul.config.frames.vignette_editor"),
                    button -> {
                        FrameEditorScreen.this.applyFocused();
                        FrameEditorScreen.this.syncRoot();

                        try {
                            FrameEditorScreen.this.minecraft
                                .gui
                                .setScreen(
                                    new VignetteEditorScreen(
                                        FrameEditorScreen.this,
                                        FrameEditorScreen.this.root,
                                        entry,
                                        FrameEditorScreen.this.previewPanel.selectedStack(),
                                        this.accent,
                                        draft -> {
                                            if (draft.has("vignettes")) {
                                                entry.add("vignettes", draft.get("vignettes").deepCopy());
                                            } else {
                                                entry.remove("vignettes");
                                            }

                                            FrameEditorScreen.this.markDirty();
                                        }
                                    )
                                );
                        } catch (RuntimeException var5x) {
                            FrameEditorScreen.this.validationError = var5x.getMessage();
                        }
                    },
                    this.accent
                );
            } else if (spec.kind() != FrameFieldSchema.Kind.BOOL && spec.kind() != FrameFieldSchema.Kind.CHOICE) {
                StyledEditBox box = (StyledEditBox)(spec.key().equals("itemRating")
                    ? new LocalizedEditBox(FrameEditorScreen.this.minecraft.font, this.widgetWidth(), this.accent)
                    : new StyledEditBox(FrameEditorScreen.this.minecraft.font, 0, 0, this.widgetWidth(), 18, Component.empty(), this.accent));
                box.setMaxLength(spec.kind() == FrameFieldSchema.Kind.LIST ? 32767 : 1024);
                box.setValue(FrameEditorScreen.this.readText(entry, spec));
                box.setResponder(value -> FrameEditorScreen.this.writeText(entry, spec, value));
                this.widget = box;
            } else {
                String[] options = spec.key().equals("extends")
                    ? FrameEditorScreen.this.templateOptions(entry)
                    : (spec.kind() == FrameFieldSchema.Kind.BOOL ? FrameEditorScreen.BOOL_OPTIONS : FrameEditorScreen.withInherit(spec.options()));
                this.widget = new ConfigOptionButton<>(
                    0,
                    0,
                    this.widgetWidth(),
                    18,
                    Arrays.asList(options),
                    FrameEditorScreen.this.readChoice(entry, spec, options),
                    this.accent,
                    value -> value,
                    FrameEditorScreen::optionLabel,
                    value -> FrameEditorScreen.this.writeChoice(entry, spec, value),
                    () -> {},
                    FrameEditorScreen.this.modals,
                    FrameEditorScreen.this.width,
                    FrameEditorScreen.this.height
                );
            }

            if (spec.key().equals("tooltipAppearAnimation") || spec.key().equals("tooltipDisappearAnimation") || spec.key().equals("iconAppearAnimation")) {
                this.replay = new ConfigIconButton(
                    0, 0, 18, ConfigIconButton.Icon.PLAY, Component.translatable("tooltipoverhaul.config.frames.replay_animation"), button -> {
                        FrameEditorScreen.this.applyFocused();
                        if (spec.key().equals("iconAppearAnimation")) {
                            FrameEditorScreen.this.previewPanel.replayIconAnimation();
                        } else if (spec.key().equals("tooltipDisappearAnimation")) {
                            FrameEditorScreen.this.previewPanel.replayTooltipDisappearAnimation();
                        } else {
                            FrameEditorScreen.this.previewPanel.replayTooltipAnimation();
                        }
                    }, this.accent
                );
            }
        }

        @Override
        protected void prepareWidgetWidth(int rowWidth) {
            if (this.widget instanceof StyledEditBox box) {
                box.setBaseWidth(this.widgetWidth());
            } else if (this.widget != null) {
                this.widget.setWidth(this.widgetWidth());
            }
        }

        @Override
        protected int expandedWidgetWidth(int rowWidth) {
            return rowWidth - 16;
        }

        @Override
        boolean isModified() {
            return this.spec != null && this.entry != null && this.entry.has(this.spec.key());
        }

        @Override
        protected void renderAccessories(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, int widgetX, int widgetY, int alpha, float textFade, float entrance, float hover
        ) {
            if (this.replay != null) {
                this.replay.setX(widgetX - 22);
                this.replay.setY(widgetY);
                this.replay.setAlpha(entrance);
                this.replay.extractRenderState(graphics, mouseX, mouseY, 0.0F);
            }

            FrameEditorScreen.this.renderRowSwatches(graphics, this, mouseX, mouseY, textFade * entrance);
            FrameEditorScreen.this.renderRowReset(graphics, this, mouseX, mouseY, widgetX, hover, entrance);
        }

        int widgetWidth() {
            int formW = FrameEditorScreen.this.formRight() - FrameEditorScreen.this.formLeft();
            int available = Math.max(36, formW - 52);
            return Math.min(available, Math.min(130, Math.max(88, (int)(formW / 3.5F))));
        }

        boolean matchesSearch(String query) {
            for (String term : FrameEditorScreen.normalizeSearch(query).split("\\s+")) {
                if (!term.isEmpty() && !this.searchIndex.contains(term)) {
                    return false;
                }
            }

            return true;
        }
    }
}
