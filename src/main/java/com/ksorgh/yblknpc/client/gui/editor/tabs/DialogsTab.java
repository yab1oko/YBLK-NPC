package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.DialogEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.data.DialogLinkData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The NPC's conversations: a list of dialogs, each with optional conditions. The first one whose conditions the
 * player meets starts, so the NPC can say different things before, during and after a quest.
 */
public final class DialogsTab extends EditorTab {
    public DialogsTab() {
        super(NpcSections.DIALOGS, new ItemStack(Items.WRITABLE_BOOK));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        DialogLinkData data = editor.session().get(NpcSections.DIALOGS);
        UiForm form = form(editor, content, x, y, width);
        Runnable dirty = () -> editor.markDirty(NpcSections.DIALOGS);
        Runnable rebuild = editor::rebuildTab;
        List<String> dialogs = new ArrayList<>();
        dialogs.add("");
        dialogs.addAll(ClientIndex.dialogIds());

        form.hint(form.label("hint"));
        if (data.entries.isEmpty()) {
            form.hint(form.label("empty"));
        }
        for (int i = 0; i < data.entries.size(); i++) {
            DialogLinkData.Entry entry = data.entries.get(i);
            int index = i;
            form.section(Lang.gui("editor.dialogs.entry", i + 1));
            form.dropdown("dialog", () -> dialogs, id -> id.isEmpty() ? Lang.gui("common.none") : Component.literal(ClientIndex.dialogTitle(id)),
                    () -> entry.dialog, value -> {
                        entry.dialog = value;
                        entry.node = "";
                    }).popupWidth(Math.max(200, width));
            form.text("node", () -> entry.node, value -> entry.node = value.trim()).maxLength(48).placeholder(form.label("node.start"));
            form.hint(form.label("conditions"));
            ActionEditors.conditions(content, form, entry.conditions, dirty, rebuild);

            int buttonWidth = (width - 12) / 4;
            int rowY = form.y();
            content.add(new UiButton(form.label("open_editor"), () -> Minecraft.getInstance().setScreen(
                    new DialogEditorScreen(editor, entry.dialog))).style(UiButton.Style.PRIMARY)).tooltip(form.label("open_editor"),
                    form.tooltip("open_editor")).setBounds(x, rowY, buttonWidth, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(form.label("move_up"), () -> move(data.entries, index, -1, dirty, rebuild)).style(UiButton.Style.GHOST))
                    .setEnabled(index > 0).setBounds(x + buttonWidth + 4, rowY, buttonWidth, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(form.label("move_down"), () -> move(data.entries, index, 1, dirty, rebuild)).style(UiButton.Style.GHOST))
                    .setEnabled(index < data.entries.size() - 1).setBounds(x + (buttonWidth + 4) * 2, rowY, buttonWidth, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(form.label("remove"), () -> {
                data.entries.remove(index);
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.DANGER)).setBounds(x + (buttonWidth + 4) * 3, rowY, width - (buttonWidth + 4) * 3, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 4);
        }
        form.gap(4);
        if (data.entries.size() < DialogLinkData.MAX_ENTRIES) {
            form.full(new UiButton(form.label("add"), () -> {
                data.entries.add(new DialogLinkData.Entry());
                dirty.run();
                rebuild.run();
            }).style(data.entries.isEmpty() ? UiButton.Style.PRIMARY : UiButton.Style.SECONDARY), Theme.CONTROL_HEIGHT)
                    .tooltip(form.label("add"), form.tooltip("add"));
        }
        if (data.entries.isEmpty()) {
            form.full(new UiButton(form.label("open_editor_all"), () -> Minecraft.getInstance().setScreen(
                    new DialogEditorScreen(editor, ""))), Theme.CONTROL_HEIGHT + 2).tooltip(form.label("open_editor_all"), form.tooltip("open_editor"));
        }
    }

    private static void move(List<DialogLinkData.Entry> entries, int index, int offset, Runnable dirty, Runnable rebuild) {
        int target = index + offset;
        if (target >= 0 && target < entries.size()) {
            Collections.swap(entries, index, target);
            dirty.run();
            rebuild.run();
        }
    }
}
