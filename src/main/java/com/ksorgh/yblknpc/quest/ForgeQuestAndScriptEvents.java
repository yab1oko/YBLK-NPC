package com.ksorgh.yblknpc.quest;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.script.ScriptEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeQuestAndScriptEvents {
    @SubscribeEvent public static void damage(LivingDamageEvent e) { if (ScriptEvents.cancelDamage(e.getEntity(),e.getSource(),e.getAmount())) e.setCanceled(true); }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void beforeDeath(LivingDeathEvent e) { if (ScriptEvents.cancelDeath(e.getEntity(),e.getSource())) e.setCanceled(true); }
    @SubscribeEvent(priority=EventPriority.LOW) public static void death(LivingDeathEvent e) { QuestService.onDeath(e.getEntity(),e.getSource()); }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e) { if (e.phase==TickEvent.Phase.END && e.player instanceof ServerPlayer p) QuestService.onPlayerTick(p); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) QuestService.sendLog(p); }
    @SubscribeEvent(priority=EventPriority.LOW) public static void external(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) ExternalJournal.refresh(p); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { QuestRewardChoices.logout(e.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { QuestRewardChoices.stopped(); }
}
