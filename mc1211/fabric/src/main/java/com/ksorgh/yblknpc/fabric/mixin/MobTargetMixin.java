package com.ksorgh.yblknpc.fabric.mixin;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.fabric.FabricFactions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class MobTargetMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void yblkNpcProtectAlly(LivingEntity target, CallbackInfo ci) {
        if (target != null && com.ksorgh.yblknpc.entity.NpcBoss.encounterAlly((Mob)(Object)this,target)) ci.cancel();
        if (target instanceof NpcEntity npc && FabricFactions.protect((Mob)(Object)this, npc)) ci.cancel();
    }
}
