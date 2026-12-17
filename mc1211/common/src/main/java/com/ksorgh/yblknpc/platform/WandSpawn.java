package com.ksorgh.yblknpc.platform;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MobSpawnType;

public final class WandSpawn {
    private WandSpawn() {}
    public static void finalize(NpcEntity npc, ServerLevel level, BlockPos pos) {
        net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(npc,level,level.getCurrentDifficultyAt(pos),MobSpawnType.SPAWN_EGG,null);
    }
}
