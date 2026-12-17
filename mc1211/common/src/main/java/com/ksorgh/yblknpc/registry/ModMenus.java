package com.ksorgh.yblknpc.registry;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import java.util.function.Supplier;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.inventory.NpcInventoryMenu;
import com.ksorgh.yblknpc.trade.NpcTradeMenu;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, YblkNpc.MODID);

    public static final Supplier<MenuType<NpcInventoryMenu>> NPC_INVENTORY =
            MENUS.register("npc_inventory", () -> IMenuTypeExtension.create(NpcInventoryMenu::fromNetwork));
    public static final Supplier<MenuType<NpcTradeMenu>> NPC_TRADE =
            MENUS.register("npc_trade", () -> IMenuTypeExtension.create(NpcTradeMenu::fromNetwork));

    private ModMenus() {
    }
}
