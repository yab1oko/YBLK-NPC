package com.ksorgh.yblknpc.platform;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.MenuProvider;
import java.util.function.Consumer;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

public final class MenuPlatform {
    private MenuPlatform() {}

    public static void open(ServerPlayer player, MenuProvider provider, Consumer<FriendlyByteBuf> writer) {
        player.openMenu(new ExtendedScreenHandlerFactory<byte[]>() {
            @Override public Component getDisplayName() { return provider.getDisplayName(); }
            @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player opener) {
                return provider.createMenu(id, inventory, opener);
            }
            @Override public byte[] getScreenOpeningData(ServerPlayer opener) {
                var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),opener.registryAccess());
                try {
                    writer.accept(buffer);
                    byte[] data = new byte[buffer.readableBytes()];
                    buffer.readBytes(data);
                    return data;
                } finally { buffer.release(); }
            }
        });
    }
}
