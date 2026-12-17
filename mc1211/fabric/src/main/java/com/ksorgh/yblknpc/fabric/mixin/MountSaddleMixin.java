package com.ksorgh.yblknpc.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.world.entity.Entity.class)
abstract class MountSaddleMixin {
    @Inject(method="spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;",at=@At("HEAD"),cancellable=true)
    private void saddle(net.minecraft.world.item.ItemStack stack,float offset, CallbackInfoReturnable<net.minecraft.world.entity.item.ItemEntity> cir) {
        var entity=(net.minecraft.world.entity.Entity)(Object)this;
        if(entity instanceof net.minecraft.world.entity.LivingEntity living && living.isDeadOrDying() && stack.is(net.minecraft.world.item.Items.SADDLE) && entity.getTags().contains(com.ksorgh.yblknpc.entity.NpcExtras.MOUNT_TAG)) cir.setReturnValue(null);
    }
}
