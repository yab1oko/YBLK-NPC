package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import com.ksorgh.yblknpc.ai.combat.ranged.RangedWeapons;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Shared combat helpers. */
public final class NpcCombat {
    private static final UUID COMBO_MODIFIER = UUID.fromString("6a1f3e2c-6f0b-4c1e-9b0c-4f5a6c7d8e91");

    private NpcCombat() {
    }

    /** Horizontal distance from the NPC to the edge of the target's hitbox. */
    public static double edgeDistance(LivingEntity from, LivingEntity to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - to.getBbWidth() / 2.0);
    }

    public static boolean wantsMelee(NpcEntity npc) {
        if(npc.combat().role.kind==com.ksorgh.yblknpc.data.CombatRoleData.Kind.MAGE||npc.combat().role.kind==com.ksorgh.yblknpc.data.CombatRoleData.Kind.HEALER)return false;
        CombatData.Style style = npc.combat().style;
        boolean ranged = RangedWeapons.find(npc.getMainHandItem()) != null;
        return style == CombatData.Style.MELEE || !ranged;
    }

    /** Ticks between two shots: the configured delay, but never less than the weapon itself needs. */
    public static int shotDelay(NpcEntity npc, int natural) {
        return Math.max(npc.combat().rangedCooldown, natural);
    }

    public static boolean wantsRanged(NpcEntity npc) {
        return npc.combat().style != CombatData.Style.MELEE && RangedWeapons.find(npc.getMainHandItem()) != null;
    }

    /** Ticks between swings: the weapon's attack speed scaled by the NPC's attack speed setting. */
    public static int attackInterval(NpcEntity npc) {
        double speed = npc.getAttributeValue(Attributes.ATTACK_SPEED) * npc.combat().attackSpeed;
        return Mth.clamp((int) Math.round(20.0 / Math.max(0.1, speed)), 4, 100);
    }
    public static int modelInterval(NpcEntity npc){return npc.appearance().mob.enabled?Mth.clamp((int)Math.round(npc.appearance().mob.cooldown/Math.max(.2,npc.combat().attackSpeed)),1,1200):attackInterval(npc);}

    /** Hits a target with the NPC's attack damage scaled by a combo multiplier. */
    public static boolean strike(NpcEntity npc, LivingEntity victim, double multiplier) {
        AttributeInstance damage = npc.getAttribute(Attributes.ATTACK_DAMAGE);
        boolean modified = damage != null && Math.abs(multiplier - 1.0) > 1.0E-4;
        if (modified) {
            damage.removeModifier(COMBO_MODIFIER);
            damage.addTransientModifier(new AttributeModifier(COMBO_MODIFIER, "yblk_npc combo", multiplier - 1.0,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        try {
            return npc.doHurtTarget(victim);
        } finally {
            if (modified) {
                damage.removeModifier(COMBO_MODIFIER);
            }
        }
    }

    /** Enemies inside a horizontal arc in front of the NPC, e.g. for sweeping Better Combat attacks. */
    public static List<LivingEntity> enemiesInArc(NpcEntity npc, double reach, double arcDegrees) {
        List<LivingEntity> result = new ArrayList<>();
        Vec3 look = Vec3.directionFromRotation(0.0F, npc.getYRot());
        double halfArc = Math.toRadians(arcDegrees / 2.0);
        for (LivingEntity entity : npc.level().getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(reach + 1.0, 1.0, reach + 1.0))) {
            if (entity == npc || edgeDistance(npc, entity) > reach || !(entity == npc.getTarget() || NpcTargeting.isEnemy(npc, entity))) {
                continue;
            }
            Vec3 to = new Vec3(entity.getX() - npc.getX(), 0.0, entity.getZ() - npc.getZ());
            if (to.lengthSqr() < 1.0E-4 || Math.acos(Mth.clamp(to.normalize().dot(look), -1.0, 1.0)) <= halfArc) {
                result.add(entity);
            }
        }
        return result;
    }

    /** Spread of projectiles in degrees-ish units, from the accuracy attribute (1 = perfect). */
    public static float inaccuracy(NpcEntity npc) {
        double accuracy = npc.getAttributeValue(com.ksorgh.yblknpc.registry.ModAttributes.ACCURACY.get());
        return (float) ((1.0 - Mth.clamp(accuracy, 0.0, 1.0)) * 16.0);
    }
}
