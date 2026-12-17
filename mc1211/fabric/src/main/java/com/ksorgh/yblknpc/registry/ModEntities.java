package com.ksorgh.yblknpc.registry;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.fabric.FabricNpcRegistry;
import net.minecraft.world.entity.EntityType;
import java.util.function.Supplier;

public final class ModEntities {
    public static final Supplier<EntityType<com.ksorgh.yblknpc.ai.combat.NpcMagicBolt>> MAGIC_BOLT = () -> FabricNpcRegistry.MAGIC_BOLT;
    public static final Supplier<EntityType<com.ksorgh.yblknpc.ai.combat.NpcHealingPotion>> HEALING_POTION = () -> FabricNpcRegistry.HEALING_POTION;
    public static final Supplier<EntityType<com.ksorgh.yblknpc.entity.CorpseEntity>> CORPSE = () -> FabricNpcRegistry.CORPSE;
    public static final Supplier<EntityType<NpcEntity>> NPC = () -> FabricNpcRegistry.NPC;
}
