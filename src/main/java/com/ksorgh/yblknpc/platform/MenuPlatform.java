package com.ksorgh.yblknpc.platform;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.MenuProvider;
import java.util.function.Consumer;

public final class MenuPlatform {
    private MenuPlatform() {}

    public static void open(ServerPlayer player, MenuProvider provider, Consumer<FriendlyByteBuf> writer) {
        net.minecraftforge.network.NetworkHooks.openScreen(player, provider, writer);
    }
}
