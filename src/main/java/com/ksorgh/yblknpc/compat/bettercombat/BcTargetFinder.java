package com.ksorgh.yblknpc.compat.bettercombat;

import net.bettercombat.BetterCombat;
import net.bettercombat.api.WeaponAttributes;
import net.bettercombat.client.collision.CollisionHelper;
import net.bettercombat.client.collision.OrientedBoundingBox;
import net.bettercombat.client.collision.WeaponHitBoxes;
import net.bettercombat.logic.TargetHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Who a Better Combat attack hits, worked out like Better Combat's {@code TargetFinder} does for players: the
 * attack's hitbox shape and range as an oriented box from the eyes, then the swing arc and walls. Better Combat does
 * that on the client of the attacking player; for an NPC it runs here on the server, with Better Combat's own
 * geometry classes (plain math, usable on both sides).
 */
public final class BcTargetFinder {
    private BcTargetFinder() {
    }

    public static List<Entity> findTargets(LivingEntity attacker, @Nullable Entity aimed, WeaponAttributes.Attack attack, double range,
                                           float xRot, float yRot, Predicate<Entity> hostile) {
        Vec3 origin = attacker.getEyePosition().subtract(0.0, attacker.getBbHeight() * 0.15 * attacker.getScale(), 0.0);
        AABB area = attacker.getBoundingBox().inflate(range * BetterCombat.config.target_search_range_multiplier + 1.0);
        List<Entity> candidates = new ArrayList<>();
        for (Entity entity : attacker.level().getEntities(attacker, area, e -> !e.isSpectator() && e.isPickable())) {
            if (entity != aimed && entity.isAttackable() && (!entity.equals(attacker.getVehicle()) || TargetHelper.isAttackableMount(entity))
                    && hostile.test(entity)) {
                candidates.add(entity);
            }
        }
        if (aimed != null && aimed.isAttackable()) {
            candidates.add(aimed);
        }
        boolean spin = attack.angle() > 180.0;
        Vec3 size = WeaponHitBoxes.createHitbox(attack.hitbox(), range, spin);
        OrientedBoundingBox box = new OrientedBoundingBox(origin, size, xRot, yRot);
        if (!spin) {
            box = box.offsetAlongAxisZ(size.z / 2.0);
        }
        OrientedBoundingBox hitbox = box.updateVertex();
        double arc = Mth.clamp(attack.angle(), 0.0, 360.0);
        double halfArc = arc / 2.0;
        List<Entity> hit = new ArrayList<>();
        for (Entity entity : candidates) {
            if (!hitbox.intersects(entity.getBoundingBox().inflate(entity.getPickRadius()))
                    && !hitbox.contains(entity.position().add(0.0, entity.getBbHeight() / 2.0F, 0.0))) {
                continue;
            }
            Vec3 closest = CollisionHelper.distanceVector(origin, entity.getBoundingBox());
            Vec3 center = entity.position().add(0.0, entity.getBbHeight() / 2.0F, 0.0).subtract(origin);
            boolean inArc = arc == 0.0 || CollisionHelper.angleBetween(center, hitbox.axisZ) <= halfArc
                    || CollisionHelper.angleBetween(closest, hitbox.axisZ) <= halfArc;
            boolean reachable = BetterCombat.config.allow_attacking_thru_walls || clear(attacker, origin, origin.add(closest))
                    || clear(attacker, origin, origin.add(center));
            if (closest.length() <= range && inArc && reachable) {
                hit.add(entity);
            }
        }
        return hit;
    }

    private static boolean clear(LivingEntity attacker, Vec3 from, Vec3 to) {
        return attacker.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, attacker)).getType()
                != HitResult.Type.BLOCK;
    }
}
