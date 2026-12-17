package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.network.NbtTransfer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

public final class ClientTransferProbe {
    private static final com.ksorgh.yblknpc.data.AppearanceData skin = new com.ksorgh.yblknpc.data.AppearanceData();

    private static boolean skinReady(Minecraft client) {
        var fallback = com.ksorgh.yblknpc.client.skin.NpcSkins.STEVE;
        if (skin.skin.isEmpty()) {
            skin.skinSource = com.ksorgh.yblknpc.data.AppearanceData.SkinSource.FILE;
            skin.skin = "qa-steve.png";
            var file = com.ksorgh.yblknpc.client.skin.ClientFolders.skins().resolve(skin.skin);
            try (var png = client.getResourceManager().open(fallback)) {
                java.nio.file.Files.copy(png, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException ex) { throw new AssertionError("QA skin setup", ex); }
        }
        var texture = com.ksorgh.yblknpc.client.skin.NpcSkins.skinFor(skin);
        return !texture.equals(fallback) && client.getTextureManager().getTexture(texture) instanceof net.minecraft.client.renderer.texture.DynamicTexture;
    }

    private static void checkDisguise(Minecraft client) {
        var npc = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(client.level);
        var appearance = npc.appearance().copy();
        appearance.model = com.ksorgh.yblknpc.data.AppearanceData.Model.ENTITY;
        appearance.entityType = "minecraft:iron_golem";
        appearance.scale = 1.5F;
        npc.setAppearance(appearance);
        var dummy = (net.minecraft.world.entity.animal.IronGolem)com.ksorgh.yblknpc.client.render.DisguiseRenderer.dummyFor(npc, appearance.disguiseType(), "");
        if (dummy == null || Math.abs(npc.getBbWidth() - dummy.getBbWidth()*1.5) > 0.001) throw new AssertionError("Disguise dimensions");
        var signal = new net.minecraft.nbt.CompoundTag();
        signal.putLong("Start", client.level.getGameTime()); signal.putInt("Duration", 20); signal.putByte("Event",(byte)4);
        com.ksorgh.yblknpc.client.render.VanillaDisguiseAnimations.apply(npc, dummy, signal, true, false);
        if (dummy.getAttackAnimationTick() != 10) throw new AssertionError("Disguise attack timeline");
        System.out.println("PASS: scaled iron golem disguise and native attack animation");
    }

    public static void init() {
        int[] ticks = {0};
        boolean[] echoed = {false};
        boolean[] tradeRequested = {false};
        int[] editorStep = {0};
        boolean[] clicked = {false};
        int[] duel = {-1, -1, -1, -1};
        NbtTransfer.registerClient("qa_duel", tag -> {
            duel[0] = tag.getInt("Npc");
            duel[1] = tag.getInt("Victim");
            duel[2] = tag.getInt("Sword");
            duel[3] = tag.getInt("Opponent");
        });
        NbtTransfer.registerClient("qa_roundtrip", tag -> {
            if (!TransferProbe.payload().equals(tag)) throw new AssertionError("Corrupt NBT echo");
            System.out.println("PASS: Fabric client/server NBT round trip, 90000 bytes");
            echoed[0] = true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (echoed[0] && client.player != null) {
                var data = com.ksorgh.yblknpc.data.PlayerNpcData.get(client.player);
                if (data.reputation("qa", 0) == 37 && data.money() == 512 && data.bank("qa").isEmpty()) {
                    if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("geckolib")
                            && !(ClientDuelProbe.swordObserved(client, duel[2], duel[3]) && ClientDuelProbe.observed(client, duel[0], duel[1]))) {
                        if (++ticks[0] > 1200) throw new AssertionError("No synchronized NPC attack, mesh movement, or damage");
                        return;
                    }
                    echoed[0] = false;
                    checkDisguise(client);
                    if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("geckolib")) {
                        System.out.println("PASS: humanoid NPC dealt sword damage and received Better Combat animation on client");
                        GeckoModelProbe.check();
                    }
                    System.out.println("PASS: player save and private player data sync");
                    tradeRequested[0] = true;
                    NbtTransfer.sendToServer("qa_open_trade", new net.minecraft.nbt.CompoundTag());
                    return;
                }
            }
            if (tradeRequested[0] && client.screen instanceof com.ksorgh.yblknpc.client.gui.screen.NpcTradeScreen
                    && client.player.containerMenu instanceof com.ksorgh.yblknpc.trade.NpcTradeMenu menu) {
                var offer = menu.offers().offers.get(0);
                if (!clicked[0]) {
                    if (offer.price != 3 || offer.stockLeft() != 1) throw new AssertionError("Wrong trade quote");
                    client.gameMode.handleInventoryButtonClick(menu.containerId, 0);
                    clicked[0] = true;
                } else if (offer.stockLeft() == 0 && com.ksorgh.yblknpc.data.PlayerNpcData.get(client.player).money() == 509
                        && client.player.getInventory().countItem(net.minecraft.world.item.Items.AMETHYST_SHARD) == 1 && skinReady(client)) {
                    System.out.println("PASS: opened NPC trade screen, bought item, and synchronized wallet and stock");
                    System.out.println("PASS: file skin loaded into a dynamic Minecraft texture");
                    tradeRequested[0] = false;
                    editorStep[0] = 1;
                    NbtTransfer.sendToServer("qa_open_editor",new net.minecraft.nbt.CompoundTag());
                    return;
                }
            }
            if (editorStep[0] > 0 && client.screen instanceof com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen editor) {
                var session = editor.session();
                com.ksorgh.yblknpc.data.StatsData stats = session.get("stats");
                if (editorStep[0] == 1) {
                    stats.name = "QA saved NPC";
                    stats.maxHealth = 144;
                    stats.refillHealth = true;
                    editor.markDirty("stats");
                    NbtTransfer.sendToServer(com.ksorgh.yblknpc.entity.NpcEditing.CHANNEL_SAVE,session.buildSave(false));
                    editorStep[0] = 2;
                } else if (editorStep[0] == 2 && !session.isDirty() && session.entity() != null && session.entity().getHealth() == 144
                        && stats.name.equals("QA saved NPC")) {
                    System.out.println("PASS: wand opened editor, server saved NPC stats and refreshed the client");
                    editor.sendAction("open_inventory",new net.minecraft.nbt.CompoundTag());
                    editorStep[0] = 3;
                } else if (editorStep[0] == 4) {
                    System.out.println("PASS: NPC equipment menu opened and returned to editor");
                    try {
                        var select = editor.getClass().getDeclaredMethod("selectTab", int.class);
                        select.setAccessible(true);
                        for (int i=0; i<com.ksorgh.yblknpc.client.gui.editor.EditorTabs.create().size(); i++) select.invoke(editor,i);
                    } catch (ReflectiveOperationException ex) { throw new AssertionError("Editor tabs",ex); }
                    System.out.println("PASS: opened all 13 NPC editor tabs");
                    client.setScreen(new com.ksorgh.yblknpc.client.gui.screen.JournalScreen());
                    editorStep[0] = 5;
                }
            } else if (editorStep[0] == 3 && client.screen instanceof com.ksorgh.yblknpc.client.gui.screen.NpcInventoryScreen inv) {
                com.ksorgh.yblknpc.network.ClientNpcActions.send(inv.getMenu().entityId(),"reopen",new net.minecraft.nbt.CompoundTag());
                editorStep[0] = 4;
            }
            if (editorStep[0] == 5 && client.screen instanceof com.ksorgh.yblknpc.client.gui.screen.JournalScreen journal) {
                com.ksorgh.yblknpc.client.gui.screen.FactionManagerScreen.openSettings(journal,true);
                editorStep[0] = 6;
            } else if (editorStep[0] == 6 && client.screen instanceof com.ksorgh.yblknpc.client.gui.screen.FactionManagerScreen) {
                NbtTransfer.sendToServer(com.ksorgh.yblknpc.mail.MailManager.CHANNEL_OPEN,new net.minecraft.nbt.CompoundTag());
                editorStep[0] = 7;
            } else if (editorStep[0] == 7 && client.screen instanceof com.ksorgh.yblknpc.client.gui.screen.MailScreen) {
                System.out.println("PASS: journal, mob faction settings and server mailbox opened");
                NbtTransfer.sendToServer("qa_talk",new net.minecraft.nbt.CompoundTag());
                editorStep[0] = 8;
            } else if ((editorStep[0] == 8 || editorStep[0] == 9) && client.screen instanceof com.ksorgh.yblknpc.client.gui.screen.DialogScreen conversation) {
                try {
                    var line = conversation.getClass().getDeclaredField("text");
                    line.setAccessible(true);
                    String expected = editorStep[0] == 8 ? "First line" : "Second line";
                    if (expected.equals(line.get(conversation))) {
                        if (!conversation.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_1,0,0)) throw new AssertionError("Dialog reply ignored");
                        editorStep[0]++;
                    }
                } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
            } else if (editorStep[0] == 10 && client.screen == null) {
                System.out.println("PASS: NPC interaction opened conversation, reply selected second line and closed dialog");
                editorStep[0] = 0;
                client.stop();
            }
            if (++ticks[0] > 2400) throw new AssertionError("Fabric NBT echo timeout");
            if (client.player != null && !client.player.getTags().contains("qa_sent")) {
                client.player.addTag("qa_sent");
                NbtTransfer.sendToServer("qa_roundtrip", TransferProbe.payload());
            }
        });
    }
}
