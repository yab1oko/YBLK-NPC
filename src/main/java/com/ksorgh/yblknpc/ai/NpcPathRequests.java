package com.ksorgh.yblknpc.ai;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.debug.NavDiagnostics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Decides when one NPC's movement owner needs a new vanilla path. No paths or goals survive save/load. */
public final class NpcPathRequests {
    private static final Object SCRIPT = new Object();
    private final NpcEntity npc;
    private Object owner;
    private int targetId;
    private PathNavigation navigator;
    private Vec3 destination;
    @Nullable private Vec3 pendingScriptDestination;
    private long nextCheck;
    private int attempts;
    private boolean failed;
    private Path progressPath;
    private int progressNode;
    private Vec3 progressPos;
    private long progressTick;

    public NpcPathRequests(NpcEntity npc) {
        this.npc = npc;
    }

    public int attempts() {
        return attempts;
    }

    public boolean moveTo(Object owner, Entity entity, double speed) {
        return request(owner, entity, entity.position(), 1, speed);
    }

    /** A moving formation slot belongs to its leader even when two leaders share a block. */
    public boolean follow(Object owner, Entity entity, Vec3 slot, double speed) {
        return request(owner, entity, slot, 1, speed);
    }

    public boolean moveTo(Object owner, BlockPos position, int accuracy, double speed) {
        return request(owner, null, Vec3.atBottomCenterOf(position), accuracy, speed);
    }

    public boolean moveTo(Object owner, Vec3 destination, double speed) {
        return request(owner, null, destination, 1, speed);
    }

    /** A script may issue this command just once. Keep its latest changed block if a live route is reused. */
    public void walkFromScript(Vec3 point) {
        request(SCRIPT, null, point, 1, npc.behavior().walkSpeed);
    }

    public void tickPendingScript() {
        if (pendingScriptDestination == null) return;
        if (npc.isFrozen() || navigator != npc.getNavigation()) {
            pendingScriptDestination = null;
        } else if (npc.level().getGameTime() >= nextCheck || !failed && navigator.isDone()) {
            walkFromScript(pendingScriptDestination);
        }
    }

    private boolean request(Object caller, @Nullable Entity target, Vec3 point, int accuracy, double speed) {
        if (npc.level().isClientSide || !Double.isFinite(point.x) || !Double.isFinite(point.y) || !Double.isFinite(point.z)) return false;
        speed = navigationSpeed(speed);
        PathNavigation nav = npc.getNavigation();
        Path current = nav.getPath();
        boolean active = current != null && !current.isDone();
        long now = npc.level().getGameTime();
        int id = target == null ? 0 : target.getId();
        boolean changed = navigator != nav || caller != owner || id != targetId;
        boolean newBlock = !changed && !BlockPos.containing(point).equals(BlockPos.containing(destination));
        pendingScriptDestination = caller == SCRIPT && newBlock ? point : null;
        double threshold = npc.behavior().pathRetarget();
        double delta = changed ? 0 : destination.distanceToSqr(point);
        boolean due = now >= nextCheck;
        String reason;
        if (changed) {
            reason = "goal_changed";
        } else if (failed && !due) {
            return reuse(nav, point, speed, active);
        } else if (active && stalled(current, now)) {
            reason = "stuck";
            nav.stop(); // Equal-target createPath would otherwise hand back this same stuck path.
            active = false;
        } else if (delta > threshold * threshold) {
            reason = "target_moved";
        } else if (!active && (due || caller == SCRIPT && newBlock && !failed)) {
            reason = failed ? "retry" : "path_finished";
        } else if (due && newBlock) {
            reason = "interval";
        } else {
            if (due) nextCheck = now + interval();
            return reuse(nav, point, speed, active);
        }

        boolean sameOwner = !changed;
        remember(caller, id, nav, point, now);
        NavDiagnostics.request(npc, reason, point, false);
        if (changed && active || current != null && current.isDone()) {
            // Vanilla compares node lists only; an old completed path can compare equal to a new one.
            nav.stop();
            active = false;
        }
        var block = BlockPos.containing(point);
        if (!npc.level().isLoaded(block)) {
            nav.stop();
            failed = true;
            return false;
        }
        Path result = target != null && point.equals(target.position()) ? nav.createPath(target, accuracy) : nav.createPath(block, accuracy);
        if (result == null) {
            // GroundPathNavigation cannot build while jumping. Keep a useful same-owner leg until landing.
            failed = true;
            if (sameOwner && active && !npc.onGround()) return reuse(nav, point, speed, true);
            nav.stop();
            return false;
        }
        if (result == current && active) return reuse(nav, point, speed, true);
        boolean started = nav.moveTo(result, speed);
        failed = !started || !result.canReach();
        resetProgress(nav.getPath(), now);
        return started;
    }

    /** Installs the actual path found by a reachability query without searching for it a second time. */
    public boolean adopt(Object owner, Path path, double speed) {
        if (npc.level().isClientSide) return false;
        var nav = npc.getNavigation();
        long now = npc.level().getGameTime();
        remember(owner, 0, nav, Vec3.atBottomCenterOf(path.getTarget()), now);
        if (nav.isDone()) nav.stop();
        boolean started = nav.moveTo(path, navigationSpeed(speed));
        failed = !started || !path.canReach();
        resetProgress(nav.getPath(), now);
        return started;
    }

    private boolean reuse(PathNavigation nav, Vec3 point, double speed, boolean active) {
        if (active) nav.setSpeedModifier(speed);
        NavDiagnostics.request(npc, active ? "reuse" : "retry_wait", point, active);
        return active;
    }

    private double navigationSpeed(double speed) {
        return npc.getControlledVehicle() instanceof Mob ? Math.max(1.0, npc.behavior().walkSpeed * 1.2) : speed;
    }

    private void remember(Object caller, int id, PathNavigation nav, Vec3 point, long now) {
        pendingScriptDestination = null;
        owner = caller;
        targetId = id;
        destination = point;
        navigator = nav;
        failed = false;
        nextCheck = now + interval();
        attempts++;
    }

    private int interval() {
        int jitter = npc.behavior().pathJitter();
        int extra = jitter == 0 ? 0 : npc.getRandom().nextInt(2 * jitter + 1) - jitter;
        return Math.max(1, npc.behavior().pathInterval() + extra);
    }

    private boolean stalled(Path current, long now) {
        boolean pushing = npc.horizontalCollision && npc.getNavigation() instanceof NpcNavigation;
        Vec3 delta = progressPos == null ? Vec3.ZERO : npc.position().subtract(progressPos);
        double movement = pushing ? delta.horizontalDistanceSqr() : delta.lengthSqr();
        if (current != progressPath || progressPos == null || movement >= 0.0625
                || !pushing && progressNode != current.getNextNodeIndex()) {
            resetProgress(current, now);
        }
        int timeout = npc.behavior().pathStuckTimeout();
        return now - progressTick >= (pushing ? Math.min(timeout, 20) : timeout);
    }

    private void resetProgress(@Nullable Path current, long now) {
        progressPath = current;
        progressNode = current == null ? -1 : current.getNextNodeIndex();
        progressPos = npc.position();
        progressTick = now;
    }
}
