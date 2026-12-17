package com.ksorgh.yblknpc.client;

import net.minecraft.client.Minecraft;
import com.ksorgh.yblknpc.client.gui.screen.*;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.quest.*;
import com.ksorgh.yblknpc.dialog.*;
import com.ksorgh.yblknpc.script.ScriptLibrary;

public final class QuestClientChannels {
    private QuestClientChannels() {}
    public static void register() {
        NbtTransfer.registerClient(com.ksorgh.yblknpc.quest.ExternalJournal.CHANNEL_SYNC, ClientJournal::onSync);
        NbtTransfer.registerClient(com.ksorgh.yblknpc.quest.QuestRewardChoices.OFFER,tag->Minecraft.getInstance().setScreen(new com.ksorgh.yblknpc.client.gui.screen.QuestRewardScreen(tag)));
        NbtTransfer.registerClient(DialogService.CHANNEL_SHOW, tag -> {
            if (Minecraft.getInstance().screen instanceof DialogScreen dialog) {
                dialog.showPage(tag);
            } else {
                Minecraft.getInstance().setScreen(new DialogScreen(tag));
            }
        });
        NbtTransfer.registerClient(DialogService.CHANNEL_CLOSE, tag -> {
            if (Minecraft.getInstance().screen instanceof DialogScreen dialog) {
                dialog.closeFromServer();
            }
        });
        NbtTransfer.registerClient(DialogManager.CHANNEL_INDEX, tag -> {
            ClientIndex.onDialogs(tag.getList("Dialogs", 10));
            if (DialogEditorScreen.current() != null) {
                DialogEditorScreen.current().onIndex();
            }
        });
        NbtTransfer.registerClient(DialogManager.CHANNEL_TREE, tag -> {
            if (DialogEditorScreen.current() != null) {
                DialogEditorScreen.current().onTree(tag);
            }
        });
        NbtTransfer.registerClient(ScriptLibrary.CHANNEL_INDEX, tag -> {
            ClientIndex.onScripts(tag.getList("Scripts", 10));
            if (ScriptLibraryScreen.current() != null) {
                ScriptLibraryScreen.current().onIndex();
            }
        });
        NbtTransfer.registerClient(ScriptLibrary.CHANNEL_ENTRY, tag -> {
            if (ScriptLibraryScreen.current() != null) {
                ScriptLibraryScreen.current().onEntry(tag);
            }
        });
        NbtTransfer.registerClient(QuestManager.CHANNEL_INDEX, tag -> {
            ClientIndex.onQuests(tag.getList("Quests", 10));
            if (QuestEditorScreen.current() != null) {
                QuestEditorScreen.current().onIndex();
            }
        });
        NbtTransfer.registerClient(QuestManager.CHANNEL_ENTRY, tag -> {
            if (QuestEditorScreen.current() != null) {
                QuestEditorScreen.current().onEntry(tag);
            }
        });
        NbtTransfer.registerClient(QuestService.CHANNEL_LOG, tag -> {
            ClientQuests.onLog(tag);
            if (Minecraft.getInstance().screen instanceof JournalScreen log) {
                log.onLog();
            }
        });
        NbtTransfer.registerClient(QuestService.CHANNEL_OFFER, tag -> Minecraft.getInstance().setScreen(new QuestOfferScreen(tag)));
    }
}
