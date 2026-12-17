package com.ksorgh.yblknpc.mixin;

import com.ksorgh.yblknpc.client.render.ActorMotion;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerMotionMixin {
    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, remap = false, at = @At("HEAD"))
    private void yblkReset(LivingEntity entity, float a, float b, float age, float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof Player) ActorMotion.reset((PlayerModel<?>)(Object)this);
    }

    @Inject(method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", "m_6973_(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"}, remap = false, at = @At("TAIL"))
    private void yblkAnimate(LivingEntity entity, float a, float b, float age, float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof Player) ActorMotion.apply((PlayerModel<?>)(Object)this, entity, age - entity.tickCount);
    }
}
