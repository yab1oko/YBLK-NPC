package com.ksorgh.yblknpc.debug;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** One continuous horizontal leg. Keep its final score available after arrival. */
final class RouteMotion {
    private static final int HISTORY = 20;
    private final ArrayDeque<CompoundTag> history = new ArrayDeque<>(HISTORY);
    private BlockPos destination;
    private double startX, startZ, unitX, unitZ;
    private double bearing, heading, steer, steerError, lateral, maxLateral, sumHeading, maxHeading;
    private float body, head;
    private int ticks, within;
    private final TurnCounter entityTurns = new TurnCounter();
    private final TurnCounter bodyTurns = new TurnCounter();

    void observe(NpcEntity npc) {
        Path path = npc.getNavigation().getPath();
        if (path == null || path.isDone()) {
            destination = null;
            return;
        }
        if (!path.getTarget().equals(destination)) {
            destination = path.getTarget();
            startX = npc.xo;
            startZ = npc.zo;
            Vec3 end = Vec3.atBottomCenterOf(destination);
            double dx = end.x - startX, dz = end.z - startZ;
            double length = Math.hypot(dx, dz);
            unitX = length < 1.0e-5 ? 0 : dx / length;
            unitZ = length < 1.0e-5 ? 0 : dz / length;
            bearing = Math.toDegrees(Math.atan2(-unitX, unitZ));
            ticks = within = 0;
            sumHeading = maxHeading = maxLateral = 0;
            entityTurns.reset(npc.yRotO);
            bodyTurns.reset(npc.yBodyRotO);
            history.clear();
        }
        var control = npc.getMoveControl();
        double dx = control.getWantedX() - npc.getX(), dz = control.getWantedZ() - npc.getZ();
        steer = dx * dx + dz * dz < 1.0e-8 ? npc.getYRot() : Math.toDegrees(Math.atan2(-dx, dz));
        body = npc.yBodyRot;
        head = npc.yHeadRot;
        steerError = Math.abs(Mth.wrapDegrees(body - steer));
        heading = Math.abs(Mth.wrapDegrees(body - bearing));
        lateral = Math.abs((npc.getX() - startX) * unitZ - (npc.getZ() - startZ) * unitX);
        maxLateral = Math.max(maxLateral, lateral);
        boolean ahead = (destination.getX() + 0.5 - npc.getX()) * unitX
                + (destination.getZ() + 0.5 - npc.getZ()) * unitZ > 0.0;
        entityTurns.update(npc.getYRot(), ahead);
        bodyTurns.update(body, ahead);
        if (Math.hypot(npc.getX() - npc.xo, npc.getZ() - npc.zo) > 0.001 && (unitX != 0 || unitZ != 0)) {
            ticks++;
            sumHeading += heading;
            maxHeading = Math.max(maxHeading, heading);
            if (heading <= 15.0) within++;
        }
        CompoundTag frame = new CompoundTag();
        frame.putLong("Tick", npc.level().getGameTime());
        frame.putFloat("Yaw", npc.getYRot());
        frame.putFloat("BodyYaw", body);
        frame.putFloat("HeadYaw", head);
        frame.putDouble("MoveHeading", steer);
        if (history.size() == HISTORY) history.removeFirst();
        history.addLast(frame);
    }

    CompoundTag snapshot() {
        CompoundTag result = new CompoundTag();
        result.putFloat("BodyYaw", body);
        result.putFloat("HeadYaw", head);
        result.putDouble("MoveHeading", steer);
        result.putDouble("SteerError", steerError);
        result.putDouble("Bearing", bearing);
        result.putDouble("HeadingError", heading);
        result.putDouble("MeanHeading", ticks == 0 ? 0 : sumHeading / ticks);
        result.putDouble("MaxHeading", maxHeading);
        result.putDouble("Lateral", lateral);
        result.putDouble("MaxLateral", maxLateral);
        result.putInt("Spins", Math.max(entityTurns.count, bodyTurns.count));
        result.putDouble("Within15", ticks == 0 ? 0 : 100.0 * within / ticks);
        result.putInt("Ticks", ticks);
        ListTag recent = new ListTag();
        recent.addAll(history);
        result.put("History", recent);
        return result;
    }

    private static final class TurnCounter {
        float last, accumulated;
        int count;

        void reset(float yaw) {
            last = yaw;
            accumulated = 0;
            count = 0;
        }

        void update(float yaw, boolean ahead) {
            float step = Mth.wrapDegrees(yaw - last);
            last = yaw;
            if (!ahead) {
                accumulated = 0;
            } else if (Math.abs(step) > 90) {
                count++;
                accumulated = 0;
            } else {
                if (step * accumulated < 0) accumulated = 0;
                accumulated += step;
                if (Math.abs(accumulated) >= 360) {
                    count++;
                    accumulated -= Math.copySign(360, accumulated);
                }
            }
        }
    }
}
