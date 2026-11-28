package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ForgeReputationEvents {
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player && player.tickCount % 20 == 0)
            ReputationBonuses.updateEffects(player);
    }
    @SubscribeEvent public static void effect(MobEffectEvent.Added event) {
        if (event.getEntity() instanceof ServerPlayer player) ReputationBonuses.effectAdded(player, event.getEffectInstance());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void defend(LivingDamageEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer player && event.getSource().getEntity() instanceof Mob attacker)
            ReputationBonuses.defendPlayer(player, attacker);
    }
}
