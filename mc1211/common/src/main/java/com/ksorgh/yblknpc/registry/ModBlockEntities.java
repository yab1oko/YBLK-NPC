package com.ksorgh.yblknpc.registry;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import java.util.function.Supplier;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.spawn.NpcSpawnerBlockEntity;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, YblkNpc.MODID);

    // The data fixer type is unused for mod block entities, hence null.
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<NpcSpawnerBlockEntity>> NPC_SPAWNER = BLOCK_ENTITIES.register("npc_spawner",
            () -> BlockEntityType.Builder.of(NpcSpawnerBlockEntity::new, ModBlocks.NPC_SPAWNER.get()).build(null));

    private ModBlockEntities() {
    }
}
