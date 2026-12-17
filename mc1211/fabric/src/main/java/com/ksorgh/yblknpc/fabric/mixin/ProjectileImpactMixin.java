package com.ksorgh.yblknpc.fabric.mixin;

import com.ksorgh.yblknpc.faction.AssignedObjects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
abstract class ProjectileImpactMixin {
    @Inject(method = "onHit", at = @At("HEAD"))
    private void trackImpact(HitResult result, CallbackInfo ci) {
        if (result instanceof EntityHitResult hit && ((Projectile)(Object)this).getOwner() instanceof LivingEntity owner)
            AssignedObjects.hit(hit.getEntity(), owner);
    }
}
