package com.ksorgh.yblknpc.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.screen.NpcInventoryScreen;
import com.ksorgh.yblknpc.client.gui.screen.NpcTradeScreen;
import com.ksorgh.yblknpc.registry.ModMenus;
import com.ksorgh.yblknpc.client.render.CorpseRenderer;
import com.ksorgh.yblknpc.client.render.NpcRenderer;
import com.ksorgh.yblknpc.registry.ModEntities;

@Mod.EventBusSubscriber(modid = YblkNpc.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    @SubscribeEvent
    public static void modelResources(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) resources ->
                net.minecraft.client.Minecraft.getInstance().execute(com.ksorgh.yblknpc.client.model.ClientModels::reload));
    }
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            if (com.ksorgh.yblknpc.compat.CompatHooks.isLoaded(com.ksorgh.yblknpc.compat.CompatHooks.GECKOLIB))
                com.ksorgh.yblknpc.compat.geckolib.GeckoAnimationDiagnostics.watchWhen(com.ksorgh.yblknpc.client.debug.GeoAnimationHud::isWatching);
            com.ksorgh.yblknpc.client.debug.GeoAnimationHud.setTool(com.ksorgh.yblknpc.item.NpcDebugWandItem::isHolding);
            com.ksorgh.yblknpc.client.render.PathRenderer.setAdditionalTool(stack -> stack.getItem() instanceof com.ksorgh.yblknpc.item.NpcDebugWandItem);
            com.ksorgh.yblknpc.entity.NpcEntity.addClientTicker(com.ksorgh.yblknpc.client.render.DisguiseRenderer::tick);
            MenuScreens.register(ModMenus.NPC_INVENTORY.get(), NpcInventoryScreen::new);
            MenuScreens.register(ModMenus.NPC_TRADE.get(), NpcTradeScreen::new);
        });
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(ClientKeys.JOURNAL);
        event.register(ClientKeys.COMPANIONS);
        event.register(ClientKeys.MAIL);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.CHAT_PANEL.id(), "quest_tracker", (gui,g,t,w,h) -> QuestTracker.render(g,t,w,h));
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.NPC.get(), NpcRenderer::new);
        event.registerEntityRenderer(ModEntities.CORPSE.get(), CorpseRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_BOLT.get(),net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.HEALING_POTION.get(),net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
    }
}
