package com.ksorgh.yblknpc.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.item.ClonerItem;
import com.ksorgh.yblknpc.item.CoinItem;
import com.ksorgh.yblknpc.item.NpcDebugWandItem;
import com.ksorgh.yblknpc.item.NpcWandItem;
import com.ksorgh.yblknpc.item.PathToolItem;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, YblkNpc.MODID);

    public static final RegistryObject<NpcWandItem> NPC_WAND = ITEMS.register("npc_wand",
            () -> new NpcWandItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<PathToolItem> PATH_TOOL = ITEMS.register("path_tool",
            () -> new PathToolItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<ClonerItem> CLONER = ITEMS.register("cloner",
            () -> new ClonerItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<NpcDebugWandItem> DEBUG_WAND = ITEMS.register("npc_debug_wand",
            () -> new NpcDebugWandItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<CoinItem> COIN = ITEMS.register("coin", () -> new CoinItem(new Item.Properties()));
    public static final RegistryObject<BlockItem> NPC_SPAWNER = ITEMS.register("npc_spawner",
            () -> new BlockItem(ModBlocks.NPC_SPAWNER.get(), new Item.Properties().rarity(Rarity.EPIC)));

    private ModItems() {
    }
}
