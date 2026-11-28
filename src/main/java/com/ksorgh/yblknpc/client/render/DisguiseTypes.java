package com.ksorgh.yblknpc.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Every registered entity type, from any mod, that is a living entity and therefore usable as a disguise. */
public final class DisguiseTypes {
    private static List<EntityType<?>> cached;

    private DisguiseTypes() {
    }

    public static List<EntityType<?>> all() {
        Minecraft minecraft = Minecraft.getInstance();
        if (cached == null && minecraft.level != null) {
            List<EntityType<?>> list = new ArrayList<>();
            for (EntityType<?> type : ForgeRegistries.ENTITY_TYPES) {
                if (!DisguiseRenderer.isUsable(type)) {
                    continue;
                }
                // The registry does not say which types are living, so each is created once to find out.
                try {
                    Entity entity = type.create(minecraft.level);
                    if (entity instanceof LivingEntity) {
                        list.add(type);
                    }
                } catch (Exception | LinkageError e) {
                    DisguiseRenderer.markBroken(type);
                }
            }
            list.sort(Comparator.comparing(type -> type.getDescription().getString()));
            cached = List.copyOf(list);
        }
        return cached != null ? cached : List.of();
    }

    public static ItemStack icon(EntityType<?> type) {
        // Covers both mod eggs and vanilla ones.
        SpawnEggItem egg = ForgeSpawnEggItem.fromEntityType(type);
        return egg != null ? new ItemStack(egg) : ItemStack.EMPTY;
    }
}
