package com.ksorgh.yblknpc.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.screen.NpcInventoryScreen;
import com.ksorgh.yblknpc.client.gui.screen.NpcTradeScreen;
import com.ksorgh.yblknpc.registry.ModMenus;
import com.ksorgh.yblknpc.client.render.CorpseRenderer;
import com.ksorgh.yblknpc.client.render.NpcRenderer;
import com.ksorgh.yblknpc.registry.ModEntities;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    @SubscribeEvent
    public static void modelResources(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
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
        });
    }

    @SubscribeEvent
    public static void screens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.NPC_INVENTORY.get(), NpcInventoryScreen::new);
        event.register(ModMenus.NPC_TRADE.get(), NpcTradeScreen::new);
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(ClientKeys.JOURNAL);
        event.register(ClientKeys.COMPANIONS);
        event.register(ClientKeys.MAIL);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CHAT, YblkNpc.id("quest_tracker"), (g,t) -> QuestTracker.render(g,t.getGameTimeDeltaPartialTick(false),g.guiWidth(),g.guiHeight()));
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.NPC.get(), NpcRenderer::new);
        event.registerEntityRenderer(ModEntities.CORPSE.get(), CorpseRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_BOLT.get(),net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.HEALING_POTION.get(),net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
    }
}
