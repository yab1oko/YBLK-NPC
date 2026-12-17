package com.ksorgh.yblknpc.registry;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.trade.NpcTradeMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;
import java.util.function.Supplier;

public final class ModMenus {
    private static <T extends net.minecraft.world.inventory.AbstractContainerMenu> MenuType<T> extended(
            ExtendedScreenHandlerType.ExtendedFactory<T,net.minecraft.network.FriendlyByteBuf> factory) {
        return new ExtendedScreenHandlerType<>((id,inventory,data)->{
            var input = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(data),inventory.player.registryAccess());
            try { return factory.create(id,inventory,input); } finally { input.release(); }
        },net.minecraft.network.codec.ByteBufCodecs.byteArray(1048576));
    }
    private static final MenuType<NpcTradeMenu> TRADE = extended(NpcTradeMenu::fromNetwork);
    public static final Supplier<MenuType<NpcTradeMenu>> NPC_TRADE = () -> TRADE;

    private static final MenuType<com.ksorgh.yblknpc.inventory.NpcInventoryMenu> INVENTORY =
            extended(com.ksorgh.yblknpc.inventory.NpcInventoryMenu::fromNetwork);
    public static final Supplier<MenuType<com.ksorgh.yblknpc.inventory.NpcInventoryMenu>> NPC_INVENTORY = () -> INVENTORY;

    public static void register() {
        Registry.register(BuiltInRegistries.MENU, YblkNpc.id("npc_inventory"), INVENTORY);
        Registry.register(BuiltInRegistries.MENU, YblkNpc.id("npc_trade"), TRADE);
    }
}
