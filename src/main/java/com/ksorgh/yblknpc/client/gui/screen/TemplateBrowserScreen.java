package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDialog;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiSearchList;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.spawn.SpawnRules;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;

/** The template library: browse by tab, rename, move, delete, and place one where the cloner was used. */
public class TemplateBrowserScreen extends UiScreen {
    private static String tab = "";
    @Nullable
    private static String selected;
    @Nullable
    private final CompoundTag target;

    /** {@code target} holds the position (X, Y, Z, Yaw) to place at, or is null to only manage templates. */
    public TemplateBrowserScreen(@Nullable CompoundTag target) {
        super(Lang.gui("templates.title"), null);
        this.target = target;
        if (target != null && target.contains("Templates")) {
            ClientIndex.onTemplates(target.getList("Templates", 10));
        } else {
            NbtTransfer.sendToServer(NpcTemplates.CHANNEL_LIST, new CompoundTag());
        }
    }

    public void onIndex() {
        rebuild();
    }

    @Override
    protected void build() {
        int w = Math.min(440, width - 20);
        int h = Math.min(280, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;
        int listWidth = Math.min(200, w / 2);

        List<String> tabs = new ArrayList<>();
        tabs.add("");
        tabs.addAll(ClientIndex.templateTabs());
        if (!tabs.contains(tab)) {
            tab = "";
        }
        UiDropdown<String> tabChoice = new UiDropdown<>(() -> tabs, value -> value.isEmpty() ? Lang.gui("templates.all_tabs") : Component.literal(value),
                () -> tab, value -> {
            tab = value;
            rebuild();
        });
        panel.add(tabChoice).tooltip(Lang.gui("templates.tab_filter")).setBounds(px + 8, top, listWidth, Theme.CONTROL_HEIGHT);

        List<String> ids = ClientIndex.templateIds().stream().filter(id -> tab.isEmpty() || tab.equals(ClientIndex.templateTab(id))).toList();
        if (selected != null && !ClientIndex.templateIds().contains(selected)) {
            selected = null;
        }
        UiSearchList<String> list = new UiSearchList<>(id -> Component.literal(ClientIndex.templateName(id)));
        list.list().secondary(id -> Component.literal(ClientIndex.templateTab(id))).selected(() -> selected).onSelect(id -> {
            selected = id;
            rebuild();
        }).onActivate(this::place).emptyText(Lang.gui("templates.empty"));
        list.list().setItems(ids);
        int listTop = top + Theme.CONTROL_HEIGHT + 4;
        int bottom = py + h - Theme.CONTROL_HEIGHT - 12;
        panel.add(list).setBounds(px + 8, listTop, listWidth, bottom - listTop);

        int dx = px + listWidth + 16;
        int dw = w - listWidth - 24;
        if (selected != null) {
            String id = selected;
            UiForm form = new UiForm(panel, "templates", dx, top, dw).labelRatio(0.32F);
            String[] name = {ClientIndex.templateName(id)};
            String[] tabName = {ClientIndex.templateTab(id)};
            form.text("name", () -> name[0], value -> name[0] = value).maxLength(64);
            form.text("tab", () -> tabName[0], value -> tabName[0] = value).maxLength(32);
            form.full(new UiButton(Lang.gui("templates.apply"), () -> {
                ui.setFocused(null);
                CompoundTag tag = new CompoundTag();
                tag.putString("Id", id);
                tag.putString("Name", name[0].trim());
                tag.putString("Tab", tabName[0].trim());
                NbtTransfer.sendToServer(NpcTemplates.CHANNEL_UPDATE, tag);
            }), Theme.CONTROL_HEIGHT).tooltip(Lang.gui("templates.apply.tooltip"));
            form.full(new UiButton(Lang.gui("templates.delete"), () -> UiDialog.open(ui, Lang.gui("templates.delete"),
                    Lang.gui("templates.delete.confirm", ClientIndex.templateName(id)), List.of(
                            new UiDialog.Choice(Lang.gui("common.cancel"), UiButton.Style.GHOST, () -> {
                            }),
                            new UiDialog.Choice(Lang.gui("templates.delete"), UiButton.Style.DANGER, () -> {
                                CompoundTag tag = new CompoundTag();
                                tag.putString("Id", id);
                                NbtTransfer.sendToServer(NpcTemplates.CHANNEL_DELETE, tag);
                                selected = null;
                            })))).style(UiButton.Style.DANGER), Theme.CONTROL_HEIGHT);
            form.hint(Lang.gui("templates.id", id));
        } else {
            panel.add(new UiLabel(Lang.gui(target != null ? "templates.choose_to_place" : "templates.choose")).color(Theme.TEXT_MUTED).wrap())
                    .setBounds(dx, top + 4, dw, 30);
        }

        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        int bw = (w - 24) / 3;
        panel.add(new UiButton(Lang.gui("common.cancel"), this::onClose).style(UiButton.Style.GHOST)).setBounds(px + 8, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("templates.spawn_rules"), () -> NbtTransfer.sendToServer(SpawnRules.CHANNEL_GET, new CompoundTag())))
                .tooltip(Lang.gui("templates.spawn_rules.tooltip")).setBounds(px + 12 + bw, by, bw, Theme.CONTROL_HEIGHT);
        if (target != null) {
            panel.add(new UiButton(Lang.gui("templates.place"), () -> place(selected)).style(UiButton.Style.PRIMARY))
                    .setEnabled(selected != null).setBounds(px + 16 + bw * 2, by, w - 24 - bw * 2, Theme.CONTROL_HEIGHT);
        }
    }

    private void place(@Nullable String id) {
        if (target == null || id == null) {
            return;
        }
        CompoundTag tag = target.copy();
        tag.remove("Templates");
        tag.putString("Id", id);
        NbtTransfer.sendToServer(NpcTemplates.CHANNEL_SPAWN, tag);
        onClose();
    }
}
