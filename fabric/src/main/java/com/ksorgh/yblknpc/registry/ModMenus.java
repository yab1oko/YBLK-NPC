package com.ksorgh.yblknpc.registry;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.trade.NpcTradeMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;
import java.util.function.Supplier;

public final class ModMenus {
    private static final MenuType<NpcTradeMenu> TRADE = new ExtendedScreenHandlerType<>(NpcTradeMenu::fromNetwork);
    public static final Supplier<MenuType<NpcTradeMenu>> NPC_TRADE = () -> TRADE;

    private static final MenuType<com.ksorgh.yblknpc.inventory.NpcInventoryMenu> INVENTORY =
            new ExtendedScreenHandlerType<>(com.ksorgh.yblknpc.inventory.NpcInventoryMenu::fromNetwork);
    public static final Supplier<MenuType<com.ksorgh.yblknpc.inventory.NpcInventoryMenu>> NPC_INVENTORY = () -> INVENTORY;

    public static void register() {
        Registry.register(BuiltInRegistries.MENU, YblkNpc.id("npc_inventory"), INVENTORY);
        Registry.register(BuiltInRegistries.MENU, YblkNpc.id("npc_trade"), TRADE);
    }
}
