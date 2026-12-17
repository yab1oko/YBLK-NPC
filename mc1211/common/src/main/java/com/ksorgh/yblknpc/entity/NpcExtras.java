package com.ksorgh.yblknpc.entity;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.Placeholders;
import com.ksorgh.yblknpc.data.ExtrasData;


/**
 * Random lines, ambient particles and the mount of an NPC. A mount is marked with an entity tag and its rider's UUID;
 * it never drops the saddle or anything of the NPC, drops its own loot only if the NPC allows it, and disappears
 * when it is left without its rider.
 */
public final class NpcExtras {
    private static final String RIDER_KEY = "yblk_npc:rider";
    private static final String LOOT_KEY = "yblk_npc:mount_loot";
    private static final String ORPHAN_KEY = "yblk_npc:orphan";
    /** Entity tag of every mount an NPC spawned (cheap to test on all living entities). */
    public static final String MOUNT_TAG = "yblk_npc_mount";
    /** Seconds before a lost mount is replaced. */
    private static final int MOUNT_RESPAWN = 60;
    /** Seconds a mount without its rider stays before it is removed. */
    private static final int ORPHAN_SECONDS = 30;
    /** An NPC that lost its seat gets back on its own mount within this distance. */
    private static final double REMOUNT_RANGE = 12.0;

    /** Per-NPC timers, not saved. */
    public static final class Runtime {
        int chatCooldown = -1;
        int mountCooldown;
    }

    private NpcExtras() {
    }

    /** Called once a second on the server. */
    public static void tick(NpcEntity npc, Runtime runtime) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        ExtrasData extras = npc.extras();
        if (!extras.chatLines.isEmpty() && npc.getTarget() == null) {
            if (runtime.chatCooldown < 0) {
                runtime.chatCooldown = nextChat(npc, extras);
            } else if (--runtime.chatCooldown <= 0) {
                Player nearest = level.getNearestPlayer(npc, extras.chatRange);
                if (nearest instanceof ServerPlayer player && !player.isSpectator()) {
                    String line = extras.chatLines.get(npc.getRandom().nextInt(extras.chatLines.size()));
                    NpcSpeech.say(npc, Component.literal(Placeholders.apply(line, ActionContext.of(npc, player))));
                }
                runtime.chatCooldown = nextChat(npc, extras);
            }
        }
        if (!extras.particle.isEmpty()) {
            ResourceLocation id = ResourceLocation.tryParse(extras.particle);
            ParticleType<?> type = id != null ? BuiltInRegistries.PARTICLE_TYPE.getOptional(id).orElse(null) : null;
            if (type instanceof SimpleParticleType simple) {
                level.sendParticles(simple, npc.getX(), npc.getY() + npc.getBbHeight() * 0.6, npc.getZ(), extras.particleRate,
                        npc.getBbWidth() * 0.6, npc.getBbHeight() * 0.3, npc.getBbWidth() * 0.6, 0.01);
            }
        }
        if (npc.isPassenger()) {
            updateMount(npc);
        } else if (extras.mounted && !npc.behavior().aiDisabled && !remount(npc, level)) {
            if (runtime.mountCooldown > 0) {
                runtime.mountCooldown--;
            } else {
                spawnMount(npc, level, extras);
                runtime.mountCooldown = MOUNT_RESPAWN;
            }
        }
    }

    private static int nextChat(NpcEntity npc, ExtrasData extras) {
        int base = extras.chatInterval;
        return Math.max(2, base / 2 + npc.getRandom().nextInt(base + 1));
    }

    private static void spawnMount(NpcEntity npc, ServerLevel level, ExtrasData extras) {
        ResourceLocation id = ResourceLocation.tryParse(extras.mountType);
        EntityType<?> type = id != null ? BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null) : null;
        Entity entity = type != null ? type.create(level) : null;
        if (!(entity instanceof Mob mount) || entity instanceof NpcEntity) {
            if (entity != null) {
                entity.discard();
            }
            return;
        }
        mount.moveTo(npc.getX(), npc.getY(), npc.getZ(), npc.getYRot(), 0.0F);
        mount.setPersistenceRequired();
        // Nothing worn by the mount ever drops (some mobs roll equipment of their own).
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mount.setDropChance(slot, 0.0F);
        }
        if (mount instanceof AbstractHorse horse) {
            horse.setTamed(true);
        }
        if (mount instanceof Saddleable saddleable && saddleable.isSaddleable()) {
            saddleable.equipSaddle(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SADDLE),null);
        }
        mount.addTag(MOUNT_TAG);
        com.ksorgh.yblknpc.platform.EntityTags.get(mount).putUUID(RIDER_KEY, npc.getUUID());
        com.ksorgh.yblknpc.platform.EntityTags.get(mount).putBoolean(LOOT_KEY, extras.mountLoot);
        if (level.addFreshEntity(mount) && !npc.startRiding(mount, true)) {
            mount.discard();
        }
    }

    /** Gets back on its own mount nearby (it fell off or was dismounted); true if it rides again. */
    private static boolean remount(NpcEntity npc, ServerLevel level) {
        AABB area = npc.getBoundingBox().inflate(REMOUNT_RANGE);
        for (Mob mount : level.getEntitiesOfClass(Mob.class, area, entity -> entity.getTags().contains(MOUNT_TAG) && isOwnMount(npc, entity))) {
            if (!mount.isVehicle() && npc.startRiding(mount, true)) {
                com.ksorgh.yblknpc.platform.EntityTags.get(mount).remove(ORPHAN_KEY);
                return true;
            }
        }
        return false;
    }

    /** Keeps the "mount drops loot" setting (and the tag, for mounts of older versions) on the mount being ridden. */
    public static void updateMount(NpcEntity npc) {
        Entity vehicle = npc.getVehicle();
        if (isOwnMount(npc, vehicle)) {
            vehicle.addTag(MOUNT_TAG);
            com.ksorgh.yblknpc.platform.EntityTags.get(vehicle).putBoolean(LOOT_KEY, npc.extras().mountLoot);
        }
    }

    /** Mounts saved under the earlier mod id get the current tag and keys. */
    private static String legacyKey(String key) { return key.replace(YblkNpc.MODID,String.join("","npc","studio")); }

    private static void migrate(Entity mount) {
        String oldTag = legacyKey(MOUNT_TAG);
        if (!mount.getTags().contains(oldTag)) {
            return;
        }
        mount.removeTag(oldTag);
        mount.addTag(MOUNT_TAG);
        CompoundTag data = com.ksorgh.yblknpc.platform.EntityTags.get(mount);
        for (String key : new String[]{RIDER_KEY, LOOT_KEY, ORPHAN_KEY}) {
            String old = legacyKey(key);
            if (data.contains(old)) {
                data.put(key, data.get(old));
                data.remove(old);
            }
        }
    }

    /** Whether the vehicle is the mount this NPC spawned for itself. */
    public static boolean isOwnMount(NpcEntity npc, @Nullable Entity vehicle) {
        if (vehicle != null) {
            migrate(vehicle);
        }
        return vehicle != null && com.ksorgh.yblknpc.platform.EntityTags.get(vehicle).hasUUID(RIDER_KEY)
                && com.ksorgh.yblknpc.platform.EntityTags.get(vehicle).getUUID(RIDER_KEY).equals(npc.getUUID());
    }

    /** Leaves and removes its own mount (mount turned off, or the NPC died or was deleted). */
    public static void removeOwnMount(NpcEntity npc) {
        Entity vehicle = npc.getVehicle();
        if (isOwnMount(npc, vehicle)) {
            npc.stopRiding();
            vehicle.discard();
        }
    }

    /** A mount left without its rider is removed after a while, without drops. */
    public static void onLivingTick(LivingEntity entity) {
        if (entity.tickCount % 20 != 0 || entity.level().isClientSide) {
            return;
        }
        migrate(entity);
        if (!entity.getTags().contains(MOUNT_TAG)) {
            return;
        }
        CompoundTag data = com.ksorgh.yblknpc.platform.EntityTags.get(entity);
        if (entity.isVehicle()) {
            data.remove(ORPHAN_KEY);
            return;
        }
        int seconds = data.getInt(ORPHAN_KEY) + 1;
        if (seconds >= ORPHAN_SECONDS) {
            entity.discard();
        } else {
            data.putInt(ORPHAN_KEY, seconds);
        }
    }

    /** A mount drops its own loot only if its NPC allows it, and never the saddle the NPC put on it. */
    public static boolean denyLoot(LivingEntity entity) {
        return entity.getTags().contains(MOUNT_TAG) && !com.ksorgh.yblknpc.platform.EntityTags.get(entity).getBoolean(LOOT_KEY);
    }

    /**
     * Mob.getNavigation already drives the controlled mount. Its rider also directs its gaze in combat.
     */
    public static void driveMount(NpcEntity npc) {
        if (!(npc.getVehicle() instanceof Mob mount) || mount.getControllingPassenger() != npc || npc.tickCount % 5 != 0) {
            return;
        }
        if (npc.getTarget() != null) {
            mount.getLookControl().setLookAt(npc.getTarget(), 30.0F, 30.0F);
        }
    }
}
