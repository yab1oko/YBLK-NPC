package com.ksorgh.yblknpc.registry;

import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.inventory.NpcInventoryMenu;
import com.ksorgh.yblknpc.trade.NpcTradeMenu;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, YblkNpc.MODID);

    public static final RegistryObject<MenuType<NpcInventoryMenu>> NPC_INVENTORY =
            MENUS.register("npc_inventory", () -> IForgeMenuType.create(NpcInventoryMenu::fromNetwork));
    public static final RegistryObject<MenuType<NpcTradeMenu>> NPC_TRADE =
            MENUS.register("npc_trade", () -> IForgeMenuType.create(NpcTradeMenu::fromNetwork));

    private ModMenus() {
    }
}
