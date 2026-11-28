package com.ksorgh.yblknpc.client.gui.editor;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import com.ksorgh.yblknpc.api.client.EditorContext;
import com.ksorgh.yblknpc.api.client.EditorSection;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.ui.AnimatedFloat;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiEntityPreview;
import com.ksorgh.yblknpc.client.gui.ui.UiHost;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiPopup;
import com.ksorgh.yblknpc.client.gui.ui.UiTabBar;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.client.gui.ui.theme.UiTheme;
import com.ksorgh.yblknpc.data.SectionData;
import com.ksorgh.yblknpc.entity.NameVisibility;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.ClientNpcActions;
import com.ksorgh.yblknpc.network.NbtTransfer;

import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.Map;
import com.ksorgh.yblknpc.client.gui.editor.search.SettingsSearch;
import com.ksorgh.yblknpc.client.gui.editor.search.SearchLanguages;

/** The main NPC editor: a tab bar on the left, the tab's settings in the middle and a live preview on the right. */
public class NpcEditorScreen extends UiScreen {
    @Override protected boolean collectSettings() { return false; }

    private static final int HEADER = 24;
    private static final int FOOTER = 28;
    private static final int TAB_WIDTH = 112;
    private static final int PREVIEW_WIDTH = 110;
    private static int rememberedTab;

    private final EditorSession session;
    private final List<EditorTab> tabs;
    private int tab;
    private boolean saving;
    private UiScrollPanel content;
    private Transition transition;
    private int contentX;
    private int contentWidth;
    @Nullable
    private NpcEntity previewNpc;
    @Nullable
    private UiEntityPreview preview;
    @Nullable
    private UiTextField search;
    @Nullable
    private UiPopup searchPopup;
    @Nullable
    private List<SearchResult> searchIndex;
    private SettingsSearch searchEngine;
    private String indexedLanguage = "";
    private String pendingSearch = "";
    private long searchDue = Long.MAX_VALUE;
    private List<SettingsSearch.Match> searchMatches = List.of();
    private int searchSelection;
    /** A setting found by the search, highlighted after its tab opens. */
    @Nullable
    private UiForm.Entry highlight;

    private record SearchResult(int tab, UiForm.Entry entry) {
    }

    public NpcEditorScreen(EditorSession session) {
        super(Lang.gui("editor.title"), null);
        this.session = session;
        this.tabs = EditorTabs.create();
        this.tab = Mth.clamp(rememberedTab, 0, tabs.size() - 1);
    }

    public static void open(CompoundTag payload) {
        EditorSession session = new EditorSession(payload);
        ClientIndex.onContext(session.context());
        Minecraft.getInstance().setScreen(new NpcEditorScreen(session));
    }

    public EditorSession session() {
        return session;
    }

    @Nullable public NpcEntity modelPreview() { return previewEntity() instanceof NpcEntity npc ? npc : null; }

    public void markDirty(String section) {
        session.markDirty(section);
    }

    /** Sends an editor action about this NPC to the server. */
    public void sendAction(String action, CompoundTag data) {
        data.putUUID("Uuid", session.uuid());
        ClientNpcActions.send(session.entityId(), action, data);
    }

    @Override
    protected void build() {
        int w = Math.min(width - 12, 620);
        int h = Math.min(height - 12, 360);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel());
        panel.setBounds(px, py, w, h);

        panel.add(new Divider(true)).setBounds(px + 1, py + HEADER - 1, w - 2, 1);
        panel.add(new Divider(true)).setBounds(px + 1, py + h - FOOTER, w - 2, 1);
        int searchWidth = Math.min(150, w / 4);
        int searchX = px + w - 26 - searchWidth;
        int themeX = searchX - 4 - Theme.THEMES.size() * 18;
        panel.add(new HeaderTitle()).setBounds(px + 10, py, themeX - px - 14, HEADER);
        for (int i = 0; i < Theme.THEMES.size(); i++) {
            UiTheme theme = Theme.THEMES.get(i);
            panel.add(new UiButton(Component.empty(), () -> Theme.select(theme)).icon(themeIcon(theme))
                    .style(UiButton.Style.GHOST).selected(() -> Theme.current() == theme))
                    .tooltip(Lang.gui("theme." + theme.id()), Lang.gui("theme.tooltip"))
                    .setBounds(themeX + i * 18, py + 4, 16, 16);
        }
        search = panel.add(new UiTextField(Lang.gui("editor.search")));
        search.placeholder(Lang.gui("editor.search"));
        search.onChange(this::onSearch);
        search.tooltip(Lang.gui("editor.search"), Lang.gui("editor.search.tooltip"));
        search.setBounds(searchX, py + 4, searchWidth, 16);
        panel.add(new UiButton(Component.literal("✕"), this::onClose).style(UiButton.Style.GHOST))
                .tooltip(Lang.gui("editor.close"))
                .setBounds(px + w - 22, py + 4, 16, 16);

        int bodyTop = py + HEADER;
        int bodyBottom = py + h - FOOTER;
        List<UiTabBar.Tab> tabList = new ArrayList<>();
        for (EditorTab editorTab : tabs) {
            tabList.add(new UiTabBar.Tab(editorTab.title(), editorTab.icon()));
        }
        panel.add(new UiTabBar(tabList, () -> tab, this::selectTab)).setBounds(px + 4, bodyTop + 4, TAB_WIDTH, bodyBottom - bodyTop - 8);
        panel.add(new Divider(false)).setBounds(px + TAB_WIDTH + 8, bodyTop, 1, bodyBottom - bodyTop);

        boolean showPreview = w >= 470;
        int contentLeft = px + TAB_WIDTH + 9;
        int contentRight = showPreview ? px + w - PREVIEW_WIDTH - 9 : px + w - 2;
        if (showPreview) {
            panel.add(new Divider(false)).setBounds(contentRight, bodyTop, 1, bodyBottom - bodyTop);
            preview = panel.add(new UiEntityPreview(this::previewEntity));
            preview.setBounds(px + w - PREVIEW_WIDTH - 4, bodyTop + 4, PREVIEW_WIDTH, bodyBottom - bodyTop - 8);
        } else {
            preview = null;
        }
        transition = panel.add(new Transition());
        transition.setBounds(contentLeft, bodyTop, contentRight - contentLeft, bodyBottom - bodyTop);
        content = transition.add(new UiScrollPanel());
        content.setBounds(contentLeft, bodyTop + 1, contentRight - contentLeft, bodyBottom - bodyTop - 2);
        contentX = contentLeft + 8;
        contentWidth = contentRight - contentLeft - 18;

        int fy = py + h - FOOTER + (FOOTER - Theme.CONTROL_HEIGHT) / 2;
        int bw = Mth.clamp((w - 150) / 4, 56, 100);
        int statusWidth = w - bw * 4 - 44;
        if (statusWidth >= 40) {
            panel.add(new UiLabel(this::statusText)).setBounds(px + 12, fy, statusWidth, Theme.CONTROL_HEIGHT);
        }
        panel.add(new UiButton(Lang.gui("editor.save_close"), () -> save(true)).style(UiButton.Style.PRIMARY))
                .tooltip(Lang.gui("editor.save_close.tooltip"))
                .setBounds(px + w - 8 - bw, fy, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("editor.save"), () -> save(false)))
                .tooltip(Lang.gui("editor.save.tooltip"))
                .setBounds(px + w - 12 - bw * 2, fy, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("editor.delete"), this::confirmDelete).style(UiButton.Style.DANGER))
                .tooltip(Lang.gui("editor.delete"), Lang.gui("editor.delete.tooltip"))
                .setBounds(px + w - 16 - bw * 3, fy, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("editor.revert"), this::revert).style(UiButton.Style.GHOST))
                .tooltip(Lang.gui("editor.revert.tooltip"))
                .setBounds(px + w - 20 - bw * 4, fy, bw, Theme.CONTROL_HEIGHT);

        buildTab(false);
        searchPopup = null;
        // Index once after the content geometry exists; rebuilding the screen updates row coordinates.
        searchIndex = null;
        searchIndex();
    }

    private void selectTab(int index) {
        tab = index;
        rememberedTab = index;
        buildTab(true);
    }

    private static ItemStack themeIcon(UiTheme theme) {
        return new ItemStack(switch (theme.id()) {
            case "vanilla" -> Items.GRASS_BLOCK;
            case "light" -> Items.GLOWSTONE_DUST;
            default -> Items.INK_SAC;
        });
    }

    private void confirmDelete() {
        UiDialog.open(ui, Lang.gui("editor.delete"), Lang.gui("editor.delete.confirm"), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("editor.delete"), UiButton.Style.DANGER, () -> {
                    sendAction("remove", new CompoundTag());
                    session.clearDirty();
                    closeNow();
                })));
    }

    // ---- settings search -----------------------------------------------------------------------------------------

    /** Every labelled setting of every tab, found by building each tab once into a throwaway container. */
    private List<SearchResult> searchIndex() {
        if (searchIndex == null) {
            List<SearchResult> results = new ArrayList<>();
            SearchLanguages languages = new SearchLanguages();
            for (int i = 0; i < tabs.size(); i++) {
                int index = i;
                UiForm.recorder = entry -> results.add(new SearchResult(index, entry));
                try {
                    buildTabContent(tabs.get(i), new UiContainer());
                } catch (RuntimeException exception) {
                    com.mojang.logging.LogUtils.getLogger().warn("Cannot index NPC editor tab {}", tabs.get(i).id(), exception);
                } finally {
                    UiForm.recorder = null;
                }
            }
            // Also index settings currently hidden by a model, role, empty list or advanced section. Their keys
            // come from the same resource files as the real controls; no second, drifting list of settings exists.
            for (String tooltip : languages.english().keySet()) {
                if (!(tooltip.startsWith("gui.yblk_npc.editor.") || tooltip.startsWith("gui.yblk_npc.models.")) || !tooltip.endsWith(".tooltip")) continue;
                String key = tooltip.substring(0, tooltip.length() - ".tooltip".length());
                if (!languages.english().containsKey(key)) continue;
                for (int i = 0; i < tabs.size(); i++) {
                    if (key.startsWith("gui.yblk_npc.editor." + tabs.get(i).id() + ".")
                            || tabs.get(i).id().equals(com.ksorgh.yblknpc.data.NpcSections.APPEARANCE) && key.startsWith("gui.yblk_npc.models.")) {
                        results.add(new SearchResult(i, new UiForm.Entry(Component.translatable(key),
                                Component.translatable(tooltip), content.getY() + 6, Theme.ROW_HEIGHT)));
                        break;
                    }
                }
            }
            Map<String, SearchResult> unique = new LinkedHashMap<>();
            for (SearchResult result : results) unique.putIfAbsent(result.tab() + ":" + SearchLanguages.key(result.entry().label()), result);
            searchIndex = List.copyOf(unique.values());
            List<SettingsSearch.Document> documents = new ArrayList<>();
            for (int i = 0; i < searchIndex.size(); i++) {
                SearchResult result = searchIndex.get(i);
                List<String> names = languages.texts(result.entry().label());
                List<String> details = new ArrayList<>(languages.texts(tabs.get(result.tab()).title()));
                details.add(SearchLanguages.key(result.entry().label()));
                if (result.entry().tooltip() != null) details.addAll(languages.texts(result.entry().tooltip()));
                else if (languages.english().containsKey(SearchLanguages.key(result.entry().label()) + ".tooltip")) {
                    details.addAll(languages.texts(Component.translatable(SearchLanguages.key(result.entry().label()) + ".tooltip")));
                }
                documents.add(new SettingsSearch.Document(i, names, String.join(" ", details)));
            }
            searchEngine = new SettingsSearch(documents, languages.synonyms());
            indexedLanguage = Minecraft.getInstance().getLanguageManager().getSelected();
        }
        return searchIndex;
    }

    private void onSearch(String text) {
        pendingSearch = text;
        searchDue = Util.getMillis() + 120;
        searchSelection = 0;
        if (text.isBlank()) closeSearch();
    }

    private void closeSearch() {
        if (searchPopup != null) {
            ui.closePopup(searchPopup);
            searchPopup = null;
        }
    }

    private void showSearch() {
        closeSearch();
        if (pendingSearch.isBlank() || search == null || ui.getFocused() != search) return;
        searchIndex();
        searchMatches = searchEngine.find(pendingSearch, 10);
        boolean suggestions = searchMatches.isEmpty();
        if (suggestions) searchMatches = searchEngine.closest(pendingSearch, 3);
        UiPopup popup = new UiPopup();
        boolean similar = !searchMatches.isEmpty() && searchMatches.get(0).score() != 0;
        int heading = suggestions ? 28 : similar ? 14 : 0;
        int rows = Math.max(1, searchMatches.size());
        int popupWidth = Math.min(width - 8, Math.max(search.getWidth(), 260));
        popup.placeNear(search, popupWidth, Math.min(height - 8, rows * 25 + heading + 8), width, height);
        if (suggestions) {
            popup.add(new UiLabel(Lang.gui("editor.search.none")).color(Theme.TEXT_MUTED))
                    .setBounds(popup.getX() + 8, popup.getY() + 4, popupWidth - 16, 12);
            popup.add(new UiLabel(Lang.gui("editor.search.closest")).color(Theme.TEXT_MUTED))
                    .setBounds(popup.getX() + 8, popup.getY() + 17, popupWidth - 16, 12);
        } else if (similar) {
            popup.add(new UiLabel(Lang.gui("editor.search.similar")).color(Theme.TEXT_MUTED))
                    .setBounds(popup.getX() + 8, popup.getY() + 4, popupWidth - 16, 12);
        }
        UiScrollPanel rowsPanel = popup.add(new UiScrollPanel());
        rowsPanel.setBounds(popup.getX() + 3, popup.getY() + 4 + heading, popupWidth - 6, popup.getHeight() - heading - 8);
        for (int i = 0; i < searchMatches.size(); i++) {
            final int selection = i;
            SearchResult result = searchIndex.get(searchMatches.get(i).id());
            int rowY = rowsPanel.getY() + i * 25;
            rowsPanel.add(new UiButton(Component.empty(), () -> openResult(result)).style(UiButton.Style.GHOST)
                    .selected(() -> selection == searchSelection))
                    .tooltip(result.entry().label(), result.entry().tooltip() != null ? result.entry().tooltip() : tabs.get(result.tab()).title())
                    .setBounds(rowsPanel.getX() + 1, rowY, popupWidth - 10, 24);
            rowsPanel.add(new UiLabel(highlightMatch(result.entry().label())))
                    .setBounds(rowsPanel.getX() + 8, rowY + 2, popupWidth - 24, 12);
            rowsPanel.add(new UiLabel(tabs.get(result.tab()).title()).color(Theme.TEXT_MUTED))
                    .setBounds(rowsPanel.getX() + 8, rowY + 15, popupWidth - 24, 9);
        }
        rowsPanel.scrollTo(Math.max(0, searchSelection * 25 - rowsPanel.getHeight() + 25), false);
        searchPopup = popup;
        popup.onClosed(() -> { if (searchPopup == popup) searchPopup = null; });
        ui.openPopup(popup);
    }

    private Component highlightMatch(Component label) {
        String text = label.getString();
        List<String> terms = searchEngine.highlightTerms(pendingSearch);
        var matcher = java.util.regex.Pattern.compile("[\\p{L}\\p{N}]+").matcher(text);
        var result = Component.empty();
        int end = 0;
        while (matcher.find()) {
            result.append(text.substring(end, matcher.start()));
            String word = matcher.group();
            String normalized = SettingsSearch.normalize(word);
            boolean matches = terms.stream().anyMatch(term -> normalized.equals(term) || (term.length() >= 2 && normalized.startsWith(term))
                    || (Math.min(term.length(), normalized.length()) >= 4 && SettingsSearch.distance(term, normalized) <= 1));
            result.append(matches ? Component.literal(word).withStyle(style -> style.withColor(Theme.accent() & 0xFFFFFF).withBold(true))
                    : Component.literal(word));
            end = matcher.end();
        }
        return result.append(text.substring(end));
    }

    private void openResult(SearchResult result) {
        closeSearch();
        searchDue = Long.MAX_VALUE;
        tab = result.tab();
        rememberedTab = tab;
        // Rows move when another list entry, role or model becomes active. Resolve the destination again.
        List<UiForm.Entry> visible = new ArrayList<>();
        UiForm.recorder = visible::add;
        try { buildTabContent(tabs.get(tab), new UiContainer()); }
        finally { UiForm.recorder = null; }
        String key = SearchLanguages.key(result.entry().label());
        UiForm.Entry destination = visible.stream().filter(entry -> SearchLanguages.key(entry.label()).equals(key)).findFirst().orElse(null);
        if (destination == null) {
            destination = visible.stream().max(java.util.Comparator.comparingInt(entry -> commonPrefix(key, SearchLanguages.key(entry.label()))))
                    .orElse(result.entry());
            ui.toast(Lang.gui("editor.search.conditional"), Theme.WARNING);
        }
        highlight = destination;
        buildTab(true);
        content.scrollTo(Math.max(0, destination.y() - content.getY() - 40), true);
    }

    private static int commonPrefix(String a, String b) {
        int count = 0;
        while (count < Math.min(a.length(), b.length()) && a.charAt(count) == b.charAt(count)) count++;
        return count;
    }

    private void buildTab(boolean animate) {
        ui.setFocused(null);
        content.clear();
        content.scrollToTop();
        buildTabContent(tabs.get(tab), content);
        if (highlight != null) {
            content.add(new Highlight()).setBounds(contentX - 4, highlight.y() - 2, contentWidth + 8, highlight.height() + 4);
            highlight = null;
        }
        if (animate) {
            transition.play();
        }
    }

    /** Rebuilds the current tab in place, keeping the scroll position (e.g. after adding a list entry). */
    public void rebuildTab() {
        float scroll = (float) content.childScrollY();
        ui.setFocused(null);
        content.clear();
        buildTabContent(tabs.get(tab), content);
        content.scrollTo(scroll, false);
    }

    /** The tab's own settings with the sections addons put above and below them. */
    private void buildTabContent(EditorTab editorTab, UiContainer target) {
        int top = EditorExtensions.build(this, editorTab.id(), EditorSection.Placement.TOP, target, contentX, content.getY() + 6, contentWidth);
        editorTab.build(this, target, contentX, top, contentWidth);
        EditorExtensions.build(this, editorTab.id(), EditorSection.Placement.BOTTOM, target, contentX, target.contentBottom() + 8, contentWidth);
    }

    /** The editor as addons see it; {@code target} is where the current build puts widgets (null: the tab area). */
    public EditorContext context(@Nullable UiContainer target) {
        UiContainer area = target != null ? target : content;
        return new EditorContext() {
            @Override
            public int entityId() {
                return session.entityId();
            }

            @Override
            public UUID npcUuid() {
                return session.uuid();
            }

            @Override
            @Nullable
            public NpcEntity entity() {
                return session.entity();
            }

            @Override
            public <T extends SectionData> T section(String sectionId) {
                return session.get(sectionId);
            }

            @Override
            public void markDirty(String sectionId) {
                session.markDirty(sectionId);
            }

            @Override
            public boolean isDirty(String sectionId) {
                return session.isDirty(sectionId);
            }

            @Override
            public void reload(String sectionId, CompoundTag data) {
                SectionData section = session.get(sectionId);
                if (section != null) {
                    section.load(data);
                }
                rebuildTab();
            }

            @Override
            public void rebuild() {
                rebuildTab();
            }

            @Override
            public UiHost ui() {
                return ui;
            }

            @Override
            public UiContainer content() {
                return area;
            }

            @Override
            public CompoundTag serverContext() {
                return session.context();
            }

            @Override
            public Screen screen() {
                return NpcEditorScreen.this;
            }
        };
    }

    private void save(boolean close) {
        // Unfocusing commits a value that is still being typed.
        ui.setFocused(null);
        if (!session.isDirty()) {
            if (close) {
                closeNow();
            }
            return;
        }
        for (EditorTab editorTab : tabs) {
            if (session.isDirty(editorTab.id())) {
                editorTab.onSave(this);
            }
        }
        NbtTransfer.sendToServer(NpcEditing.CHANNEL_SAVE, session.buildSave(close));
        if (close) {
            session.clearDirty();
            closeNow();
        } else {
            saving = true;
        }
    }

    /** Called when the server confirms a save with the resulting data. */
    public void onSaved(CompoundTag sections) {
        saving = false;
        session.load(sections);
        ui.toast(Lang.gui("editor.saved"), Theme.SUCCESS);
        rebuildTab();
    }

    private void revert() {
        if (session.isDirty()) {
            sendAction("reopen", new CompoundTag());
        }
    }

    private Component statusText() {
        if (saving) {
            return Lang.gui("editor.status.saving").withStyle(style -> style.withColor(Theme.TEXT_DIM & 0xFFFFFF));
        }
        if (session.isDirty()) {
            return Lang.gui("editor.status.unsaved").withStyle(style -> style.withColor(Theme.WARNING & 0xFFFFFF));
        }
        return Lang.gui("editor.status.saved").withStyle(style -> style.withColor(Theme.TEXT_MUTED & 0xFFFFFF));
    }

    @Nullable
    private LivingEntity previewEntity() {
        if (previewNpc == null && minecraft != null && minecraft.level != null) {
            previewNpc = ModEntities.NPC.get().create(minecraft.level);
            if (previewNpc != null) {
                previewNpc.setNameVisibility(NameVisibility.NEVER);
                syncPreview();
            }
        }
        return previewNpc;
    }

    /** Copies what the live NPC shows (equipment) and what is being edited (appearance) onto the preview. */
    private void syncPreview() {
        if (previewNpc == null) {
            return;
        }
        NpcEntity live = session.entity();
        if (live != null) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                previewNpc.setItemSlot(slot, live.getItemBySlot(slot).copy());
            }
        }
        EditorPreview.apply(previewNpc, session);
    }

    @Override
    public void tick() {
        super.tick();
        if (!Minecraft.getInstance().getLanguageManager().getSelected().equals(indexedLanguage)) {
            searchIndex = null;
            searchIndex();
        }
        if (Util.getMillis() >= searchDue) {
            searchDue = Long.MAX_VALUE;
            showSearch();
        }
        if (previewNpc != null) {
            previewNpc.tickCount++;
            syncPreview();
        }
    }

    @Override
    public void onFilesDrop(List<java.nio.file.Path> files) {
        if (!tabs.get(tab).onFilesDropped(this, files)) {
            ui.toast(Lang.gui("editor.drop_unsupported"), Theme.WARNING);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (search != null && ui.getFocused() == search) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE && searchPopup != null) {
                closeSearch();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_UP) {
                if (!searchMatches.isEmpty()) {
                    searchSelection = Math.floorMod(searchSelection + (keyCode == GLFW.GLFW_KEY_DOWN ? 1 : -1), searchMatches.size());
                    showSearch();
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                if (searchDue != Long.MAX_VALUE) { searchDue = Long.MAX_VALUE; showSearch(); }
                if (searchPopup != null && !searchMatches.isEmpty()) openResult(searchIndex.get(searchMatches.get(searchSelection).id()));
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_S && Screen.hasControlDown() && !ui.hasPopup()) {
            save(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        ui.setFocused(null);
        if (!session.isDirty()) {
            closeNow();
            return;
        }
        UiDialog.open(ui, Lang.gui("editor.unsaved.title"), Lang.gui("editor.unsaved.message"), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("editor.discard"), UiButton.Style.DANGER, () -> {
                    session.clearDirty();
                    closeNow();
                }),
                new UiDialog.Choice(Lang.gui("editor.save"), UiButton.Style.PRIMARY, () -> save(true))));
    }

    public void closeNow() {
        if (minecraft != null) {
            minecraft.setScreen(null);
        }
    }

    /** Tab content fades and slides in on every tab switch. */
    private static final class Transition extends UiContainer {
        private final AnimatedFloat progress = new AnimatedFloat(1.0F, 14.0F);

        void play() {
            progress.snap(0.0F);
            progress.setTarget(1.0F);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            float p = progress.get();
            float eased = 1.0F - (1.0F - p) * (1.0F - p);
            UiRender.pushAlpha(eased);
            g.pose().pushPose();
            g.pose().translate((1.0F - eased) * 14.0F, 0.0F, 0.0F);
            super.render(g, mouseX, mouseY, partialTick);
            g.pose().popPose();
            UiRender.popAlpha();
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return visible && mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }
    }

    /** A pulsing frame around a setting found by the search; fades out after a few seconds. */
    private static final class Highlight extends com.ksorgh.yblknpc.client.gui.ui.UiElement {
        private final long start = Util.getMillis();

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            float age = (Util.getMillis() - start) / 1000.0F;
            if (age > 3.0F) {
                return;
            }
            float pulse = 0.5F + 0.5F * Mth.sin(age * 6.0F);
            float fade = Math.min(1.0F, 3.0F - age);
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS, Theme.accent((int) (0x30 * fade)));
            UiRender.roundedBorder(g, x, y, width, height, Theme.RADIUS, 1.0F, Theme.accent((int) ((0x80 + 0x7F * pulse) * fade)));
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return false;
        }
    }

    private final class HeaderTitle extends com.ksorgh.yblknpc.client.gui.ui.UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (Theme.current().titleMark()) {
                UiRender.roundedRect(g, x, y + 8, 3, height - 16, 1.5F, Theme.accent());
            }
            NpcEntity live = session.entity();
            Component name = live != null ? live.getDisplayName() : Component.literal("?");
            UiRender.text(g, font(), Lang.gui("editor.title"), x + 8, y + (height - 8) / 2.0F, Theme.TEXT);
            int titleWidth = font().width(Lang.gui("editor.title"));
            UiRender.text(g, font(), UiRender.ellipsize(font(), Component.literal("· ").append(name), width - titleWidth - 20),
                    x + 14 + titleWidth, y + (height - 8) / 2.0F, Theme.TEXT_DIM);
        }
    }

    private static final class Divider extends com.ksorgh.yblknpc.client.gui.ui.UiElement {
        private final boolean horizontal;

        Divider(boolean horizontal) {
            this.horizontal = horizontal;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.rect(g, x, y, horizontal ? width : 1, horizontal ? 1 : height, Theme.SEPARATOR);
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return false;
        }
    }
}
