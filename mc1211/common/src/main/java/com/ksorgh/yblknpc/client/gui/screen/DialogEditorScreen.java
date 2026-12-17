package com.ksorgh.yblknpc.client.gui.screen;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.api.dialog.DialogTemplate;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiElement;
import com.ksorgh.yblknpc.client.gui.ui.UiFileField;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiList;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiPopup;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiTextField;
import com.ksorgh.yblknpc.client.skin.ClientFolders;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.data.NbtJson;
import com.ksorgh.yblknpc.dialog.DialogManager;
import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.dialog.LocalizedText;
import com.ksorgh.yblknpc.dialog.TemplateDialogs;
import com.ksorgh.yblknpc.entity.NpcGesture;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Dialog editor. The simple mode (default) lists the lines with up to four answers each and what every answer does;
 * new dialogs can start from a template. The advanced mode is the visual editor: nodes on a canvas (drag to move,
 * right-drag to pan, double-click to add) with arrows for the responses leading to other nodes, and an inspector for
 * the selected node's line, responses, conditions and actions. A language switcher chooses which translation of the
 * texts is edited.
 */
public class DialogEditorScreen extends UiScreen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int NODE_W = 120;
    private static final int NODE_H = 36;

    @Nullable
    private static DialogEditorScreen open;
    /** The simple editor (lines and answers) is the default; the node canvas with everything is the advanced one. */
    private static boolean advanced;

    @Nullable
    private DialogTree tree;
    @Nullable
    private String loadedId;
    @Nullable
    private String selectedNode;
    private boolean dirty;
    private float panX = 20;
    private float panY = 20;
    private float inspectorScroll;
    @Nullable
    private UiScrollPanel inspector;
    /** Language whose texts are edited; null edits the base texts (the tree's default language). */
    @Nullable
    private String editLanguage;

    public DialogEditorScreen(@Nullable Screen parent, @Nullable String initialTree) {
        super(Lang.gui("dialog_editor.title"), parent);
        open = this;
        NbtTransfer.sendToServer(DialogManager.CHANNEL_LIST, new CompoundTag());
        if (initialTree != null && !initialTree.isEmpty()) {
            request(initialTree);
        }
    }

    @Nullable
    public static DialogEditorScreen current() {
        return open;
    }

    private static void request(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id);
        NbtTransfer.sendToServer(DialogManager.CHANNEL_GET, tag);
    }

    /** A tree arrived from the server. */
    public void onTree(CompoundTag tag) {
        tree = DialogTree.load(tag.getCompound("Tree"));
        loadedId = tree.id;
        selectedNode = tree.startNode() != null ? tree.startNode().id : null;
        editLanguage = null;
        dirty = false;
        rebuild();
    }

    public void onIndex() {
        rebuild();
    }

    @Override
    public void removed() {
        VoiceRow.stop();
        super.removed();
        if (open == this) {
            open = null;
        }
    }

    private void appearance(boolean preview) {
        ui.setFocused(null);
        var current = selectedNode == null ? null : tree.node(selectedNode);
        minecraft.setScreen(new DialogStyleScreen(this, tree, current, editLanguage, this::markDirty,
                parent instanceof com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen editor ? editor.modelPreview() : null,
                preview));
    }

    private void markDirty() {
        dirty = true;
    }

    @Override
    protected void build() {
        open = this;
        int w = width - 12;
        int h = height - 12;
        int px = 6;
        int py = 6;
        // On narrow screens the toolbar takes two rows instead of the title row.
        boolean narrow = w < 780;
        UiPanel panel = ui.root().add(narrow ? new UiPanel() : new UiPanel().title(title));
        panel.setBounds(px, py, w, h);

        int barY = py + 3;
        int bx = px + w - 6;
        bx = toolbarButton(panel, bx, barY, "dialog_editor.save", UiButton.Style.PRIMARY, this::save, tree != null);
        bx = toolbarButton(panel, bx, barY, "dialog_style.title", UiButton.Style.SECONDARY,
                () -> appearance(false), tree != null);
        UiButton advancedButton = new UiButton(Lang.gui("dialog_editor.advanced"), () -> {
            advanced = !advanced;
            rebuild();
        }).style(UiButton.Style.SECONDARY).selected(() -> advanced);
        advancedButton.tooltip(Lang.gui("dialog_editor.advanced"), Lang.gui("dialog_editor.advanced.tooltip"));
        int top;
        int treesX;
        if (narrow) {
            int rowY = barY + Theme.CONTROL_HEIGHT + 4;
            int bw = (w - 12 - 4 * 4) / 5;
            int x = px + 6;
            x = rowButton(panel, x, rowY, bw, "dialog_editor.new", UiButton.Style.SECONDARY, this::newTree, true);
            x = rowButton(panel, x, rowY, bw, "dialog_editor.delete", UiButton.Style.DANGER, this::deleteTree, tree != null && loadedId != null);
            x = rowButton(panel, x, rowY, bw, "dialog_editor.import", UiButton.Style.SECONDARY, this::importTree, true);
            x = rowButton(panel, x, rowY, bw, "dialog_editor.export", UiButton.Style.SECONDARY, this::exportTree, tree != null);
            panel.add(advancedButton).setBounds(x, rowY, px + w - 6 - x, Theme.CONTROL_HEIGHT);
            treesX = px + 6;
            top = rowY + Theme.CONTROL_HEIGHT + 6;
        } else {
            int advancedWidth = Math.max(56, font.width(Lang.gui("dialog_editor.advanced")) + 14);
            panel.add(advancedButton).setBounds(bx - advancedWidth, barY, advancedWidth, Theme.CONTROL_HEIGHT);
            bx -= advancedWidth + 4;
            bx = toolbarButton(panel, bx, barY, "dialog_editor.export", UiButton.Style.SECONDARY, this::exportTree, tree != null);
            bx = toolbarButton(panel, bx, barY, "dialog_editor.import", UiButton.Style.SECONDARY, this::importTree, true);
            bx = toolbarButton(panel, bx, barY, "dialog_editor.delete", UiButton.Style.DANGER, this::deleteTree, tree != null && loadedId != null);
            bx = toolbarButton(panel, bx, barY, "dialog_editor.new", UiButton.Style.SECONDARY, this::newTree, true);
            treesX = px + 140;
            top = panel.contentTop() + 4;
        }
        UiDropdown<String> trees = new UiDropdown<>(ClientIndex::dialogIds, id -> Component.literal(ClientIndex.dialogTitle(id)),
                () -> loadedId, id -> {
            if (dirty) {
                confirmDiscard(() -> request(id));
            } else {
                request(id);
            }
        });
        trees.emptyLabel(Lang.gui("dialog_editor.choose")).popupWidth(220);
        panel.add(trees).tooltip(Lang.gui("dialog_editor.tree.tooltip"))
                .setBounds(treesX, barY, Math.max(80, bx - treesX - 6), Theme.CONTROL_HEIGHT);

        int bodyHeight = py + h - top - 6;
        int canvasWidth = (int) (w * 0.56);
        if (tree == null) {
            panel.add(new Hint()).setBounds(px + 8, top, w - 16, bodyHeight);
            return;
        }
        if (!advanced) {
            if (tree.node(selectedNode) == null && !tree.nodes.isEmpty()) {
                selectedNode = tree.startNode() != null ? tree.startNode().id : tree.nodes.keySet().iterator().next();
            }
            new DialogSimpleEditor(tree, () -> editLanguage, () -> selectedNode, id -> selectedNode = id, this::markDirty, this::rebuild,
                    this::languagePicker, () -> appearance(true)).build(panel, px + 6, top, w - 12, bodyHeight);
            return;
        }
        panel.add(new Canvas()).setBounds(px + 6, top, canvasWidth, bodyHeight);
        panel.add(new UiButton(Lang.gui("dialog_editor.add_node"), () -> addNode(-panX + 40, -panY + 40)))
                .tooltip(Lang.gui("dialog_editor.add_node.tooltip")).setBounds(px + 10, top + bodyHeight - Theme.CONTROL_HEIGHT - 4, 96, Theme.CONTROL_HEIGHT);

        inspector = panel.add(new UiScrollPanel());
        inspector.setBounds(px + canvasWidth + 10, top, w - canvasWidth - 16, bodyHeight);
        buildInspector(inspector, px + canvasWidth + 14, top + 4, w - canvasWidth - 32);
        inspector.scrollTo(inspectorScroll, false);
    }

    private int toolbarButton(UiPanel panel, int right, int y, String key, UiButton.Style style, Runnable action, boolean enabled) {
        int width = Math.max(56, font.width(Lang.gui(key)) + 14);
        panel.add(new UiButton(Lang.gui(key), action).style(style)).setEnabled(enabled).tooltip(Lang.gui(key + ".tooltip"))
                .setBounds(right - width, y, width, Theme.CONTROL_HEIGHT);
        return right - width - 4;
    }

    private int rowButton(UiPanel panel, int x, int y, int width, String key, UiButton.Style style, Runnable action, boolean enabled) {
        panel.add(new UiButton(Lang.gui(key), action).style(style)).setEnabled(enabled).tooltip(Lang.gui(key), Lang.gui(key + ".tooltip"))
                .setBounds(x, y, width, Theme.CONTROL_HEIGHT);
        return x + width + 4;
    }

    private void rebuildKeepingScroll() {
        inspectorScroll = inspector != null ? (float) inspector.childScrollY() : 0;
        rebuild();
    }

    /** The language whose texts are edited (simple mode). */
    private void languagePicker(UiForm form) {
        if (tree == null) {
            return;
        }
        form.dropdown("edit_language", this::languages, this::languageName, () -> editLanguage != null ? editLanguage : tree.language,
                value -> {
                    editLanguage = value.equals(tree.language) ? null : value;
                    rebuild();
                }).popupWidth(Math.max(180, form.width() / 2));
    }

    private void buildInspector(UiScrollPanel target, int x, int y, int width) {
        if (tree == null) {
            return;
        }
        UiForm form = new UiForm(target, "dialog_editor", x, y, width).onChange(this::markDirty);
        form.dropdown("edit_language", this::languages, this::languageName, () -> editLanguage != null ? editLanguage : tree.language,
                value -> {
                    editLanguage = value.equals(tree.language) ? null : value;
                    rebuildKeepingScroll();
                }).popupWidth(Math.max(180, width / 2));
        DialogTree.Node node = selectedNode != null ? tree.node(selectedNode) : null;
        if (node == null) {
            form.section("tree");
            form.text("tree_id", () -> tree.id, value -> tree.id = value.trim().toLowerCase(Locale.ROOT)).maxLength(64)
                    .validator(DialogTree::isValidId);
            form.text("tree_title", () -> tree.title, value -> tree.title = value).maxLength(96);
            form.dropdown("tree_language", this::languages, this::languageName, () -> tree.language, value -> {
                tree.language = value;
                editLanguage = null;
                rebuildKeepingScroll();
            }).popupWidth(Math.max(180, width / 2));
            form.dropdown("display", () -> TREE_DISPLAYS, value -> form.label("display." + value.name().toLowerCase(Locale.ROOT)),
                    () -> tree.display, value -> {
                        tree.display = value;
                        rebuildKeepingScroll();
                    });
            if (tree.display == DialogTree.Display.IMAGE) {
                form.row("image", new UiFileField(FileKind.IMAGES, "", () -> tree.image, value -> {
                    tree.image = value;
                    markDirty();
                }).emptyLabel(Lang.gui("files.none")));
            }
            form.hint(form.label("tree.hint"));
            buildEntries(target, form, width);
            return;
        }
        form.section("node");
        form.text("node_id", () -> node.id, value -> renameNode(node, value.trim())).maxLength(48)
                .validator(value -> value.trim().matches("[A-Za-z0-9_\\-]{1,48}"));
        boolean isStart = tree.startNode() == node;
        form.row("start", new UiButton(form.label(isStart ? "start.is_start" : "start.make_start"), () -> {
            tree.start = node.id;
            markDirty();
            rebuildKeepingScroll();
        }).setEnabled(!isStart));
        DialogTree.Entry entry = tree.entryOf(node.id);
        form.row("entry", new UiButton(form.label(entry != null ? "entry.remove" : "entry.make"), () -> {
            if (entry != null) {
                tree.entries.remove(entry);
            } else if (tree.entries.size() < DialogTree.MAX_ENTRIES) {
                tree.entries.add(new DialogTree.Entry(node.id));
            }
            markDirty();
            rebuildKeepingScroll();
        }).setEnabled(entry != null || tree.entries.size() < DialogTree.MAX_ENTRIES));
        if (entry != null) {
            form.hint(Lang.gui("dialog_editor.entry.conditions", tree.entries.indexOf(entry) + 1));
            ActionEditors.conditions(target, form, entry.conditions, this::markDirty, this::rebuildKeepingScroll);
        }
        form.text("speaker", () -> node.speaker.get(editLanguage), value -> node.speaker.set(editLanguage, value)).maxLength(64)
                .placeholder(editLanguage != null && !node.speaker.base.isEmpty() ? Component.literal(node.speaker.base)
                        : form.label("speaker.npc_name"));
        localized(form, "text", node.text, 4096);
        form.hint(form.label("text.hint"));
        form.hint(form.label(editLanguage != null ? "translation.hint" : "key.hint"));

        form.section("presentation");
        form.choice("node_display", DialogTree.Display.class, () -> node.display, value -> {
            node.display = value;
            rebuildKeepingScroll();
        });
        if (node.display == DialogTree.Display.IMAGE) {
            form.row("image", new UiFileField(FileKind.IMAGES, "", () -> node.image, value -> {
                node.image = value;
                markDirty();
            }).emptyLabel(Lang.gui("files.none")));
        }
        form.choice("gesture", NpcGesture.class, () -> node.gesture, value -> node.gesture = value);
        VoiceRow.add(form, node, this::markDirty);

        form.section("on_enter");
        ActionEditors.actions(target, form, node.actions, this::markDirty, this::rebuildKeepingScroll);

        form.section("responses");
        List<String> targets = new ArrayList<>();
        targets.add("");
        targets.addAll(tree.nodes.keySet());
        for (int i = 0; i < node.options.size(); i++) {
            DialogTree.Option option = node.options.get(i);
            int index = i;
            form.section("response");
            localized(form, "response_text", option.text, 512);
            form.dropdown("response_next", () -> targets, id -> id.isEmpty() ? form.label("response_next.end") : Component.literal(id),
                    () -> option.next, value -> {
                        option.next = value;
                        markDirty();
                    });
            form.toggle("response_show_locked", () -> option.showLocked, value -> option.showLocked = value);
            form.hint(form.label("conditions"));
            ActionEditors.conditions(target, form, option.conditions, this::markDirty, this::rebuildKeepingScroll);
            form.hint(form.label("actions"));
            ActionEditors.actions(target, form, option.actions, this::markDirty, this::rebuildKeepingScroll);
            form.full(new UiButton(form.label("response_remove"), () -> {
                node.options.remove(index);
                markDirty();
                rebuildKeepingScroll();
            }).style(UiButton.Style.DANGER), Theme.CONTROL_HEIGHT);
        }
        if (node.options.size() < 16) {
            form.full(new UiButton(form.label("response_add"), () -> {
                node.options.add(new DialogTree.Option());
                markDirty();
                rebuildKeepingScroll();
            }), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("response_add"));
        }
        form.gap(6);
        form.full(new UiButton(form.label("node_delete"), () -> {
            tree.nodes.remove(node.id);
            tree.entries.removeIf(e -> e.node.equals(node.id));
            for (DialogTree.Node other : tree.nodes.values()) {
                for (DialogTree.Option option : other.options) {
                    if (option.next.equals(node.id)) {
                        option.next = "";
                    }
                }
            }
            selectedNode = null;
            markDirty();
            rebuild();
        }).style(UiButton.Style.DANGER), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("node_delete"));
    }

    private static final List<DialogTree.Display> TREE_DISPLAYS = List.of(DialogTree.Display.MODEL, DialogTree.Display.IMAGE,
            DialogTree.Display.NONE);

    /** A text field for the edited language; while translating, the base text shows as the placeholder. */
    private void localized(UiForm form, String key, LocalizedText text, int maxLength) {
        UiTextField field = form.text(key, () -> text.get(editLanguage), value -> text.set(editLanguage, value)).maxLength(maxLength);
        if (editLanguage != null && !text.base.isEmpty()) {
            field.placeholder(Component.literal(text.base));
        }
    }

    /** The tree's language, English and Russian, the languages it has translations in, then all others of the game. */
    private List<String> languages() {
        List<String> result = new ArrayList<>();
        if (tree == null) {
            return result;
        }
        result.add(tree.language);
        for (String common : List.of("en_us", "ru_ru")) {
            if (!result.contains(common)) {
                result.add(common);
            }
        }
        Set<String> translated = new TreeSet<>();
        for (DialogTree.Node node : tree.nodes.values()) {
            translated.addAll(node.text.translations.keySet());
            translated.addAll(node.speaker.translations.keySet());
            for (DialogTree.Option option : node.options) {
                translated.addAll(option.text.translations.keySet());
            }
        }
        for (String language : translated) {
            if (!result.contains(language)) {
                result.add(language);
            }
        }
        for (String language : Minecraft.getInstance().getLanguageManager().getLanguages().keySet()) {
            if (!result.contains(language)) {
                result.add(language);
            }
        }
        return result;
    }

    private Component languageName(String code) {
        LanguageInfo info = Minecraft.getInstance().getLanguageManager().getLanguage(code);
        MutableComponent name = info != null ? info.toComponent().copy() : Component.literal(code);
        if (tree != null && code.equals(tree.language)) {
            name.append(" ").append(Lang.gui("dialog_editor.language.default"));
        }
        return name;
    }

    private void renameNode(DialogTree.Node node, String newId) {
        if (tree == null || newId.isEmpty() || newId.equals(node.id) || tree.nodes.containsKey(newId)
                || !newId.matches("[A-Za-z0-9_\\-]{1,48}")) {
            return;
        }
        String oldId = node.id;
        List<DialogTree.Node> ordered = new ArrayList<>(tree.nodes.values());
        tree.nodes.clear();
        node.id = newId;
        for (DialogTree.Node n : ordered) {
            tree.nodes.put(n.id, n);
            for (DialogTree.Option option : n.options) {
                if (option.next.equals(oldId)) {
                    option.next = newId;
                }
            }
        }
        if (tree.start.equals(oldId)) {
            tree.start = newId;
        }
        for (DialogTree.Entry entry : tree.entries) {
            if (entry.node.equals(oldId)) {
                entry.node = newId;
            }
        }
        selectedNode = newId;
    }

    /**
     * The tree's entry points in the order they are tried: each picks the line the conversation begins at when its
     * conditions are met; without a match it begins at the start line.
     */
    private void buildEntries(UiScrollPanel target, UiForm form, int width) {
        form.section("entries");
        form.hint(form.label("entries.hint"));
        List<String> nodeIds = new ArrayList<>(tree.nodes.keySet());
        for (int i = 0; i < tree.entries.size(); i++) {
            DialogTree.Entry entry = tree.entries.get(i);
            int index = i;
            form.section(Lang.gui("dialog_editor.entry.title", i + 1));
            form.dropdown("entry_node", () -> nodeIds, Component::literal, () -> entry.node, value -> entry.node = value)
                    .popupWidth(Math.max(160, width / 2));
            ActionEditors.conditions(target, form, entry.conditions, this::markDirty, this::rebuildKeepingScroll);
            int buttonWidth = (form.width() - 8) / 3;
            int rowY = form.y();
            target.add(new UiButton(form.label("entry.up"), () -> {
                java.util.Collections.swap(tree.entries, index, index - 1);
                markDirty();
                rebuildKeepingScroll();
            }).style(UiButton.Style.GHOST)).setEnabled(index > 0).setBounds(form.x(), rowY, buttonWidth, Theme.CONTROL_HEIGHT);
            target.add(new UiButton(form.label("entry.down"), () -> {
                java.util.Collections.swap(tree.entries, index, index + 1);
                markDirty();
                rebuildKeepingScroll();
            }).style(UiButton.Style.GHOST)).setEnabled(index < tree.entries.size() - 1)
                    .setBounds(form.x() + buttonWidth + 4, rowY, buttonWidth, Theme.CONTROL_HEIGHT);
            target.add(new UiButton(form.label("entry.delete"), () -> {
                tree.entries.remove(index);
                markDirty();
                rebuildKeepingScroll();
            }).style(UiButton.Style.DANGER)).setBounds(form.x() + (buttonWidth + 4) * 2, rowY,
                    form.width() - (buttonWidth + 4) * 2, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 4);
        }
        if (tree.entries.size() < DialogTree.MAX_ENTRIES && !nodeIds.isEmpty()) {
            form.full(new UiButton(form.label("entry.add"), () -> {
                tree.entries.add(new DialogTree.Entry(nodeIds.get(0)));
                markDirty();
                rebuildKeepingScroll();
            }), Theme.CONTROL_HEIGHT).tooltip(form.label("entry.add"), form.tooltip("entry.add"));
        }
    }

    private void addNode(float x, float y) {
        if (tree == null || tree.nodes.size() >= DialogTree.MAX_NODES) {
            return;
        }
        DialogTree.Node node = new DialogTree.Node(tree.freeNodeId());
        node.x = Math.round(x);
        node.y = Math.round(y);
        tree.nodes.put(node.id, node);
        if (tree.start.isEmpty()) {
            tree.start = node.id;
        }
        selectedNode = node.id;
        markDirty();
        rebuild();
    }

    /** A template of the "new dialog" list: one of YBLK NPC's own, or one an addon registered. */
    private record TemplateChoice(@Nullable DialogTemplates.Template builtin, @Nullable DialogTemplate addon) {
        Component label() {
            return builtin != null ? Lang.gui("dialog_editor.template." + builtin.name().toLowerCase(Locale.ROOT))
                    : Component.translatable(addon.labelKey());
        }

        Component tooltip() {
            return builtin != null ? Lang.gui("dialog_editor.template." + builtin.name().toLowerCase(Locale.ROOT) + ".tooltip")
                    : Component.translatable(addon.labelKey() + ".tooltip");
        }
    }

    private void newTree() {
        Runnable create = () -> chooseTemplate(template -> chooseQuest(template, quest -> UiDialog.prompt(ui, Lang.gui("dialog_editor.new"), "",
                Lang.gui("dialog_editor.create"), name -> {
            String id = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]+", "_");
            if (!DialogTree.isValidId(id)) {
                ui.toast(Lang.gui("dialog_editor.bad_id"), Theme.DANGER);
                return;
            }
            String language = Minecraft.getInstance().getLanguageManager().getSelected();
            tree = template.builtin() != null ? DialogTemplates.create(template.builtin(), id, name.trim(), language, quest)
                    : TemplateDialogs.create(template.addon(), id, name.trim(), language, key -> I18n.get(key));
            editLanguage = null;
            loadedId = null;
            selectedNode = tree.start;
            dirty = true;
            rebuild();
        })));
        if (dirty) {
            confirmDiscard(create);
        } else {
            create.run();
        }
    }

    /** The quest giver template asks which quest it gives; the other templates go straight on. */
    private void chooseQuest(TemplateChoice template, Consumer<String> chosen) {
        List<String> quests = ClientIndex.questIds();
        boolean questGiver = template.builtin() == DialogTemplates.Template.QUEST_GIVER;
        if (!questGiver || quests.isEmpty()) {
            if (questGiver) {
                ui.toast(Lang.gui("dialog_editor.template.no_quests"), Theme.WARNING);
            }
            chosen.accept("");
            return;
        }
        UiPopup popup = new UiPopup();
        int pw = 240;
        int ph = 200;
        int ppx = (width - pw) / 2;
        int ppy = (height - ph) / 2;
        popup.setBounds(ppx, ppy, pw, ph);
        popup.add(new UiLabel(Lang.gui("dialog_editor.template.pick_quest")).color(Theme.TEXT)).setBounds(ppx + 10, ppy + 9, pw - 20, 10);
        UiList<String> list = new UiList<>(id -> Component.literal(ClientIndex.questTitle(id)));
        list.onSelect(id -> {
            popup.close();
            chosen.accept(id);
        }).setItems(quests);
        popup.add(list).setBounds(ppx + 10, ppy + 24, pw - 20, ph - 24 - Theme.CONTROL_HEIGHT - 16);
        popup.add(new UiButton(Lang.gui("common.cancel"), popup::close).style(UiButton.Style.GHOST))
                .setBounds(ppx + 10, ppy + ph - Theme.CONTROL_HEIGHT - 8, pw - 20, Theme.CONTROL_HEIGHT);
        ui.openPopup(popup);
    }

    /** A ready-made dialog to start from, or an empty one; templates of addons come after YBLK NPC's own. */
    private void chooseTemplate(Consumer<TemplateChoice> chosen) {
        UiPopup popup = new UiPopup();
        List<TemplateChoice> templates = new ArrayList<>();
        for (DialogTemplates.Template template : DialogTemplates.all()) {
            templates.add(new TemplateChoice(template, null));
        }
        for (DialogTemplate template : TemplateDialogs.all()) {
            templates.add(new TemplateChoice(null, template));
        }
        int pw = 230;
        // Buttons get smaller rather than leaving the screen when many addons add templates.
        int step = Math.max(Theme.CONTROL_HEIGHT + 1, Math.min(Theme.CONTROL_HEIGHT + 4,
                (height - 20 - 30 - Theme.CONTROL_HEIGHT - 10) / Math.max(1, templates.size())));
        int ph = 30 + templates.size() * step + Theme.CONTROL_HEIGHT + 10;
        int ppx = (width - pw) / 2;
        int ppy = Math.max(4, (height - ph) / 2);
        popup.setBounds(ppx, ppy, pw, ph);
        popup.add(new UiLabel(Lang.gui("dialog_editor.template")).color(Theme.TEXT)).setBounds(ppx + 10, ppy + 9, pw - 20, 10);
        int y = ppy + 26;
        for (TemplateChoice template : templates) {
            popup.add(new UiButton(template.label(), () -> {
                popup.close();
                chosen.accept(template);
            }).style(template.builtin() == DialogTemplates.Template.EMPTY ? UiButton.Style.SECONDARY : UiButton.Style.PRIMARY))
                    .tooltip(template.label(), template.tooltip()).setBounds(ppx + 10, y, pw - 20, Theme.CONTROL_HEIGHT);
            y += step;
        }
        popup.add(new UiButton(Lang.gui("common.cancel"), popup::close).style(UiButton.Style.GHOST))
                .setBounds(ppx + 10, ppy + ph - Theme.CONTROL_HEIGHT - 8, pw - 20, Theme.CONTROL_HEIGHT);
        ui.openPopup(popup);
    }

    private void save() {
        if (tree == null) {
            return;
        }
        ui.setFocused(null);
        if (!DialogTree.isValidId(tree.id)) {
            ui.toast(Lang.gui("dialog_editor.bad_id"), Theme.DANGER);
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Tree", tree.save());
        tag.putString("OldId", loadedId != null ? loadedId : "");
        NbtTransfer.sendToServer(DialogManager.CHANNEL_SAVE, tag);
        loadedId = tree.id;
        dirty = false;
        ui.toast(Lang.gui("dialog_editor.saved"), Theme.SUCCESS);
    }

    private void deleteTree() {
        if (tree == null || loadedId == null) {
            return;
        }
        String id = loadedId;
        UiDialog.open(ui, Lang.gui("dialog_editor.delete"), Lang.gui("dialog_editor.delete.confirm", id), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("dialog_editor.delete"), UiButton.Style.DANGER, () -> {
                    CompoundTag tag = new CompoundTag();
                    tag.putString("Id", id);
                    NbtTransfer.sendToServer(DialogManager.CHANNEL_DELETE, tag);
                    tree = null;
                    loadedId = null;
                    selectedNode = null;
                    dirty = false;
                    rebuild();
                })));
    }

    private static Path exportFolder() {
        return ClientFolders.ensure(com.ksorgh.yblknpc.platform.ModelPaths.game().resolve("npc_exports").resolve("dialogs"));
    }

    private void exportTree() {
        if (tree == null) {
            return;
        }
        Path file = exportFolder().resolve(tree.id + ".json");
        try {
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()
                    .toJson(NbtJson.toJson(tree.save())), StandardCharsets.UTF_8);
            ui.toast(Lang.gui("dialog_editor.exported", file.getFileName().toString()), Theme.SUCCESS);
            Util.getPlatform().openFile(exportFolder().toFile());
        } catch (IOException e) {
            LOGGER.warn("Could not export dialog", e);
            ui.toast(Lang.gui("dialog_editor.export_failed"), Theme.DANGER);
        }
    }

    private void importTree() {
        com.ksorgh.yblknpc.client.skin.FileImport.pickFile(Lang.gui("dialog_editor.import").getString(), "*.json", "JSON", path -> {
            try {
                DialogTree imported = DialogTree.load(NbtJson.toNbt(JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject()));
                if (!DialogTree.isValidId(imported.id)) {
                    String name = path.getFileName().toString().replaceFirst("\\.json$", "");
                    imported.id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]+", "_");
                }
                tree = imported;
                editLanguage = null;
                loadedId = null;
                selectedNode = imported.startNode() != null ? imported.startNode().id : null;
                dirty = true;
                rebuild();
                ui.toast(Lang.gui("dialog_editor.imported"), Theme.SUCCESS);
            } catch (IOException | RuntimeException e) {
                ui.toast(Lang.gui("dialog_editor.import_failed"), Theme.DANGER);
            }
        });
    }

    private void confirmDiscard(Runnable then) {
        UiDialog.open(ui, Lang.gui("editor.unsaved.title"), Lang.gui("dialog_editor.discard"), List.of(
                new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                }),
                new UiDialog.Choice(Lang.gui("editor.discard"), UiButton.Style.DANGER, () -> {
                    dirty = false;
                    then.run();
                })));
    }

    @Override
    public void onClose() {
        if (dirty) {
            confirmDiscard(super::onClose);
        } else {
            super.onClose();
        }
    }

    private final class Hint extends UiElement {
        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.textCentered(g, font(), Lang.gui("dialog_editor.empty"), x + width / 2.0F, y + height / 2.0F - 4, Theme.TEXT_MUTED);
        }
    }

    /** The node graph. */
    private final class Canvas extends UiElement {
        @Nullable
        private DialogTree.Node dragging;
        private boolean panning;
        private boolean moved;
        private double lastX;
        private double lastY;
        private long lastClick;

        private float nodeX(DialogTree.Node node) {
            return x + panX + node.x;
        }

        private float nodeY(DialogTree.Node node) {
            return y + panY + node.y;
        }

        @Nullable
        private DialogTree.Node nodeAt(double mouseX, double mouseY) {
            if (tree == null) {
                return null;
            }
            List<DialogTree.Node> nodes = new ArrayList<>(tree.nodes.values());
            for (int i = nodes.size() - 1; i >= 0; i--) {
                DialogTree.Node node = nodes.get(i);
                if (mouseX >= nodeX(node) && mouseX < nodeX(node) + NODE_W && mouseY >= nodeY(node) && mouseY < nodeY(node) + NODE_H) {
                    return node;
                }
            }
            return null;
        }

        @Override
        protected void draw(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiRender.roundedRect(g, x, y, width, height, Theme.RADIUS, 0x50000000);
            if (tree == null) {
                return;
            }
            UiRender.pushScissor(g, x, y, width, height);
            float gx = (panX % 20 + 20) % 20;
            float gy = (panY % 20 + 20) % 20;
            for (float dx = gx; dx < width; dx += 20) {
                for (float dy = gy; dy < height; dy += 20) {
                    UiRender.rect(g, x + dx, y + dy, 1, 1, 0x18FFFFFF);
                }
            }
            for (DialogTree.Node node : tree.nodes.values()) {
                for (int i = 0; i < node.options.size(); i++) {
                    DialogTree.Node target = tree.node(node.options.get(i).next);
                    if (target == null) {
                        continue;
                    }
                    float sx = nodeX(node) + NODE_W;
                    float sy = nodeY(node) + 12 + Math.min(i, 4) * 5;
                    float tx = nodeX(target);
                    float ty = nodeY(target) + NODE_H / 2.0F;
                    float mid = Math.max(sx + 12, (sx + tx) / 2.0F);
                    int color = Theme.accent(0xB0);
                    UiRender.line(g, sx, sy, mid, sy, 1.5F, color);
                    UiRender.line(g, mid, sy, mid, ty, 1.5F, color);
                    UiRender.line(g, mid, ty, tx, ty, 1.5F, color);
                    UiRender.circle(g, tx, ty, 2.5F, color);
                }
            }
            Font font = font();
            DialogTree.Node hovered = nodeAt(mouseX, mouseY);
            for (DialogTree.Node node : tree.nodes.values()) {
                float nx = nodeX(node);
                float ny = nodeY(node);
                boolean selected = node.id.equals(selectedNode);
                int fill = selected ? 0xF0263045 : node == hovered ? 0xF0222630 : 0xF01A1D24;
                UiRender.shadow(g, nx, ny, NODE_W, NODE_H, Theme.RADIUS, 4, Theme.SHADOW);
                UiRender.panel(g, nx, ny, NODE_W, NODE_H, Theme.RADIUS, fill, selected ? Theme.accent() : Theme.PANEL_BORDER);
                boolean start = tree.startNode() == node;
                UiRender.text(g, font, UiRender.ellipsize(font, Component.literal((start ? "▶ " : "") + node.id), NODE_W - 10),
                        nx + 5, ny + 4, start ? Theme.SUCCESS : Theme.TEXT);
                String line = editLanguage != null && !node.text.get(editLanguage).isEmpty() ? node.text.get(editLanguage) : node.text.base;
                FormattedCharSequence preview = UiRender.ellipsize(font, Component.literal(line.replace("\\n", " ")), NODE_W - 10);
                UiRender.text(g, font, preview, nx + 5, ny + 15, Theme.TEXT_DIM);
                UiRender.text(g, font, Lang.gui("dialog_editor.responses_count", node.options.size()), nx + 5, ny + 25, Theme.TEXT_MUTED);
            }
            UiRender.popScissor(g);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver(mouseX, mouseY) || tree == null) {
                return false;
            }
            lastX = mouseX;
            lastY = mouseY;
            moved = false;
            if (button == 1 || button == 2) {
                panning = true;
                captureMouse();
                return true;
            }
            DialogTree.Node node = nodeAt(mouseX, mouseY);
            long now = Util.getMillis();
            if (node == null) {
                if (now - lastClick < 300L) {
                    addNode((float) (mouseX - x - panX - NODE_W / 2.0), (float) (mouseY - y - panY - NODE_H / 2.0));
                } else if (selectedNode != null) {
                    selectedNode = null;
                    rebuild();
                }
                lastClick = now;
                return true;
            }
            lastClick = now;
            dragging = node;
            captureMouse();
            if (!node.id.equals(selectedNode)) {
                selectedNode = node.id;
                inspectorScroll = 0;
                rebuildAfterClick = true;
            }
            return true;
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            double dx = mouseX - lastX;
            double dy = mouseY - lastY;
            lastX = mouseX;
            lastY = mouseY;
            if (panning) {
                panX += (float) dx;
                panY += (float) dy;
                return true;
            }
            if (dragging != null) {
                dragging.x += (int) Math.round(dx);
                dragging.y += (int) Math.round(dy);
                moved = moved || Math.abs(dx) + Math.abs(dy) > 0;
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (dragging != null && moved) {
                markDirty();
            }
            dragging = null;
            panning = false;
            return false;
        }
    }

    // The inspector is rebuilt after the click that selected a node has been fully handled.
    private boolean rebuildAfterClick;

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseReleased(mouseX, mouseY, button);
        if (rebuildAfterClick) {
            rebuildAfterClick = false;
            rebuild();
        }
        return handled;
    }
}
