package com.ksorgh.yblknpc.registry;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.spawn.NpcSpawnerBlock;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, YblkNpc.MODID);

    public static final RegistryObject<NpcSpawnerBlock> NPC_SPAWNER = BLOCKS.register("npc_spawner",
            () -> new NpcSpawnerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1.0F, 3600000.0F)
                    .noLootTable().sound(SoundType.METAL)));

    public static final RegistryObject<Block> BOARD=BLOCKS.register("notice_board",()->new com.ksorgh.yblknpc.role.NoticeBoardBlock());
    public static final RegistryObject<Block> MARKER=BLOCKS.register("route_marker",()->new com.ksorgh.yblknpc.role.PortBlock());

    private ModBlocks() {
    }
}
