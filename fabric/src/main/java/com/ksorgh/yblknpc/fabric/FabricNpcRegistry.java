package com.ksorgh.yblknpc.fabric;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class FabricNpcRegistry {
    public static final EntityType<NpcEntity> NPC = Registry.register(BuiltInRegistries.ENTITY_TYPE,
            YblkNpc.id("npc"), net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder.<NpcEntity>create(MobCategory.MISC,NpcEntity::new)
                    .dimensions(net.minecraft.world.entity.EntityDimensions.scalable(.6F,1.8F)).trackRangeChunks(10).build());

    public static final EntityType<com.ksorgh.yblknpc.ai.combat.NpcMagicBolt> MAGIC_BOLT = Registry.register(BuiltInRegistries.ENTITY_TYPE,YblkNpc.id("magic_bolt"),
            net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder.<com.ksorgh.yblknpc.ai.combat.NpcMagicBolt>create(MobCategory.MISC,com.ksorgh.yblknpc.ai.combat.NpcMagicBolt::new)
                    .dimensions(net.minecraft.world.entity.EntityDimensions.fixed(.25F,.25F)).trackRangeChunks(4).trackedUpdateRate(10).build());

    public static final EntityType<com.ksorgh.yblknpc.ai.combat.NpcHealingPotion> HEALING_POTION = Registry.register(BuiltInRegistries.ENTITY_TYPE,YblkNpc.id("healing_potion"),
            net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder.<com.ksorgh.yblknpc.ai.combat.NpcHealingPotion>create(MobCategory.MISC,com.ksorgh.yblknpc.ai.combat.NpcHealingPotion::new)
                    .dimensions(net.minecraft.world.entity.EntityDimensions.fixed(.25F,.25F)).trackRangeChunks(4).trackedUpdateRate(10).build());

    public static final EntityType<com.ksorgh.yblknpc.entity.CorpseEntity> CORPSE = Registry.register(BuiltInRegistries.ENTITY_TYPE,YblkNpc.id("corpse"),
            net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder.<com.ksorgh.yblknpc.entity.CorpseEntity>create(MobCategory.MISC,com.ksorgh.yblknpc.entity.CorpseEntity::new)
                    .dimensions(net.minecraft.world.entity.EntityDimensions.fixed(1.4F,.5F)).trackRangeChunks(8).build());

    public static void register() {
        FabricDefaultAttributeRegistry.register(NPC, NpcEntity.createAttributes());
    }
}
