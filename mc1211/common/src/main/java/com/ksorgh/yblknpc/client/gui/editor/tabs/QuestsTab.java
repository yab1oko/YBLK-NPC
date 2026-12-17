package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.QuestEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.QuestLinkData;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

/** Quests the NPC gives out and takes back. */
public final class QuestsTab extends EditorTab {
    public QuestsTab() {
        super(NpcSections.QUESTS, new ItemStack(Items.MAP));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        QuestLinkData data = editor.session().get(NpcSections.QUESTS);
        UiForm form = form(editor, content, x, y, width);
        Runnable dirty = () -> editor.markDirty(NpcSections.QUESTS);

        form.section("given");
        form.hint(form.label("hint"));
        if (data.quests.isEmpty()) {
            form.hint(form.label("empty"));
        }
        for (String id : List.copyOf(data.quests)) {
            int rowY = form.y();
            content.add(new UiLabel(Component.literal(ClientIndex.questTitle(id))).color(ClientIndex.questIds().contains(id) ? Theme.TEXT : Theme.DANGER))
                    .setBounds(x, rowY, width - Theme.CONTROL_HEIGHT * 2 - 8, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(Component.literal("✎"), () -> Minecraft.getInstance().setScreen(new QuestEditorScreen(editor, id))))
                    .tooltip(form.label("edit")).setBounds(x + width - Theme.CONTROL_HEIGHT * 2 - 4, rowY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(Component.literal("✕"), () -> {
                data.quests.remove(id);
                dirty.run();
                editor.rebuildTab();
            }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("common.remove"))
                    .setBounds(x + width - Theme.CONTROL_HEIGHT, rowY, Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 4);
        }
        if (data.quests.size() < QuestLinkData.MAX_QUESTS) {
            UiDropdown<String> add = new UiDropdown<>(() -> ClientIndex.questIds().stream().filter(id -> !data.quests.contains(id)).toList(),
                    id -> Component.literal(ClientIndex.questTitle(id)), () -> null, id -> {
                data.quests.add(id);
                dirty.run();
                editor.rebuildTab();
            });
            add.emptyLabel(form.label("add")).popupWidth(Math.max(200, width));
            form.full(add, Theme.CONTROL_HEIGHT).tooltip(form.tooltip("add"));
        }
        form.gap(4);
        form.full(new UiButton(form.label("open_editor"), () -> Minecraft.getInstance().setScreen(new QuestEditorScreen(editor, null)))
                .style(UiButton.Style.PRIMARY), Theme.CONTROL_HEIGHT + 2).tooltip(form.tooltip("open_editor"));
    }
}
