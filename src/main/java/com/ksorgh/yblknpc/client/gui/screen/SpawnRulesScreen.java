package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiList;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.SpawnRules;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Natural spawn rules: which template appears where and when. Edited as a whole and saved at once. */
public class SpawnRulesScreen extends UiScreen {
    private final List<SpawnRules.Rule> rules = new ArrayList<>();
    @Nullable
    private SpawnRules.Rule selected;
    private boolean dirty;

    public SpawnRulesScreen(CompoundTag tag) {
        super(Lang.gui("spawn_rules.title"), null);
        ClientIndex.onTemplates(tag.getList("Templates", 10));
        ListTag list = tag.getList("Rules", 10);
        for (int i = 0; i < list.size(); i++) {
            rules.add(SpawnRules.Rule.load(list.getCompound(i)));
        }
        selected = rules.isEmpty() ? null : rules.get(0);
    }

    @Override
    protected void build() {
        int w = Math.min(500, width - 20);
        int h = Math.min(320, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;
        int listWidth = Math.min(160, w / 3);
        int bottom = py + h - Theme.CONTROL_HEIGHT - 12;

        UiList<SpawnRules.Rule> list = new UiList<SpawnRules.Rule>(rule -> Component.literal(rule.name.isBlank() ? rule.id : rule.name))
                .secondary(rule -> Component.literal(ClientIndex.templateName(rule.template)))
                .color(rule -> rule.enabled ? Theme.TEXT : Theme.TEXT_MUTED)
                .rowHeight(24).selected(() -> selected).onSelect(rule -> {
                    ui.setFocused(null);
                    selected = rule;
                    rebuild();
                }).emptyText(Lang.gui("spawn_rules.empty"));
        list.setItems(rules);
        panel.add(list).setBounds(px + 8, top, listWidth, bottom - top - Theme.CONTROL_HEIGHT - 4);
        int half = (listWidth - 4) / 2;
        panel.add(new UiButton(Lang.gui("spawn_rules.add"), () -> {
            SpawnRules.Rule rule = new SpawnRules.Rule();
            rule.name = Lang.gui("spawn_rules.new_name", rules.size() + 1).getString();
            if (!ClientIndex.templateIds().isEmpty()) {
                rule.template = ClientIndex.templateIds().get(0);
            }
            rules.add(rule);
            selected = rule;
            dirty = true;
            rebuild();
        }).setEnabled(rules.size() < SpawnRules.MAX_RULES)).setBounds(px + 8, bottom - Theme.CONTROL_HEIGHT, half, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("spawn_rules.remove"), () -> {
            rules.remove(selected);
            selected = rules.isEmpty() ? null : rules.get(0);
            dirty = true;
            rebuild();
        }).style(UiButton.Style.DANGER).setEnabled(selected != null))
                .setBounds(px + 12 + half, bottom - Theme.CONTROL_HEIGHT, listWidth - half - 4, Theme.CONTROL_HEIGHT);

        if (selected != null) {
            SpawnRules.Rule rule = selected;
            UiScrollPanel body = panel.add(new UiScrollPanel());
            int bx = px + listWidth + 14;
            body.setBounds(bx - 2, top, w - listWidth - 20, bottom - top);
            UiForm form = new UiForm(body, "spawn_rules", bx, top + 2, w - listWidth - 34).onChange(() -> dirty = true);
            form.text("name", () -> rule.name, value -> rule.name = value).maxLength(64);
            form.toggle("enabled", () -> rule.enabled, value -> rule.enabled = value);
            List<String> templates = new ArrayList<>();
            templates.add("");
            templates.addAll(ClientIndex.templateIds());
            form.dropdown("template", () -> templates, id -> id.isEmpty() ? Lang.gui("common.none") : Component.literal(ClientIndex.templateName(id)),
                    () -> rule.template, value -> rule.template = value).popupWidth(220);
            form.text("biomes", () -> String.join(", ", rule.biomes), value -> split(value, rule.biomes)).maxLength(1024)
                    .placeholder(Lang.gui("spawn_rules.anywhere"));
            form.text("dimensions", () -> String.join(", ", rule.dimensions), value -> split(value, rule.dimensions)).maxLength(512)
                    .placeholder(Lang.gui("spawn_rules.anywhere"));
            form.hint(form.label("lists.hint"));
            form.choice("time", SpawnRules.Time.class, () -> rule.time, value -> rule.time = value);
            form.number("chance", 0, 100, 1, () -> rule.chance, value -> rule.chance = value);
            form.integer("max_nearby", 1, 64, () -> rule.maxNearby, value -> rule.maxNearby = value);
            form.integer("min_distance", 0, 128, () -> rule.minDistance, value -> rule.minDistance = value);
            form.integer("max_distance", 1, 128, () -> rule.maxDistance, value -> rule.maxDistance = value);
            form.integer("min_light", 0, 15, () -> rule.minLight, value -> rule.minLight = value);
            form.integer("max_light", 0, 15, () -> rule.maxLight, value -> rule.maxLight = value);
            form.hint(form.label("despawn.hint"));
        }

        int bw = (w - 20) / 2;
        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        panel.add(new UiButton(Lang.gui("common.cancel"), this::onClose).style(UiButton.Style.GHOST)).setBounds(px + 8, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("spawn_rules.save"), this::save).style(UiButton.Style.PRIMARY))
                .setBounds(px + 12 + bw, by, w - 20 - bw, Theme.CONTROL_HEIGHT);
    }

    private static void split(String value, List<String> target) {
        target.clear();
        Arrays.stream(value.split(",")).map(String::trim).filter(entry -> !entry.isEmpty()).forEach(target::add);
    }

    private void save() {
        ui.setFocused(null);
        ListTag list = new ListTag();
        for (SpawnRules.Rule rule : rules) {
            rule.maxDistance = Math.max(rule.maxDistance, rule.minDistance + 1);
            list.add(rule.save());
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Rules", list);
        NbtTransfer.sendToServer(SpawnRules.CHANNEL_SAVE, tag);
        dirty = false;
        ui.toast(Lang.gui("spawn_rules.saved"), Theme.SUCCESS);
    }

    @Override
    public void onClose() {
        if (dirty) {
            UiDialog.open(ui, Lang.gui("editor.unsaved.title"), Lang.gui("spawn_rules.discard"), List.of(
                    new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                    }),
                    new UiDialog.Choice(Lang.gui("editor.discard"), UiButton.Style.DANGER, () -> {
                        dirty = false;
                        super.onClose();
                    })));
        } else {
            super.onClose();
        }
    }
}
