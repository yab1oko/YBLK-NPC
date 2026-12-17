package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.NpcSpawnerBlock;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;

/** Settings of one NPC spawner block. */
public class SpawnerScreen extends UiScreen {
    private final long pos;
    private final CompoundTag config;
    private final int alive;

    public SpawnerScreen(CompoundTag tag) {
        super(Lang.gui("spawner.title"), null);
        this.pos = tag.getLong("Pos");
        this.config = tag.getCompound("Config");
        this.alive = tag.getInt("Alive");
        ClientIndex.onTemplates(tag.getList("Templates", 10));
    }

    @Override
    protected void build() {
        int w = Math.min(320, width - 20);
        int h = 210;
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        UiForm form = new UiForm(panel, "spawner", px + 10, panel.contentTop() + 4, w - 20);
        List<String> templates = new ArrayList<>();
        templates.add("");
        templates.addAll(ClientIndex.templateIds());
        form.dropdown("template", () -> templates, id -> id.isEmpty() ? Lang.gui("common.none") : Component.literal(ClientIndex.templateName(id)),
                () -> config.getString("Template"), value -> config.putString("Template", value)).popupWidth(Math.max(200, w / 2));
        form.integer("max_alive", 1, 32, () -> config.getInt("MaxAlive"), value -> config.putInt("MaxAlive", value));
        form.integer("radius", 0, 32, () -> config.getInt("Radius"), value -> config.putInt("Radius", value));
        form.integer("delay", 1, 86400, () -> config.getInt("Delay"), value -> config.putInt("Delay", value));
        form.integer("activation_range", 0, 256, () -> config.getInt("ActivationRange"), value -> config.putInt("ActivationRange", value));
        form.hint(Lang.gui("spawner.alive", alive));

        int bw = (w - 28) / 3;
        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        panel.add(new UiButton(Lang.gui("common.cancel"), this::onClose).style(UiButton.Style.GHOST)).setBounds(px + 10, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("spawner.clear"), () -> {
            NbtTransfer.sendToServer(NpcSpawnerBlock.CHANNEL_CLEAR, posTag());
            onClose();
        }).style(UiButton.Style.DANGER)).tooltip(Lang.gui("spawner.clear.tooltip")).setBounds(px + 14 + bw, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("spawner.save"), () -> {
            ui.setFocused(null);
            CompoundTag tag = posTag();
            tag.put("Config", config);
            NbtTransfer.sendToServer(NpcSpawnerBlock.CHANNEL_SAVE, tag);
            onClose();
        }).style(UiButton.Style.PRIMARY)).setBounds(px + 18 + bw * 2, by, w - 28 - bw * 2, Theme.CONTROL_HEIGHT);
    }

    private CompoundTag posTag() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Pos", pos);
        return tag;
    }
}
