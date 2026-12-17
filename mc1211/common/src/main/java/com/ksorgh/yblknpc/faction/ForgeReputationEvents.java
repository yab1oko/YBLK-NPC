package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeReputationEvents {
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0)
            ReputationBonuses.updateEffects(player);
    }
    @SubscribeEvent public static void effect(MobEffectEvent.Added event) {
        if (event.getEntity() instanceof ServerPlayer player) ReputationBonuses.effectAdded(player, event.getEffectInstance());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void defend(LivingIncomingDamageEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof Mob attacker)
            ReputationBonuses.defendPlayer(player, attacker);
    }
}
