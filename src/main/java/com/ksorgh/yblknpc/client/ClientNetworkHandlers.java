package com.ksorgh.yblknpc.client;

import net.minecraft.client.Minecraft;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.DialogEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.DialogScreen;
import com.ksorgh.yblknpc.client.gui.screen.AdminScreen;
import com.ksorgh.yblknpc.client.gui.screen.FollowerScreen;
import com.ksorgh.yblknpc.client.gui.screen.MailScreen;
import com.ksorgh.yblknpc.client.gui.screen.QuestEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.JournalScreen;
import com.ksorgh.yblknpc.client.gui.screen.QuestOfferScreen;
import com.ksorgh.yblknpc.client.gui.screen.ScriptLibraryScreen;
import com.ksorgh.yblknpc.client.gui.screen.SpawnRulesScreen;
import com.ksorgh.yblknpc.client.gui.screen.SpawnerScreen;
import com.ksorgh.yblknpc.client.gui.screen.TemplateBrowserScreen;
import com.ksorgh.yblknpc.client.gui.screen.TemplateSaveScreen;
import com.ksorgh.yblknpc.client.gui.screen.TransportScreen;
import com.ksorgh.yblknpc.dialog.DialogManager;
import com.ksorgh.yblknpc.dialog.DialogService;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.economy.CurrencySync;
import com.ksorgh.yblknpc.quest.QuestManager;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.role.RoleService;
import com.ksorgh.yblknpc.spawn.NpcSpawnerBlock;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.spawn.SpawnRules;
import com.ksorgh.yblknpc.script.ScriptLibrary;
import com.ksorgh.yblknpc.client.render.PathRenderer;
import com.ksorgh.yblknpc.client.skin.NpcSkins;
import com.ksorgh.yblknpc.data.PlayerDataEvents;
import com.ksorgh.yblknpc.client.debug.ClientDebug;
import com.ksorgh.yblknpc.client.files.ClientFiles;
import com.ksorgh.yblknpc.debug.NpcDebug;
import com.ksorgh.yblknpc.client.files.ClientImages;
import com.ksorgh.yblknpc.data.SharedFiles;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.entity.NpcAdmin;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.mail.MailManager;
import com.ksorgh.yblknpc.entity.PathEditing;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.network.SpeechPacket;
import com.ksorgh.yblknpc.network.CustomSoundPacket;
import com.ksorgh.yblknpc.client.files.ClientSounds;
import com.ksorgh.yblknpc.trade.NpcTradeMenu;
import com.ksorgh.yblknpc.trade.TradeService;

/** Client handlers of NBT transfers; registered once on the physical client. */
public final class ClientNetworkHandlers {
    private ClientNetworkHandlers() {
    }

    public static void init() {
        NbtTransfer.registerClient(com.ksorgh.yblknpc.entity.NpcBoss.MUSIC,BossMusic::receive);
        NbtTransfer.registerClient(com.ksorgh.yblknpc.data.NpcTransfer.LIST,tag->{var mc=Minecraft.getInstance();if(mc.screen instanceof com.ksorgh.yblknpc.client.gui.screen.ExportBrowserScreen browser)browser.update(tag);else {mc.setScreen(new com.ksorgh.yblknpc.client.gui.screen.ExportBrowserScreen(tag));NbtTransfer.sendToServer(com.ksorgh.yblknpc.data.NpcTransfer.REQUEST,new net.minecraft.nbt.CompoundTag());}});
        com.ksorgh.yblknpc.client.model.ClientModels.init();
        NbtTransfer.registerClient(NpcEditing.CHANNEL_OPEN, NpcEditorScreen::open);
        NbtTransfer.registerClient(SharedFiles.CHANNEL_DATA, ClientFiles::onData);
        NbtTransfer.registerClient(NpcDebug.CHANNEL_LIST, ClientDebug::onList);
        NbtTransfer.registerClient(NpcDebug.CHANNEL_OVERLAY, ClientDebug::onOverlay);
        ClientFiles.onReceived(NpcSkins::onFileReceived);
        ClientFiles.onReceived(ClientImages::onFileReceived);
        NbtTransfer.registerClient(PathEditing.CHANNEL_VIEW, PathRenderer::onView);
        NbtTransfer.registerClient(FactionManager.CHANNEL_SYNC, ClientFactions::onFactions);
        NbtTransfer.registerClient(PlayerDataEvents.CHANNEL_SYNC, ClientFactions::onPlayerData);
        NbtTransfer.registerClient(com.ksorgh.yblknpc.quest.ExternalJournal.CHANNEL_SYNC, ClientJournal::onSync);
        NbtTransfer.registerClient(CurrencySync.CHANNEL_SYNC, Currency::setClientView);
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
        NbtTransfer.registerClient(RoleService.CHANNEL_FOLLOWER, tag -> {
            if (Minecraft.getInstance().screen instanceof FollowerScreen screen) {
                screen.update(tag);
            } else {
                Minecraft.getInstance().setScreen(new FollowerScreen(tag));
            }
        });
        NbtTransfer.registerClient(com.ksorgh.yblknpc.quest.QuestRewardChoices.OFFER,tag->Minecraft.getInstance().setScreen(new com.ksorgh.yblknpc.client.gui.screen.QuestRewardScreen(tag)));
        NbtTransfer.registerClient("recruit_open", tag -> Minecraft.getInstance().setScreen(new TransportScreen(tag)));
        NbtTransfer.registerClient(RoleService.CHANNEL_TRANSPORT, tag -> Minecraft.getInstance().setScreen(new TransportScreen(tag)));
        NbtTransfer.registerClient(NpcTemplates.CHANNEL_INDEX, tag -> {
            ClientIndex.onTemplates(tag.getList("Templates", 10));
            if (Minecraft.getInstance().screen instanceof TemplateBrowserScreen browser) {
                browser.onIndex();
            } else if (Minecraft.getInstance().screen instanceof TemplateSaveScreen save) {
                save.onIndex();
            }
        });
        NbtTransfer.registerClient(NpcTemplates.CHANNEL_CLONER_OPEN, tag -> Minecraft.getInstance().setScreen(new TemplateBrowserScreen(tag)));
        NbtTransfer.registerClient(NpcTemplates.CHANNEL_CLONER_SAVE, tag -> Minecraft.getInstance().setScreen(new TemplateSaveScreen(tag)));
        NbtTransfer.registerClient(NpcSpawnerBlock.CHANNEL_OPEN, tag -> Minecraft.getInstance().setScreen(new SpawnerScreen(tag)));
        NbtTransfer.registerClient(SpawnRules.CHANNEL_RULES, tag -> Minecraft.getInstance().setScreen(new SpawnRulesScreen(tag)));
        SpeechPacket.setClientHandler(ClientSpeech::onSpeech);
        CustomSoundPacket.setClientHandler(ClientSounds::onPacket);
        NbtTransfer.registerClient(MailManager.CHANNEL_BOX, tag -> {
            if (Minecraft.getInstance().screen instanceof MailScreen mail) {
                mail.update(tag);
            } else {
                Minecraft.getInstance().setScreen(new MailScreen(tag));
            }
        });
        NbtTransfer.registerClient(NpcAdmin.CHANNEL_NPCS, tag -> {
            if (Minecraft.getInstance().screen instanceof AdminScreen admin) {
                admin.update(tag);
            } else {
                Minecraft.getInstance().setScreen(new AdminScreen(tag));
            }
        });
        NbtTransfer.registerClient(TradeService.CHANNEL_OFFERS, tag -> {
            if (Minecraft.getInstance().player != null
                    && Minecraft.getInstance().player.containerMenu instanceof NpcTradeMenu menu && menu.entityId() == tag.getInt("Entity")) {
                menu.setOffers(tag);
            }
        });
        NbtTransfer.registerClient(NpcEditing.CHANNEL_SAVED, tag -> {
            if (Minecraft.getInstance().screen instanceof NpcEditorScreen editor
                    && editor.session().entityId() == tag.getInt("Entity")) {
                editor.onSaved(tag.getCompound("Sections"));
            }
        });
    }
}
