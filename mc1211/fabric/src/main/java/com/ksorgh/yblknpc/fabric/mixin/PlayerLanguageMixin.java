package com.ksorgh.yblknpc.fabric.mixin;

import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class PlayerLanguageMixin {
    @Inject(method="updateOptions",at=@At("TAIL"))
    private void settings(ClientInformation packet, CallbackInfo ci) {
        com.ksorgh.yblknpc.platform.PlayerLanguage.update((ServerPlayer)(Object)this,packet.language());
    }
}
