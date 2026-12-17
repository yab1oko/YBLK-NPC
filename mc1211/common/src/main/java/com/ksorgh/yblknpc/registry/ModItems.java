package com.ksorgh.yblknpc.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import java.util.function.Supplier;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.item.ClonerItem;
import com.ksorgh.yblknpc.item.CoinItem;
import com.ksorgh.yblknpc.item.NpcDebugWandItem;
import com.ksorgh.yblknpc.item.NpcWandItem;
import com.ksorgh.yblknpc.item.PathToolItem;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, YblkNpc.MODID);

    public static final Supplier<NpcWandItem> NPC_WAND = ITEMS.register("npc_wand",
            () -> new NpcWandItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final Supplier<PathToolItem> PATH_TOOL = ITEMS.register("path_tool",
            () -> new PathToolItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Supplier<ClonerItem> CLONER = ITEMS.register("cloner",
            () -> new ClonerItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final Supplier<NpcDebugWandItem> DEBUG_WAND = ITEMS.register("npc_debug_wand",
            () -> new NpcDebugWandItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final Supplier<CoinItem> COIN = ITEMS.register("coin", () -> new CoinItem(new Item.Properties()));
    public static final Supplier<BlockItem> NPC_SPAWNER = ITEMS.register("npc_spawner",
            () -> new BlockItem(ModBlocks.NPC_SPAWNER.get(), new Item.Properties().rarity(Rarity.EPIC)));

    public static final Supplier<Item> QUEST_NOTE=ITEMS.register("quest_note",com.ksorgh.yblknpc.role.QuestNoteItem::new);
    public static final Supplier<BlockItem> BOARD=ITEMS.register("notice_board",
            ()->new BlockItem(ModBlocks.BOARD.get(),new Item.Properties()));
    public static final Supplier<BlockItem> MARKER=ITEMS.register("route_marker",
            ()->new BlockItem(ModBlocks.MARKER.get(),new Item.Properties()));

    private ModItems() {
    }
}
