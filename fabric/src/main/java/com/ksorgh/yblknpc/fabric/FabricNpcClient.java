package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.client.ClientIndex;
import com.ksorgh.yblknpc.client.gui.screen.TemplateBrowserScreen;
import com.ksorgh.yblknpc.client.gui.screen.TemplateSaveScreen;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import net.minecraft.client.Minecraft;
import com.ksorgh.yblknpc.entity.NpcAdmin;
import com.ksorgh.yblknpc.mail.MailManager;
import com.ksorgh.yblknpc.client.gui.screen.AdminScreen;
import com.ksorgh.yblknpc.client.gui.screen.MailScreen;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.compat.bettercombat.client.BetterCombatClientBridge;
import com.ksorgh.yblknpc.network.AttackAnimationPacket;
import com.ksorgh.yblknpc.network.ModNetwork;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public final class FabricNpcClient {
    public static void register() {
        NbtTransfer.registerClient(com.ksorgh.yblknpc.script.MotionClip.CHANNEL,
                com.ksorgh.yblknpc.client.render.ActorMotion::receive);
        NbtTransfer.registerClient(com.ksorgh.yblknpc.data.NpcTransfer.LIST,tag->{var mc=Minecraft.getInstance();if(mc.screen instanceof com.ksorgh.yblknpc.client.gui.screen.ExportBrowserScreen browser)browser.update(tag);else {mc.setScreen(new com.ksorgh.yblknpc.client.gui.screen.ExportBrowserScreen(tag));NbtTransfer.sendToServer(com.ksorgh.yblknpc.data.NpcTransfer.REQUEST,new net.minecraft.nbt.CompoundTag());}});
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
        NbtTransfer.registerClient(com.ksorgh.yblknpc.debug.NpcDebug.CHANNEL_LIST, com.ksorgh.yblknpc.client.debug.ClientDebug::onList);
        NbtTransfer.registerClient(com.ksorgh.yblknpc.debug.NpcDebug.CHANNEL_OVERLAY, com.ksorgh.yblknpc.client.debug.ClientDebug::onOverlay);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx ->
                com.ksorgh.yblknpc.client.debug.DebugOverlayRenderer.onRenderLevel(ctx.matrixStack(), ctx.camera().getPosition(), ctx.tickDelta()));
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((graphics, partial) ->
                com.ksorgh.yblknpc.client.debug.NavigationHud.draw(graphics));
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
        com.ksorgh.yblknpc.client.model.ClientModels.init();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> com.ksorgh.yblknpc.client.model.ClientModels.tickRequests());
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> com.ksorgh.yblknpc.client.model.ClientModels.disconnect());
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient("recruit_open", tag ->
                net.minecraft.client.Minecraft.getInstance().setScreen(new com.ksorgh.yblknpc.client.gui.screen.TransportScreen(tag)));
        net.minecraft.client.gui.screens.MenuScreens.register(com.ksorgh.yblknpc.registry.ModMenus.NPC_TRADE.get(), com.ksorgh.yblknpc.client.gui.screen.NpcTradeScreen::new);
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.trade.TradeService.CHANNEL_OFFERS, tag -> {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            if (player != null && player.containerMenu instanceof com.ksorgh.yblknpc.trade.NpcTradeMenu menu && menu.entityId() == tag.getInt("Entity"))
                menu.setOffers(tag);
        });
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient("role_transport", tag ->
                net.minecraft.client.Minecraft.getInstance().setScreen(new com.ksorgh.yblknpc.client.gui.screen.TransportScreen(tag)));
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.data.SharedFiles.CHANNEL_DATA, com.ksorgh.yblknpc.client.files.ClientFiles::onData);
        com.ksorgh.yblknpc.client.files.ClientFiles.onReceived(com.ksorgh.yblknpc.client.skin.NpcSkins::onFileReceived);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            com.ksorgh.yblknpc.client.files.ClientFiles.onDisconnect();
            com.ksorgh.yblknpc.client.skin.NpcSkins.onDisconnect();
        });
        com.ksorgh.yblknpc.entity.NpcEntity.addClientTicker(com.ksorgh.yblknpc.client.render.DisguiseRenderer::tick);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            com.ksorgh.yblknpc.client.model.SourceModels.clear();
            com.ksorgh.yblknpc.client.render.DisguiseRenderer.clear();
        });
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.entity.NpcEditing.CHANNEL_OPEN, com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen::open);
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.entity.NpcEditing.CHANNEL_SAVED, tag -> {
            if (net.minecraft.client.Minecraft.getInstance().screen instanceof com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen editor
                    && editor.session().entityId() == tag.getInt("Entity")) editor.onSaved(tag.getCompound("Sections"));
        });
        net.minecraft.client.gui.screens.MenuScreens.register(com.ksorgh.yblknpc.registry.ModMenus.NPC_INVENTORY.get(), com.ksorgh.yblknpc.client.gui.screen.NpcInventoryScreen::new);
        com.ksorgh.yblknpc.network.CustomSoundPacket.setClientHandler(com.ksorgh.yblknpc.client.files.ClientSounds::onPacket);
        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.SOUND, (client,handler,buf,response) -> {
            var packet = com.ksorgh.yblknpc.network.CustomSoundPacket.decode(buf);
            client.execute(() -> com.ksorgh.yblknpc.network.CustomSoundPacket.handle(packet));
        });
        com.ksorgh.yblknpc.client.files.ClientFiles.onReceived(com.ksorgh.yblknpc.client.files.ClientImages::onFileReceived);
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.entity.PathEditing.CHANNEL_VIEW, com.ksorgh.yblknpc.client.render.PathRenderer::onView);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> com.ksorgh.yblknpc.client.render.PathRenderer.draw(ctx.matrixStack(),ctx.camera().getPosition()));
        if (CompatHooks.isLoaded(CompatHooks.GECKOLIB)) {
            com.ksorgh.yblknpc.client.debug.GeoAnimationHud.setTool(player -> player.isHolding(com.ksorgh.yblknpc.registry.ModItems.NPC_WAND.get()));
            com.ksorgh.yblknpc.compat.geckolib.GeckoAnimationDiagnostics.watchWhen(com.ksorgh.yblknpc.client.debug.GeoAnimationHud::isWatching);
            net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((graphics,partial) -> com.ksorgh.yblknpc.client.debug.GeoAnimationHud.draw(graphics));
        }
        com.ksorgh.yblknpc.network.SpeechPacket.setClientHandler(com.ksorgh.yblknpc.client.ClientSpeech::onSpeech);
        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.SPEECH, (client,handler,buf,response) -> {
            var packet = com.ksorgh.yblknpc.network.SpeechPacket.decode(buf);
            client.execute(() -> com.ksorgh.yblknpc.network.SpeechPacket.handle(packet));
        });
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,client) -> com.ksorgh.yblknpc.client.ClientSpeech.clear());
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.role.RoleService.CHANNEL_FOLLOWER, tag -> {
            var client = net.minecraft.client.Minecraft.getInstance();
            if (client.screen instanceof com.ksorgh.yblknpc.client.gui.screen.FollowerScreen screen) screen.update(tag);
            else client.setScreen(new com.ksorgh.yblknpc.client.gui.screen.FollowerScreen(tag));
        });
        com.ksorgh.yblknpc.client.QuestClientChannels.register();
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g,t) -> com.ksorgh.yblknpc.client.QuestTracker.render(g,t,g.guiWidth(),g.guiHeight()));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
                com.ksorgh.yblknpc.client.ClientCommands.register(dispatcher));
        var mail = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(com.ksorgh.yblknpc.client.ClientKeys.MAIL);
        var journal = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                com.ksorgh.yblknpc.client.ClientKeys.JOURNAL);
        var companions = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
                com.ksorgh.yblknpc.client.ClientKeys.COMPANIONS);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (mail.consumeClick()) if (mc.screen == null && mc.player != null)
                NbtTransfer.sendToServer(MailManager.CHANNEL_OPEN, new net.minecraft.nbt.CompoundTag());
            while(journal.consumeClick()) if(mc.screen==null && mc.player!=null) mc.setScreen(new com.ksorgh.yblknpc.client.gui.screen.JournalScreen());
            while(companions.consumeClick()) {
                var tag=new net.minecraft.nbt.CompoundTag();
                if(mc.crosshairPickEntity!=null){tag.putInt("Target",mc.crosshairPickEntity.getId());if(mc.crosshairPickEntity instanceof com.ksorgh.yblknpc.entity.NpcEntity)tag.putInt("Npc",mc.crosshairPickEntity.getId());}
                if(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)com.ksorgh.yblknpc.data.NbtUtil.putPos(tag,"Point",hit.getBlockPos().relative(hit.getDirection()));
                com.ksorgh.yblknpc.network.NbtTransfer.sendToServer(com.ksorgh.yblknpc.role.NpcSquads.CHANNEL_MENU,tag);
            }
        });
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client,screen,width,height) -> {
            boolean creative = screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
            if (!(creative || screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) || !com.ksorgh.yblknpc.client.gui.ui.Theme.config(com.ksorgh.yblknpc.config.ClientConfig.JOURNAL_BUTTON,true)) return;
            var button = new com.ksorgh.yblknpc.client.gui.JournalButton((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)screen,creative);
            net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(button);
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.beforeRender(screen).register((s,g,x,y,t) -> button.beginFrame());
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s,g,x,y,t) -> button.drawAfterEffects(g,x,y,t));
        });
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.entity.NpcBoss.MUSIC,com.ksorgh.yblknpc.client.BossMusic::receive);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,client) -> com.ksorgh.yblknpc.client.BossMusic.clear());
        EntityRendererRegistry.register(FabricNpcRegistry.MAGIC_BOLT,net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        EntityRendererRegistry.register(FabricNpcRegistry.HEALING_POTION,net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.spawn.NpcSpawnerBlock.CHANNEL_OPEN,tag -> net.minecraft.client.Minecraft.getInstance().setScreen(new com.ksorgh.yblknpc.client.gui.screen.SpawnerScreen(tag)));
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.role.PortOffice.CHANNEL,com.ksorgh.yblknpc.client.gui.screen.PortScreen::open);
        com.ksorgh.yblknpc.network.NbtTransfer.registerClient(com.ksorgh.yblknpc.spawn.SpawnRules.CHANNEL_RULES,tag -> net.minecraft.client.Minecraft.getInstance().setScreen(new com.ksorgh.yblknpc.client.gui.screen.SpawnRulesScreen(tag)));
        EntityRendererRegistry.register(FabricNpcRegistry.CORPSE,com.ksorgh.yblknpc.client.render.CorpseRenderer::new);
        EntityRendererRegistry.register(FabricNpcRegistry.NPC, FabricNpcRenderer::new);
        if (CompatHooks.isLoaded(CompatHooks.BETTER_COMBAT)) BetterCombatClientBridge.init();
        ClientPlayNetworking.registerGlobalReceiver(ModNetwork.ATTACK, (client, handler, buf, reply) -> {
            var attack = AttackAnimationPacket.decode(buf);
            client.execute(() -> AttackAnimationPacket.handle(attack));
        });
    }
}
