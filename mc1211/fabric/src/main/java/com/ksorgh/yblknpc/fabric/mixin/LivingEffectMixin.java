package com.ksorgh.yblknpc.fabric.mixin;

import com.ksorgh.yblknpc.faction.ReputationBonuses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEffectMixin {
    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("RETURN"))
    private void yblkNpcEffectChanged(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValue() && (Object)this instanceof ServerPlayer player) ReputationBonuses.effectAdded(player, effect);
    }
}
