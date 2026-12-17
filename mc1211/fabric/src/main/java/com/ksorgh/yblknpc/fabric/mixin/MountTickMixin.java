package com.ksorgh.yblknpc.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.world.entity.LivingEntity.class)
abstract class MountTickMixin {
    @Inject(method="tick",at=@At("TAIL"))
    private void owner(CallbackInfo ci) { com.ksorgh.yblknpc.entity.NpcExtras.onLivingTick((net.minecraft.world.entity.LivingEntity)(Object)this); }
    @Inject(method="dropAllDeathLoot",at=@At("HEAD"),cancellable=true)
    private void loot(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, CallbackInfo ci) {
        if (com.ksorgh.yblknpc.entity.NpcExtras.denyLoot((net.minecraft.world.entity.LivingEntity)(Object)this)) ci.cancel();
    }
}
