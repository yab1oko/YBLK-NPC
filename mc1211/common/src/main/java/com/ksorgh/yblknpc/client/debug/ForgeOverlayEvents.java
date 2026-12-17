package com.ksorgh.yblknpc.client.debug;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.render.PathRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class ForgeOverlayEvents {
    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) { GeoAnimationHud.draw(event.getGuiGraphics()); NavigationHud.draw(event.getGuiGraphics()); }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event) { if (GeoAnimationHud.scroll(event.getScrollDeltaY())) event.setCanceled(true); }
    @SubscribeEvent public static void paths(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            PathRenderer.draw(event.getPoseStack(), event.getCamera().getPosition());
            DebugOverlayRenderer.onRenderLevel(event.getPoseStack(), event.getCamera().getPosition(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
    }
}
