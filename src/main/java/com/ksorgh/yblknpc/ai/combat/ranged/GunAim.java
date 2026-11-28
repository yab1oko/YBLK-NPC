package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import com.ksorgh.yblknpc.ai.combat.NpcCombat;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModAttributes;

/** Aiming for hitscan-like guns: turns the NPC to the target with a random error that grows as accuracy drops. */
public final class GunAim {
    private GunAim() {
    }

    /** @return {pitch, yaw} in degrees, the shot direction; ground navigation retains its body heading */
    public static float[] aimAt(NpcEntity npc, LivingEntity target) {
        double dx = target.getX() - npc.getX();
        double dy = target.getY(0.6) - npc.getEyeY();
        double dz = target.getZ() - npc.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(dy, horizontal) * Mth.RAD_TO_DEG);
        double accuracy = Mth.clamp(npc.getAttributeValue(ModAttributes.ACCURACY.get()), 0.0, 1.0);
        float error = (float) ((1.0 - accuracy) * 7.0);
        yaw += (npc.getRandom().nextFloat() - 0.5F) * 2.0F * error;
        pitch += (npc.getRandom().nextFloat() - 0.5F) * 2.0F * error * 0.6F;
        if (npc.getNavigation().isDone()) {
            npc.setYRot(yaw);
            npc.setYBodyRot(yaw);
        }
        npc.setYHeadRot(yaw);
        npc.setXRot(pitch);
        return new float[]{pitch, yaw};
    }

    /**
     * Sets the wait after a shot. Single shots wait the configured shot delay, but never less than the gun's own
     * interval (fire rate, bolt or burst pause of the gun). Automatic guns fire bursts at the gun's own rate and wait
     * the burst pause or the shot delay, whichever is longer, between bursts.
     *
     * @param natural ticks the gun itself needs before the next shot
     */
    public static void afterShot(NpcEntity npc, RangedState state, long now, int natural, boolean automatic) {
        CombatData combat = npc.combat();
        if (!automatic) {
            state.fired(now, NpcCombat.shotDelay(npc, natural));
            return;
        }
        if (++state.burst >= combat.burstLength) {
            state.burst = 0;
            int pause = Math.max(combat.rangedCooldown, combat.burstPause + npc.getRandom().nextInt(10));
            state.fired(now, Math.max(natural, pause));
        } else {
            state.fired(now, natural);
        }
    }

    /** Milliseconds of a gun's own interval as whole ticks, rounded up. */
    public static int ticks(long millis) {
        return (int) Math.max(1L, (millis + 49L) / 50L);
    }
}
