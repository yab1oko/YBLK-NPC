package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.editor.ActionEditors;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.data.AbilitiesData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The Combat tab's part for special abilities. */
final class AbilitiesEditor {
    private AbilitiesEditor() {
    }

    static void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        AbilitiesData data = editor.session().get(NpcSections.ABILITIES);
        Runnable dirty = () -> editor.markDirty(NpcSections.ABILITIES);
        Runnable rebuild = editor::rebuildTab;
        UiForm form = new UiForm(content, "editor.combat.ability", x, y, width).onChange(dirty);

        form.section(Lang.gui("editor.combat.abilities"));
        form.hint(Lang.gui("editor.combat.abilities.hint"));
        for (int i = 0; i < data.abilities.size(); i++) {
            AbilitiesData.Ability ability = data.abilities.get(i);
            int index = i;
            form.section(Lang.gui("editor.combat.ability.title", i + 1,
                    form.label("type." + ability.type.name().toLowerCase(Locale.ROOT))));
            form.choice("type", AbilitiesData.Type.class, () -> ability.type, value -> {
                ability.type = value;
                rebuild.run();
            });
            form.hint(form.label("type." + ability.type.name().toLowerCase(Locale.ROOT) + ".hint"));
            form.integer("cooldown", 1, 3600, () -> ability.cooldown, value -> ability.cooldown = value);
            form.number("chance", 0, 100, 5, () -> ability.chance, value -> ability.chance = value);
            form.number("min_range", 0, 64, 1, () -> ability.minRange, value -> ability.minRange = (float) value);
            form.number("max_range", 1, 64, 1, () -> ability.maxRange, value -> ability.maxRange = (float) value);
            switch (ability.type) {
                case CHARGE -> form.number("damage", 0, 1000, 0.5, () -> ability.damage, value -> ability.damage = (float) value);
                case AREA_ATTACK -> {
                    form.number("damage", 0, 1000, 0.5, () -> ability.damage, value -> ability.damage = (float) value);
                    form.number("radius", 1, 32, 0.5, () -> ability.radius, value -> ability.radius = (float) value);
                }
                case SUMMON -> {
                    form.integer("count", 1, 8, () -> ability.count, value -> ability.count = value);
                    List<String> templates = new ArrayList<>();
                    templates.add("");
                    templates.addAll(ClientIndex.templateIds());
                    form.dropdown("template", () -> templates, id -> id.isEmpty() ? Lang.gui("common.none")
                            : Component.literal(ClientIndex.templateName(id)), () -> ability.template, value -> {
                        ability.template = value;
                        rebuild.run();
                    }).popupWidth(Math.max(200, width / 2));
                    if (ability.template.isEmpty()) {
                        form.dropdown("entity", ActionEditors::entityTypeIds, Component::literal, () -> ability.entity,
                                value -> ability.entity = value).popupWidth(Math.max(220, width / 2));
                    }
                }
                case TELEPORT -> form.toggle("towards", () -> ability.towards, value -> ability.towards = value);
                case ACTIONS -> {
                    form.hint(form.label("actions"));
                    ActionEditors.actions(content, form, ability.actions, dirty, rebuild);
                }
                case LEAP -> {
                }
            }
            form.hint(form.label("conditions"));
            ActionEditors.conditions(content, form, ability.conditions, dirty, rebuild);
            form.full(new UiButton(form.label("remove"), () -> {
                data.abilities.remove(index);
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.DANGER), Theme.CONTROL_HEIGHT);
        }
        if (data.abilities.size() < AbilitiesData.MAX_ABILITIES) {
            form.full(new UiButton(form.label("add"), () -> {
                data.abilities.add(new AbilitiesData.Ability());
                dirty.run();
                rebuild.run();
            }).style(UiButton.Style.PRIMARY), Theme.CONTROL_HEIGHT);
        }
    }
}
