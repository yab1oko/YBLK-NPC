package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.util.Lang;

/** An NPC offers a quest: what it is about and what it gives, with accept and decline. */
public class QuestOfferScreen extends UiScreen {
    private final int npcId;
    private final Quest quest;

    public QuestOfferScreen(CompoundTag offer) {
        super(Lang.gui("quest.offer.title", offer.getString("NpcName")), null);
        this.npcId = offer.getInt("Npc");
        this.quest = Quest.load(offer.getCompound("Quest"));
    }

    @Override
    protected void build() {
        int w = Math.min(320, width - 20);
        int h = Math.min(260, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);
        int top = panel.contentTop() + 4;
        panel.add(new UiLabel(Component.literal(quest.displayTitle())).color(Theme.WARNING)).setBounds(px + 10, top, w - 20, 10);
        UiScrollPanel body = panel.add(new UiScrollPanel());
        int bodyBottom = py + h - Theme.CONTROL_HEIGHT - 14;
        body.setBounds(px + 6, top + 14, w - 12, bodyBottom - top - 14);
        QuestView.build(body, quest, null, px + 10, top + 16, w - 28);

        int bw = (w - 26) / 2;
        int by = py + h - Theme.CONTROL_HEIGHT - 8;
        panel.add(new UiButton(Lang.gui("quest.offer.decline"), this::onClose).style(UiButton.Style.GHOST))
                .setBounds(px + 10, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("quest.offer.accept"), () -> {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Npc", npcId);
            tag.putString("Quest", quest.id);
            NbtTransfer.sendToServer(QuestService.CHANNEL_ACCEPT, tag);
            onClose();
        }).style(UiButton.Style.PRIMARY)).setBounds(px + w - 10 - bw, by, bw, Theme.CONTROL_HEIGHT);
    }
}
