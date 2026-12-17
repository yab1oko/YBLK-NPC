package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.ScriptLibraryScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.ScriptData;
import com.ksorgh.yblknpc.script.ScriptEventType;
import com.ksorgh.yblknpc.script.ScriptRule;
import com.ksorgh.yblknpc.util.Lang;

import java.util.Collections;
import java.util.List;

/** "When … if … do …" rules of the NPC. */
public final class ScriptsTab extends EditorTab {
    public ScriptsTab() {
        super(NpcSections.SCRIPTS, new ItemStack(Items.COMMAND_BLOCK));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        ScriptData data = editor.session().get(NpcSections.SCRIPTS);
        UiForm form = form(editor, content, x, y, width);
        Runnable dirty = () -> editor.markDirty(NpcSections.SCRIPTS);
        Runnable rebuild = editor::rebuildTab;

        form.hint(form.label("hint"));
        List<ScriptRule> rules = data.rules;
        if (rules.isEmpty()) {
            form.hint(form.label("empty"));
        }
        for (int i = 0; i < rules.size(); i++) {
            ScriptRule rule = rules.get(i);
            int index = i;
            Component title = rule.name.isBlank() ? Lang.gui("editor.scripts.rule", i + 1)
                    : Lang.gui("editor.scripts.rule_named", i + 1, rule.name);
            form.section(title);
            form.text("name", () -> rule.name, value -> rule.name = value).maxLength(64);
            form.toggle("enabled", () -> rule.enabled, value -> rule.enabled = value);
            form.choice("event", ScriptEventType.class, () -> rule.event, value -> {
                rule.event = value;
                rebuild.run();
            });
            form.hint(form.label("event." + rule.event.id() + ".hint"));
            if (rule.event == ScriptEventType.TIMER) {
                form.integer("interval", 1, 86400, () -> rule.interval, value -> rule.interval = value);
            }
            form.integer("cooldown", 0, 86400, () -> rule.cooldown, value -> rule.cooldown = value);
            form.hint(form.label("conditions"));
            ActionEditors.conditions(content, form, rule.conditions, dirty, rebuild);
            form.hint(form.label("actions"));
            ActionEditors.actions(content, form, rule.actions, dirty, rebuild);

            int buttonWidth = (width - 8) / 3;
            int rowY = form.y();
            content.add(new UiButton(form.label("move_up"), () -> move(rules, index, -1, dirty, rebuild)).style(UiButton.Style.GHOST))
                    .setEnabled(index > 0).setBounds(x, rowY, buttonWidth, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(form.label("move_down"), () -> move(rules, index, 1, dirty, rebuild)).style(UiButton.Style.GHOST))
                    .setEnabled(index < rules.size() - 1).setBounds(x + buttonWidth + 4, rowY, buttonWidth, Theme.CONTROL_HEIGHT);
            content.add(new UiButton(form.label("remove"), () -> {
                rules.remove(index);
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.DANGER)).setBounds(x + (buttonWidth + 4) * 2, rowY, width - (buttonWidth + 4) * 2, Theme.CONTROL_HEIGHT);
            form.gap(Theme.CONTROL_HEIGHT + 4);
        }
        form.gap(4);
        if (rules.size() < ScriptData.MAX_RULES) {
            form.full(new UiButton(form.label("add"), () -> {
                rules.add(new ScriptRule());
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.PRIMARY), Theme.CONTROL_HEIGHT).tooltip(form.tooltip("add"));
        }

        form.section("library");
        form.hint(form.label("library.hint"));
        form.full(new UiButton(form.label("open_library"), () -> Minecraft.getInstance().setScreen(new ScriptLibraryScreen(editor))),
                Theme.CONTROL_HEIGHT).tooltip(form.tooltip("open_library"));
    }

    private static void move(List<ScriptRule> rules, int index, int offset, Runnable dirty, Runnable rebuild) {
        int target = index + offset;
        if (target >= 0 && target < rules.size()) {
            Collections.swap(rules, index, target);
            dirty.run();
            rebuild.run();
        }
    }
}
