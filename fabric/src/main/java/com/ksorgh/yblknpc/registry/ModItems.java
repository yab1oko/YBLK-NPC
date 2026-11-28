package com.ksorgh.yblknpc.registry;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.item.CoinItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import java.util.function.Supplier;

public final class ModItems {
    public static final Supplier<com.ksorgh.yblknpc.item.NpcWandItem> NPC_WAND = register("npc_wand",
            new com.ksorgh.yblknpc.item.NpcWandItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final Supplier<com.ksorgh.yblknpc.item.PathToolItem> PATH_TOOL = register("path_tool",
            new com.ksorgh.yblknpc.item.PathToolItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<CoinItem> COIN = register("coin", new CoinItem(new Item.Properties()));
    public static final Supplier<com.ksorgh.yblknpc.item.ClonerItem> CLONER = register("cloner",
            new com.ksorgh.yblknpc.item.ClonerItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final Supplier<com.ksorgh.yblknpc.item.NpcDebugWandItem> DEBUG_WAND = register("npc_debug_wand",
            new com.ksorgh.yblknpc.item.NpcDebugWandItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    private static <T extends Item> Supplier<T> register(String id, T item) {
        Registry.register(BuiltInRegistries.ITEM, YblkNpc.id(id), item);
        return () -> item;
    }
    public static void initialize() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, YblkNpc.id("main"),
                net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup.builder()
                        .title(net.minecraft.network.chat.Component.translatable("itemGroup.yblk_npc"))
                        .icon(() -> NPC_WAND.get().getDefaultInstance())
                        .displayItems((parameters, output) -> {
                            output.accept(NPC_WAND.get());
                            output.accept(PATH_TOOL.get());
                            output.accept(CLONER.get());
                            output.accept(DEBUG_WAND.get());
                            output.accept(COIN.get());
                            output.accept(ModBlockEntities.BLOCK);
                        }).build());
    }
}
