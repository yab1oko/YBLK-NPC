package com.ksorgh.yblknpc.quest;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.script.ScriptEvents;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeQuestAndScriptEvents {
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent e) { if (ScriptEvents.cancelDamage(e.getEntity(),e.getSource(),e.getAmount())) e.setCanceled(true); }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void beforeDeath(LivingDeathEvent e) { if (ScriptEvents.cancelDeath(e.getEntity(),e.getSource())) e.setCanceled(true); }
    @SubscribeEvent(priority=EventPriority.LOW) public static void death(LivingDeathEvent e) { QuestService.onDeath(e.getEntity(),e.getSource()); }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) { if (e.getEntity() instanceof ServerPlayer p) QuestService.onPlayerTick(p); }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) QuestService.sendLog(p); }
    @SubscribeEvent(priority=EventPriority.LOW) public static void external(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) ExternalJournal.refresh(p); }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { QuestRewardChoices.logout(e.getEntity().getUUID()); }
    @SubscribeEvent public static void stop(ServerStoppedEvent e) { QuestRewardChoices.stopped(); }
}
