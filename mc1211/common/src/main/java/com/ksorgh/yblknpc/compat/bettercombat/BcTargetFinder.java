package com.ksorgh.yblknpc.compat.bettercombat;

import net.bettercombat.BetterCombatMod;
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
        AABB area = attacker.getBoundingBox().inflate(range * BetterCombatMod.config.target_search_range_multiplier + 1.0);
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
        OrientedBoundingBox hitbox = box;
        double arc = Mth.clamp(attack.angle(), 0.0, 360.0);
        double halfArc = arc / 2.0;
        List<Entity> hit = new ArrayList<>();
        for (Entity entity : candidates) {
            if (!overlaps(hitbox, entity.getBoundingBox().inflate(entity.getPickRadius()))) {
                continue;
            }
            Vec3 closest = CollisionHelper.distanceVector(origin, entity.getBoundingBox());
            Vec3 center = entity.position().add(0.0, entity.getBbHeight() / 2.0F, 0.0).subtract(origin);
            boolean inArc = arc == 0.0 || CollisionHelper.angleBetween(center, hitbox.axisZ) <= halfArc
                    || CollisionHelper.angleBetween(closest, hitbox.axisZ) <= halfArc;
            boolean reachable = BetterCombatMod.config.allow_attacking_thru_walls || clear(attacker, origin, origin.add(closest))
                    || clear(attacker, origin, origin.add(center));
            if (closest.length() <= range && inArc && reachable) {
                hit.add(entity);
            }
        }
        return hit;
    }

    private static final Vec3[] WORLD_AXES = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};

    /** Separating-axis test, including thin slashes passing through the middle of tall targets. */
    private static boolean overlaps(OrientedBoundingBox box, AABB target) {
        Vec3 delta = target.getCenter().subtract(box.center);
        Vec3 half = new Vec3(target.getXsize(), target.getYsize(), target.getZsize()).scale(0.5);
        Vec3[] weaponAxes = {box.axisX, box.axisY, box.axisZ};
        for (Vec3 worldAxis : WORLD_AXES) {
            if (separated(box, half, delta, worldAxis)) return false;
            for (Vec3 weaponAxis : weaponAxes) {
                if (separated(box, half, delta, worldAxis.cross(weaponAxis))) return false;
            }
        }
        for (Vec3 axis : weaponAxes) {
            if (separated(box, half, delta, axis)) return false;
        }
        return true;
    }

    private static boolean separated(OrientedBoundingBox box, Vec3 half, Vec3 delta, Vec3 axis) {
        double targetRadius = half.x * Math.abs(axis.x) + half.y * Math.abs(axis.y) + half.z * Math.abs(axis.z);
        double weaponRadius = box.extent.x * Math.abs(axis.dot(box.axisX))
                + box.extent.y * Math.abs(axis.dot(box.axisY))
                + box.extent.z * Math.abs(axis.dot(box.axisZ));
        return Math.abs(delta.dot(axis)) > targetRadius + weaponRadius + 1e-8;
    }

    private static boolean clear(LivingEntity attacker, Vec3 from, Vec3 to) {
        return attacker.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, attacker)).getType()
                != HitResult.Type.BLOCK;
    }
}
