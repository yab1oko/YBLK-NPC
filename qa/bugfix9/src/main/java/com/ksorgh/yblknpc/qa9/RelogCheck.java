package com.ksorgh.yblknpc.qa9;

import com.ksorgh.yblknpc.client.debug.GeoAnimationHud;
import com.ksorgh.yblknpc.client.model.SourceModels;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.compat.geckolib.GeckoAnimationDiagnostics;
import com.ksorgh.yblknpc.data.ModelAnimationData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** Second JVM launch in the previously saved SP world: disk persistence, then the real targeted wand HUD. */
@Mod.EventBusSubscriber(modid="npcqa9",value=Dist.CLIENT)
public final class RelogCheck {
    private static boolean positioned,checked,enabled,done;
    private static int ticks,draws;
    @SubscribeEvent public static void serverTick(TickEvent.ServerTickEvent event){
        if(!Boolean.getBoolean("yblk.qa9.relog")||positioned||event.phase!=TickEvent.Phase.END)return;
        var server=event.getServer();if(server.getPlayerCount()==0)return;
        var player=server.getPlayerList().getPlayers().get(0);
        for(var npc:player.serverLevel().getEntitiesOfClass(NpcEntity.class,player.getBoundingBox().inflate(90))){
            if(!npc.getName().getString().equals("QA9/dwarven_sphere/complete"))continue;
            String override=npc.appearance().animations.mappings.get(ModelAnimationData.State.ATTACK);
            if(!"attack_bow".equals(override)||!npc.appearance().animations.overrides.contains(ModelAnimationData.State.ATTACK))throw new AssertionError("Lost disk override");
            npc.setTarget(null);var combat=npc.combat().copy();combat.enabled=false;npc.setCombat(combat);npc.setImmovable(true);
            for(var target:player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class,npc.getBoundingBox().inflate(7)))target.discard();
            player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(ModItems.DEBUG_WAND.get()));
            player.teleportTo(player.serverLevel(),npc.getX(),npc.getY(),npc.getZ()-3,0,6);
            PlaybackScene.line("relog.txt","PASS server loaded the saved NPC and exact attack_bow override "+npc.getUUID());
            positioned=true;return;
        }
    }
    @SubscribeEvent public static void clientTick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("yblk.qa9.relog")||done||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();mc.options.pauseOnLostFocus=false;
        try{
            ticks++;if(ticks>1500)throw new AssertionError("Couldn't see the saved Sphere under the crosshair");
            if(mc.player==null||mc.level==null){
                if(ticks%20==0&&(mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen||mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen))
                    mc.screen.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).filter(b->b.getMessage().getString().toLowerCase(Locale.ROOT).matches(".*(proceed|continue|продолжить|загрузить).*")).findFirst().ifPresent(net.minecraft.client.gui.components.Button::onPress);
                return;
            }
            if(!checked){
                if(GeoAnimationHud.enabled)throw new AssertionError("HUD is on by default");checked=true;PlaybackScene.line("relog.txt","PASS HUD off in fresh client JVM");
            }
            if(!(mc.hitResult instanceof EntityHitResult h)||!(h.getEntity() instanceof NpcEntity npc)||!npc.getName().getString().contains("dwarven_sphere"))return;
            if(!"attack_bow".equals(npc.appearance().animations.mappings.get(ModelAnimationData.State.ATTACK)))throw new AssertionError("remote disk override mismatch");
            if(!enabled){GeoAnimationHud.enabled=true;enabled=true;return;}
            if(!GeoAnimationHud.isWatching(npc)||++draws<15)return;
            var visible=GeoAnimationHud.class.getDeclaredField("shownId");visible.setAccessible(true);
            if(visible.getInt(null)!=npc.getId())throw new AssertionError("HUD not actually drawn for Sphere");
            var source=SourceModels.get(npc,npc.appearance());String details=String.join("\n",GeckoAnimationDiagnostics.describe(npc,source).stream().map(Component::getString).toList());
            for(String required:List.of("dwarven_sphere","move_forward","attack_bow","attacking","sphere_mode_idle"))if(!details.contains(required))throw new AssertionError("absent HUD field "+required);
            PlaybackScene.line("relog.txt","PASS tracked client received disk override and actually drew HUD for Sphere\n"+details);
            Screenshot.grab(mc.gameDirectory,"bugfix9-sphere-debug.png",mc.getMainRenderTarget(),msg->{});
            PlaybackScene.line("relog.txt","ALL CHECKS PASSED");done=true;mc.stop();
        }catch(Throwable failure){failure.printStackTrace();PlaybackScene.line("relog.txt","FAIL "+failure);done=true;mc.stop();}
    }
}
