package dev.xylonity.tooltipoverhaul.client.screen.config;

import dev.xylonity.tooltipoverhaul.TooltipOverhaul;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameLoader;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameManager;
import dev.xylonity.tooltipoverhaul.client.frame.CustomFrameSource;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.xylonity.tooltipoverhaul.client.screen.config.ConfigScreenStyle.*;
import static dev.xylonity.tooltipoverhaul.client.util.ColorUtils.withAlpha;

public final class FrameSourceScreen extends AbstractConfigScreen {

    private List<Entry> sources = List.of();
    private List<Entry> visibleSources = List.of();

    private ResourceLocation selected = CustomFrameLoader.DEFAULT_SOURCE;
    private ConfigNavigationList<Entry> list;

    private SearchBox search;

    private FlatButton edit;
    private FlatButton restore;

    private String query = "";
    private String status = "";

    private boolean failed;
    private long clickedAt;

    private int panelX;
    private int panelWidth;
    private int listBottom;

    public FrameSourceScreen(Screen parent, int accent) {
        super(Component.literal("Tooltip Overhaul"), parent, accent);
    }

    public static Screen editorOrSelector(Screen parent, int accent) {
        final List<CustomFrameSource> sources = CustomFrameLoader.discoverSources(Minecraft.getInstance().getResourceManager(), TooltipOverhaul.PLATFORM.getConfigPath());
        return sources.size() == 1 && sources.get(0).primary() ? new FrameEditorScreen(parent, accent, sources.get(0)) : new FrameSourceScreen(parent, accent);
    }

    @Override
    protected void initScreen() {
        panelWidth = Math.max(80, Math.min(680, width - 24));
        panelX = (width - panelWidth) / 2;
        listBottom = Math.max(HEADER_HEIGHT + 74, height - FOOTER_HEIGHT - 52);
        sources = CustomFrameLoader.discoverSources(minecraft.getResourceManager(), TooltipOverhaul.PLATFORM.getConfigPath())
                .stream().map(source -> new Entry(source,
                        source.primary() ? "Tooltip Overhaul" : TooltipOverhaul.PLATFORM
                                .getModDisplayName(source.location().getNamespace()).orElse(source.location().getNamespace()),
                        source.customized(), source.hasDraft())).toList();

        search = addRenderableWidget(new SearchBox(font, panelX, HEADER_HEIGHT + 6, panelWidth, 16, accent));
        list = addRenderableWidget(new ConfigNavigationList<>(panelX, HEADER_HEIGHT + 28, panelWidth,
                listBottom - HEADER_HEIGHT - 28, Component.translatable(key("files")), accent, List.of(),
                new ConfigNavigationList.Adapter<>() {

                    @Override
                    public Component label(Entry entry, int index) {
                        return Component.literal(entry.name());
                    }

                    @Override
                    public Component description(Entry entry, int index) {
                        return Component.literal(entry.source().location().getNamespace() + "/" + relativePath(entry.source()));
                    }

                    @Override
                    public int trailingWidth(Entry entry, int index) {
                        return Math.max(font.width(state(entry)), entry.draft() ? font.width(Component.translatable(key("draft"))) : 0);
                    }

                    @Override
                    public void renderTrailing(GuiGraphics graphics, Entry entry, int index, int right, int y, int rowHeight, int alpha, boolean selected, boolean hovered) {
                        final Component state = state(entry);
                        final int stateY = y + (rowHeight - font.lineHeight * 2 - 2) / 2 + 1;
                        final int stateColor = !entry.source().primary() && entry.customized() ? accent : selected ? TEXT_DIM : TEXT_MUTED;
                        graphics.drawString(font, state, right - font.width(state), stateY, withAlpha(stateColor, alpha), false);
                        if (entry.draft()) {
                            final Component draft = Component.translatable(key("draft"));
                            graphics.drawString(font, draft, right - font.width(draft), stateY + font.lineHeight + 2, withAlpha(WARNING, alpha), false);
                        }

                    }

                }, index -> {
                    if (index >= 0 && index < visibleSources.size()) {
                        clicked(visibleSources.get(index).source().location());
                    }

                }));

        list.setReorderingEnabled(false);

        final int buttonWidth = Math.min(140, (panelWidth - 12) / 3);
        final int start = (width - buttonWidth * 3 - 12) / 2;
        final int buttonY = height - FOOTER_BUTTONS;
        edit = addRenderableWidget(new FlatButton(start, buttonY, buttonWidth, 18, Component.translatable(key("edit")), ignored -> openSelected(), accent, true).withEntranceAt(footerEntrance(0)));
        restore = addRenderableWidget(new FlatButton(start + buttonWidth + 6, buttonY, buttonWidth, 18, Component.translatable(key("restore")), ignored -> confirmRestore(), accent).withEntranceAt(footerEntrance(1)));
        addRenderableWidget(new FlatButton(start + (buttonWidth + 6) * 2, buttonY, buttonWidth, 18, Component.translatable("tooltipoverhaul.config.frames.back"), ignored -> onClose(), accent).withEntranceAt(footerEntrance(2)));
        search.setResponder(value -> { query = value; filter(); });
        search.setValue(query);

        filter();
    }

    private void clicked(ResourceLocation location) {
        final long now = Util.getMillis();
        final boolean again = location.equals(selected);
        if (again && now - clickedAt < 300L) {
            openSelected();
            return;
        }

        clickedAt = now;
        if (!again) {
            status = "";
            failed = false;
        }

        selected = location;
        updateButtons();
    }

    private void filter() {
        final String needle = query.toLowerCase(Locale.ROOT).trim();
        visibleSources = sources.stream().filter(entry -> (entry.name() + " " + entry.source().location() + " " + entry.source().packName()).toLowerCase(Locale.ROOT).contains(needle)).toList();
        list.setItems(visibleSources);
        int index = -1;
        for (int i = 0; i < visibleSources.size(); i++) {
            if (visibleSources.get(i).source().location().equals(selected)) {
                index = i;
            }

        }

        if (index < 0 && !visibleSources.isEmpty()) {
            index = 0;
            selected = visibleSources.get(0).source().location();
        }

        list.setSelectedIndex(index);
        list.resetScroll();

        updateButtons();
    }

    private Entry selection() {
        return visibleSources.stream().filter(entry -> entry.source().location().equals(selected)).findFirst().orElse(null);
    }

    private void updateButtons() {
        Entry entry = selection();
        edit.active = entry != null;
        restore.active = entry != null && !entry.source().primary() && entry.customized();
    }

    private void openSelected() {
        Entry entry = selection();
        if (entry != null) {
            minecraft.setScreen(new FrameEditorScreen(this, accent, entry.source()));
        }

    }

    private void confirmRestore() {
        Entry entry = selection();
        if (entry == null || !restore.active) {
            return;
        }

        modals.open(new ConfirmModal(width, height, accent, Component.translatable(key("restore_title")),
                Component.translatable(key("restore_confirm"), entry.name()), Component.translatable(key("restore")), () -> restore(entry)));
    }

    private void restore(Entry entry) {
        try {
            final Path backup = entry.source().restoreOriginal();
            CustomFrameManager.reset();
            CustomFrameManager.initialize();
            status = I18n.get(key("restored"), backup.getFileName());
            failed = false;
        }
        catch (Exception exception)  {
            TooltipOverhaul.LOGGER.error("Could not restore {}", entry.source().location(), exception);
            status = I18n.get(key("restore_failed"), exception.getMessage());
            failed = true;
        }

        rebuildWidgets();
    }

    @Override
    protected int titleX() {
        return panelX + ConfigNavigationList.TEXT_INSET;
    }

    @Override
    protected int titleRight() {
        return panelX + panelWidth;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        restoreGuiRenderState(graphics);
        renderScreenShell(graphics, I18n.get(key("subtitle")));

        final int infoBottom = height - FOOTER_HEIGHT;
        renderPanel(graphics, panelX, listBottom + 6, panelX + panelWidth, infoBottom);

        final Entry entry = selection();
        final int x = panelX + ConfigNavigationList.TEXT_INSET;
        final int y = listBottom + 14;
        final int textWidth = panelWidth - ConfigNavigationList.TEXT_INSET * 2;
        if (entry != null) {
            final String origin = entry.source().primary() ? I18n.get(key("user_file")) : I18n.get(key("origin"), entry.source().packName());
            graphics.drawString(font, ellipsize(font, origin, textWidth), x, y, opaque(TEXT_LABEL), false);

            final String path = TooltipOverhaul.PLATFORM.getConfigPath().toAbsolutePath().normalize().relativize(entry.source().file().toAbsolutePath().normalize()).toString();
            graphics.drawString(font, ellipsize(font, path, textWidth), x, y + 12, opaque(TEXT_MUTED), false);

            final String hint = status.isEmpty() ? I18n.get(key(entry.draft() ? "draft_hint" : entry.source().primary() ? "primary_hint" : entry.customized() ? "custom_hint" : "original_hint")) : status;
            graphics.drawString(font, ellipsize(font, hint, textWidth), x, y + 24, opaque(failed ? ERROR : TEXT_MUTED), false);
        }

        final boolean blocked = modals.isOpen();

        super.render(graphics, blocked ? -10000 : mouseX, blocked ? -10000 : mouseY, partialTick);

        if (visibleSources.isEmpty()) {
            final Component empty = Component.translatable("tooltipoverhaul.config.empty_search", query);
            graphics.drawString(font, empty, (width - font.width(empty)) / 2, (HEADER_HEIGHT + 28 + listBottom) / 2, opaque(TEXT_MUTED), false);
        }

        if (entry != null && !blocked && mouseX >= panelX && mouseX < panelX + panelWidth && mouseY >= listBottom + 6 && mouseY < infoBottom) {
            final List<ConfigTooltipRenderer.Line> lines = new ArrayList<>();
            lines.add(ConfigTooltipRenderer.Line.of(Component.literal(entry.source().location().toString())));
            lines.add(ConfigTooltipRenderer.Line.of(Component.literal(entry.source().file().toString()), TEXT_DIM));
            if (!status.isEmpty()) {
                lines.add(ConfigTooltipRenderer.Line.of(Component.literal(status), failed ? ERROR : TEXT_DIM));
            }

            ConfigTooltipRenderer.render(graphics, font, lines, mouseX, mouseY, width, height, 1f);
        }

        renderModalLayer(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void tickScreen() {
        search.tick();
    }

    @Override
    protected boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_F && hasControlDown()) {
            setFocused(search);
            search.setFocused(true);
            return true;
        }

        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && (search.isFocused() || list.isFocused())) {
            openSelected();
            return true;
        }

        return super.handleKeyPressed(key, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        returnToParent();
    }

    private static String relativePath(CustomFrameSource source) {
        return source.location().getPath().substring("tooltipoverhaul/".length());
    }

    private static Component state(Entry entry) {
        return Component.translatable(key(entry.source().primary() ? "user_file" : entry.customized() ? "customized" : "original"));
    }

    private static String key(String name) {
        return "tooltipoverhaul.config.sources." + name;
    }

    private record Entry(
            CustomFrameSource source,
            String name,
            boolean customized,
            boolean draft
    ) {
        ;;
    }

}
