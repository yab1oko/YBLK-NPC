package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiDropdown;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

/** Saving the clicked NPC as a template: a name and a tab. */
public class TemplateSaveScreen extends UiScreen {
    private static String lastTab = "";
    private final int npcId;
    private String name;
    private String tab = lastTab;

    public TemplateSaveScreen(CompoundTag tag) {
        super(Lang.gui("templates.save_title"), null);
        this.npcId = tag.getInt("Npc");
        this.name = tag.getString("Name");
        NbtTransfer.sendToServer(NpcTemplates.CHANNEL_LIST, new CompoundTag());
    }

    @Override
    protected void build() {
        int w = Math.min(280, width - 20);
        int h = 134;
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        UiForm form = new UiForm(panel, "templates", px + 10, panel.contentTop() + 4, w - 20).labelRatio(0.32F);
        form.text("name", () -> name, value -> name = value).maxLength(64).onEnter(this::save);
        form.text("tab", () -> tab, value -> tab = value).maxLength(32);
        List<String> tabs = ClientIndex.templateTabs();
        if (!tabs.isEmpty()) {
            UiDropdown<String> existing = new UiDropdown<>(() -> tabs, Component::literal, () -> null, value -> {
                tab = value;
                rebuild();
            });
            existing.emptyLabel(Lang.gui("templates.existing_tab"));
            form.row("existing_tab", existing);
        }
        int bw = (w - 24) / 2;
        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        panel.add(new UiButton(Lang.gui("common.cancel"), this::onClose).style(UiButton.Style.GHOST)).setBounds(px + 10, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("templates.save"), this::save).style(UiButton.Style.PRIMARY))
                .setBounds(px + w - 10 - bw, by, bw, Theme.CONTROL_HEIGHT);
    }

    private void save() {
        ui.setFocused(null);
        CompoundTag tag = new CompoundTag();
        tag.putInt("Npc", npcId);
        tag.putString("Name", name.trim());
        tag.putString("Tab", tab.trim());
        lastTab = tab.trim();
        NbtTransfer.sendToServer(NpcTemplates.CHANNEL_SAVE, tag);
        onClose();
    }

    /** The tab list arrived. */
    public void onIndex() {
        rebuild();
    }
}
