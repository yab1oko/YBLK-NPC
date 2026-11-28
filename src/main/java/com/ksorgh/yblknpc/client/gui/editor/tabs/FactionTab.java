package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.FactionManagerScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.data.FactionData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.Relation;
import com.ksorgh.yblknpc.util.Lang;

import java.util.Map;

public final class FactionTab extends EditorTab {
    public FactionTab() {
        super(NpcSections.FACTION, new ItemStack(Items.WHITE_BANNER));
    }

    static Component colored(Faction faction) {
        return faction.displayName().copy().withStyle(style -> style.withColor(Theme.readable(0xFF000000 | faction.color) & 0xFFFFFF));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        FactionData data = editor.session().get(NpcSections.FACTION);
        UiForm form = form(editor, content, x, y, width);

        form.section("membership");
        form.dropdown("faction", ClientFactions::all, FactionTab::colored, () -> ClientFactions.get(data.faction), value -> {
            data.faction = value.id();
            editor.markDirty(NpcSections.FACTION);
            editor.rebuildTab();
        });
        form.toggle("override_kill", data::customKill, value -> {
            data.overrideKill = value;
            if (!value) { data.killReputation = -25; data.affectRelated = true; }
            editor.markDirty(NpcSections.FACTION);
            editor.rebuildTab();
        });
        form.integer("kill_reputation", -1000, 1000, () -> data.killReputation, value -> data.killReputation = value).setEnabled(data.customKill());
        form.toggle("affect_related", () -> data.affectRelated, value -> data.affectRelated = value).setEnabled(data.customKill());

        Faction faction = ClientFactions.get(data.faction);
        if (faction != null) {
            form.section("relations");
            Component hostility = faction.hostileTier != null
                    ? Lang.gui("editor.faction.hostile_from", faction.hostileTier.displayName().copy()
                    .withStyle(style -> style.withColor(faction.hostileTier.color())))
                    : form.label("hostile_never");
            form.row("player_hostility", new UiLabel(hostility).color(Theme.TEXT), 16);
            boolean any = false;
            for (Map.Entry<String, Relation> entry : faction.relations().entrySet()) {
                Faction other = ClientFactions.get(entry.getKey());
                if (other == null) {
                    continue;
                }
                any = true;
                Relation relation = entry.getValue();
                UiLabel left = new UiLabel(colored(other));
                left.setBounds(x, form.y(), width / 2, 14);
                content.add(left);
                UiLabel right = new UiLabel(relation.displayName().copy().withStyle(style -> style.withColor(relation.color())));
                right.setBounds(x + width / 2, form.y(), width / 2, 14);
                content.add(right);
                form.gap(15);
            }
            if (!any) {
                form.hint(form.label("no_relations"));
            }
        }
        form.gap(4);
        form.row("entity_assignments",new UiButton(form.label("manage"),()->FactionManagerScreen.openSettings(editor,true)));
        form.row("entity_kill_reputation",new UiButton(form.label("manage"),()->FactionManagerScreen.openReputation(editor,data.faction)));
        form.row("tier_rewards", new UiButton(form.label("manage"), () -> FactionManagerScreen.openReputation(editor, data.faction)));
        form.row("protect_allied_npcs",new UiButton(form.label("manage"),()->FactionManagerScreen.openSettings(editor,true)));
        form.full(new UiButton(form.label("manage"), () -> Minecraft.getInstance().setScreen(new FactionManagerScreen(editor))),
                Theme.CONTROL_HEIGHT).tooltip(form.tooltip("manage"));
    }
}
