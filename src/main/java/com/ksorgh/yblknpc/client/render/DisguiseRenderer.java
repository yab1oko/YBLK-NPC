package com.ksorgh.yblknpc.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.client.skin.NpcSkins;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.api.MobMovesets;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * "Disguise" rendering: each disguised NPC owns a client-only copy of the chosen entity type that is never added
 * to the world. Every frame the copy takes over the NPC's position, rotations, animation state and equipment
 * and is drawn by that type's original renderer, including GeoModel, textures, bones and renderer layers.
 * Custom server AI states need an explicit MobMovesets adapter; GeckoLib does not define a universal combat API.
 */
public final class DisguiseRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<NpcEntity, Disguise> DISGUISES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();

    private static final class Disguise {
        final EntityType<?> type;
        final String nbt;
        final LivingEntity entity;
        int lastTick = Integer.MIN_VALUE;
        int attackSerial;
        Boolean geo;

        Disguise(EntityType<?> type, String nbt, LivingEntity entity) {
            this.type = type;
            this.nbt = nbt;
            this.entity = entity;
        }
    }

    private DisguiseRenderer() {
    }

    /** Renders the NPC as its disguise; false means the caller should fall back to the player model. */
    public static boolean render(NpcEntity npc, AppearanceData appearance, float entityYaw, float partialTick, PoseStack poseStack,
                          MultiBufferSource buffers, int packedLight) {
        EntityType<?> type = appearance.disguiseType();
        if (type == null || BROKEN.contains(type)) {
            return false;
        }
        LivingEntity dummy = dummyFor(npc, type, appearance.entityNbt);
        if (dummy == null) {
            return false;
        }
        // A private pose stack keeps the caller's stack balanced even if a foreign renderer throws halfway.
        PoseStack local = new PoseStack();
        local.last().pose().set(poseStack.last().pose());
        local.last().normal().set(poseStack.last().normal());
        local.scale(appearance.scale, appearance.scale, appearance.scale);
        try {
            update(npc, DISGUISES.get(npc));
            if (CompatHooks.isLoaded(CompatHooks.GECKOLIB)) {
                var source = com.ksorgh.yblknpc.client.model.SourceModels.get(npc, appearance);
                com.ksorgh.yblknpc.compat.geckolib.GeckoModelBridge.prepare(npc, dummy, source, partialTick);
            }
            EntityRenderer<? super LivingEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy);
            // Reuse the actual GeoRenderer instead of copying its model or rebuilding controllers. This also
            // preserves private renderer customizations and every layer registered by the source mod.
            Disguise disguise = DISGUISES.get(npc);
            if (disguise.geo == null) {
                disguise.geo = CompatHooks.isLoaded(CompatHooks.GECKOLIB)
                        && (com.ksorgh.yblknpc.compat.geckolib.GeckoDisguiseBridge.isGeo(dummy)
                        || com.ksorgh.yblknpc.compat.geckolib.GeckoDisguiseClientBridge.isGeoRenderer(renderer));
                LOGGER.debug("NPC disguise {}: {} via {}", type, disguise.geo ? "original GeckoLib controllers" : "native mob animation",
                        renderer.getClass().getName());
            }
            MultiBufferSource target = buffers;
            ResourceLocation custom = NpcSkins.textureFor(appearance);
            if (custom != null) target = new TextureSwapBuffers(buffers, renderer.getTextureLocation(dummy), custom);
            Vec3 offset = renderer.getRenderOffset(dummy, partialTick);
            local.translate(offset.x, offset.y, offset.z);
            renderer.render(dummy, entityYaw, partialTick, local, target, packedLight);
            if (Boolean.TRUE.equals(disguise.geo)) {
                com.ksorgh.yblknpc.compat.geckolib.GeckoAnimationDiagnostics.afterRender(npc, dummy, renderer,
                        com.ksorgh.yblknpc.client.model.SourceModels.get(npc, appearance));
            }
            return true;
        } catch (RuntimeException e) {
            BROKEN.add(type);
            LOGGER.warn("Rendering an NPC disguised as {} failed; it will use the player model instead", type, e);
            return false;
        }
    }

    /** The disguise copy for UI previews and the like, created on demand. */
    @Nullable
    public static LivingEntity dummyFor(NpcEntity npc, EntityType<?> type, String nbt) {
        if (type == EntityType.PLAYER || type == ModEntities.NPC.get()) {
            return null;
        }
        Disguise current = DISGUISES.get(npc);
        if (current != null && current.type == type && current.nbt.equals(nbt) && current.entity.level() == npc.level()) {
            return current.entity;
        }
        Entity created;
        try {
            created = type.create(npc.level());
        } catch (RuntimeException e) {
            created = null;
        }
        if (!(created instanceof LivingEntity living)) {
            BROKEN.add(type);
            return null;
        }
        if (!nbt.isBlank()) {
            try {
                CompoundTag data = living.saveWithoutId(new CompoundTag());
                data.merge(TagParser.parseTag(nbt));
                living.load(data);
            } catch (Exception e) {
                LOGGER.debug("Ignoring invalid disguise NBT '{}'", nbt, e);
            }
        }
        if (living instanceof Mob mob) {
            // Logical clients never run server AI. NoAI=true also disables animation predicates in several mods.
            mob.setNoAi(false);
        }
        living.setSilent(true);
        if(CompatHooks.isLoaded(CompatHooks.GECKOLIB)&&com.ksorgh.yblknpc.compat.geckolib.GeckoDisguiseBridge.isGeo(living))
            com.ksorgh.yblknpc.compat.geckolib.GeckoProfileCapture.settle(living);
        DISGUISES.put(npc, new Disguise(type, nbt, living));
        return living;
    }

    /** Whether the type can be used as a disguise at all (it must be a living entity that can be created). */
    public static boolean isUsable(EntityType<?> type) {
        return !BROKEN.contains(type) && type != EntityType.PLAYER && type != ModEntities.NPC.get();
    }

    public static void markBroken(EntityType<?> type) {
        BROKEN.add(type);
    }

    public static void clear() {
        DISGUISES.clear();
        BROKEN.clear();
    }

    /** Called by the client tick even while an NPC is outside the camera frustum. Never runs on a server. */
    public static void tick(NpcEntity npc) {
        EntityType<?> type = npc.appearance().disguiseType();
        if (type == null) {
            DISGUISES.remove(npc);
            return;
        }
        if (BROKEN.contains(type)) return;
        try {
            if (dummyFor(npc, type, npc.appearance().entityNbt) != null) {
                update(npc, DISGUISES.get(npc));
                if(CompatHooks.isLoaded(CompatHooks.GECKOLIB))com.ksorgh.yblknpc.compat.geckolib.GeckoModelBridge.prepare(npc,DISGUISES.get(npc).entity,com.ksorgh.yblknpc.client.model.SourceModels.get(npc,npc.appearance()),0);
            }
        } catch (RuntimeException exception) {
            BROKEN.add(type);
            LOGGER.warn("Ticking NPC disguise {} failed; falling back to player model", type, exception);
        }
    }

    private static void update(NpcEntity npc, Disguise disguise) {
        if (disguise == null) return;
        LivingEntity dummy = disguise.entity;
        if (disguise.lastTick != npc.tickCount) {
            disguise.lastTick = npc.tickCount;
            // Source mob client logic advances visual counters. This untracked copy is client-only.
            copyState(npc, dummy);
            dummy.tick();
            copyState(npc, dummy);
            CompoundTag attack = npc.mobAttackState();
            if (!attack.isEmpty() && attack.getInt("Serial") != disguise.attackSerial) {
                disguise.attackSerial = attack.getInt("Serial");
                long elapsed = Math.max(0, npc.level().getGameTime() - attack.getLong("Start"));
                if (elapsed < attack.getInt("Duration") && npc.isAlive()) {
                    VanillaDisguiseAnimations.apply(npc, dummy, attack, true,
                            CompatHooks.isLoaded(CompatHooks.GECKOLIB) && com.ksorgh.yblknpc.compat.geckolib.GeckoDisguiseBridge.isGeo(dummy));
                }
            }
        }
        copyState(npc, dummy);
        VanillaDisguiseAnimations.apply(npc, dummy, npc.mobAttackState(), false,
                CompatHooks.isLoaded(CompatHooks.GECKOLIB) && com.ksorgh.yblknpc.compat.geckolib.GeckoDisguiseBridge.isGeo(dummy));
        MobMovesets.Adapter adapter = MobMovesets.forNpc(npc);
        if (adapter != null) adapter.copyVisualState(npc, dummy);
    }

    private static void copyState(NpcEntity npc, LivingEntity dummy) {
        dummy.setPos(npc.getX(), npc.getY(), npc.getZ());
        dummy.xo = npc.xo;
        dummy.yo = npc.yo;
        dummy.zo = npc.zo;
        dummy.xOld = npc.xOld;
        dummy.yOld = npc.yOld;
        dummy.zOld = npc.zOld;
        dummy.setYRot(npc.getYRot());
        dummy.yRotO = npc.yRotO;
        dummy.setXRot(npc.getXRot());
        dummy.xRotO = npc.xRotO;
        dummy.yBodyRot = npc.yBodyRot;
        dummy.yBodyRotO = npc.yBodyRotO;
        dummy.yHeadRot = npc.yHeadRot;
        dummy.yHeadRotO = npc.yHeadRotO;
        dummy.tickCount = npc.tickCount;
        dummy.hurtTime = npc.hurtTime;
        dummy.hurtDuration = npc.hurtDuration;
        dummy.deathTime = npc.deathTime;
        // Original Geo predicates often check health/isDeadOrDying, not just deathTime.
        dummy.setHealth(npc.isAlive() ? Math.max(0.01F, dummy.getMaxHealth() * npc.getHealth() / npc.getMaxHealth()) : 0.0F);
        dummy.attackAnim = npc.attackAnim;
        dummy.oAttackAnim = npc.oAttackAnim;
        dummy.swinging = npc.swinging;
        dummy.swingTime = npc.swingTime;
        dummy.swingingArm = npc.swingingArm;
        dummy.setOnGround(npc.onGround());
        dummy.setSwimming(npc.isSwimming());
        dummy.setNoGravity(npc.isNoGravity());
        dummy.setShiftKeyDown(npc.isShiftKeyDown());
        dummy.setSprinting(npc.isSprinting());
        dummy.setPose(npc.getPose());
        if(npc.getSleepingPos().isPresent())dummy.setSleepingPos(npc.getSleepingPos().get());else dummy.clearSleepingPos();
        dummy.setInvisible(npc.isInvisible());
        // Mob tracking interpolates positions even when no horizontal velocity packet was sent.
        // GeckoLib and several source predicates use velocity directly as well as the walk animation.
        Vec3 velocity = npc.getDeltaMovement();
        double dx = npc.getX() - npc.xo, dz = npc.getZ() - npc.zo;
        double displacement = dx * dx + dz * dz;
        dummy.setDeltaMovement(displacement > velocity.horizontalDistanceSqr() && displacement < 16
                ? new Vec3(dx, velocity.y, dz) : velocity);
        dummy.setSpeed(npc.getSpeed());
        dummy.fallDistance = npc.fallDistance;
        dummy.setGlowingTag(npc.isCurrentlyGlowing());
        copyWalk(npc.walkAnimation, dummy.walkAnimation);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack wanted = npc.getItemBySlot(slot);
            if (!ItemStack.matches(dummy.getItemBySlot(slot), wanted)) {
                dummy.setItemSlot(slot, wanted.copy());
            }
        }
        if (dummy instanceof Mob mob) {
            mob.setAggressive(npc.isAggressive());
            mob.setLeftHanded(npc.isLeftHanded());
            // EnderMan's public setTarget also updates its creepy data, used by original Geo run/angry predicates.
            mob.setTarget(npc.visualCombatTarget());
        }
    }

    /**
     * The walk animation state only exposes setSpeed and update; two updates with factor 1 reproduce the
     * source's previous speed, speed and position exactly.
     */
    private static void copyWalk(WalkAnimationState from, WalkAnimationState to) {
        float speedOld = from.speed(0.0F);
        float speed = from.speed();
        float correction = from.position() - to.position() - speed;
        to.setSpeed(correction);
        to.update(correction, 1.0F);
        to.setSpeed(speedOld);
        to.update(speed, 1.0F);
    }
}
