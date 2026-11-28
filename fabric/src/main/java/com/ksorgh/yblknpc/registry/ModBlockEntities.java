package com.ksorgh.yblknpc.registry;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.spawn.*;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

public final class ModBlockEntities {
    public static final NpcSpawnerBlock BLOCK = new NpcSpawnerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE)
            .strength(-1,3600000).noLootTable().sound(SoundType.METAL));
    private static final BlockEntityType<NpcSpawnerBlockEntity> TYPE = net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(NpcSpawnerBlockEntity::new,BLOCK).build();
    public static final java.util.function.Supplier<BlockEntityType<NpcSpawnerBlockEntity>> NPC_SPAWNER = () -> TYPE;

    public static void init() {
        var id = YblkNpc.id("npc_spawner");
        Registry.register(BuiltInRegistries.BLOCK,id,BLOCK);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id,TYPE);
        var item = Registry.register(BuiltInRegistries.ITEM,id,new net.minecraft.world.item.BlockItem(BLOCK,new net.minecraft.world.item.Item.Properties()));
        net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.modifyEntriesEvent(net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(item));
    }
}
