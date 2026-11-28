package com.ksorgh.yblknpc.fabric.mixin;

import com.ksorgh.yblknpc.faction.ReputationBonuses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CombatTracker.class)
abstract class CombatTrackerMixin {
    @Shadow @Final private LivingEntity mob;
    @Inject(method = "recordDamage", at = @At("TAIL"))
    private void yblkNpcDefendPlayer(DamageSource source, float amount, CallbackInfo ci) {
        com.ksorgh.yblknpc.entity.NpcPersonality.damage(mob,source,amount);
        if (amount > 0 && mob instanceof ServerPlayer player && source.getEntity() instanceof Mob attacker)
            ReputationBonuses.defendPlayer(player, attacker);
    }
}
