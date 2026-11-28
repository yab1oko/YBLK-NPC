package com.ksorgh.yblknpc.fabric.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public final class HudScrollMixin {
    @Inject(method="onScroll", at=@At("HEAD"), cancellable=true)
    private void scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (com.ksorgh.yblknpc.client.debug.GeoAnimationHud.scroll(vertical)) ci.cancel();
    }
}
