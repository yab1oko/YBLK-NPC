package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.config.ServerConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

/** Vanilla jumping, strafing and movement speed, with a bounded turn toward the steering target. */
public final class NpcGroundMoveControl extends MoveControl {
    public NpcGroundMoveControl(Mob mob) {
        super(mob);
    }

    @Override
    protected float rotlerp(float current, float wanted, float vanillaLimit) {
        float limit = Math.min(vanillaLimit, ServerConfig.BODY_TURN.get().floatValue());
        return Mth.approachDegrees(current, wanted, limit);
    }

    @Override
    public void tick() {
        boolean steering = hasWanted();
        super.tick();
        if (steering) {
            double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ();
            if (dx * dx + dz * dz < 0.0001) return;
            float wanted = (float)Math.toDegrees(Math.atan2(-dx, dz));
            float error = Math.abs(Mth.wrapDegrees(wanted - mob.getYRot()));
            // Turn on the spot for a reversal. Normal forward walking keeps its configured speed.
            float turnScale = Mth.clamp((45 - error) / 30, 0, 1);
            // Ground traction carries a runner past a ledge even after movement input stops.
            // Only runners with excess momentum need to brake. Ease into intermediate ground nodes so a new corner can be taken on its support block.
            var path = mob.getNavigation().getPath();
            float approach = 1.0F;
            if (mob.onGround() && path != null && path.getNextNodeIndex() + 1 < path.getNodeCount()
                    && mob.getDeltaMovement().horizontalDistance() > 0.18
                    && Math.abs(wantedY - mob.getY()) < 0.1) {
                double brakingDistance = Math.max(0.6, mob.getSpeed() * 5.0);
                approach = (float) Mth.clamp(Math.hypot(dx, dz) / brakingDistance, 0.20, 1.0);
            }
            mob.setSpeed(mob.getSpeed() * Math.min(turnScale, approach));
        }
    }
}
