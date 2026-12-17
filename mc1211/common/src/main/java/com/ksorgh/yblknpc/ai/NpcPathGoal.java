package com.ksorgh.yblknpc.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.EnumSet;
import java.util.List;

/**
 * "Path": walks the waypoints in order, waiting only where a wait is set; loops, goes back and forth or stops at the
 * end. Movement is kept smooth: a point without a wait is passed by (the next path starts in the same tick, no
 * stopping), paths are exact (to the block, not the one before it), the current path is kept while the NPC is in the
 * air instead of being thrown away, and far points are walked in legs the pathfinder can always reach, never into
 * chunks that are not loaded.
 */
public class NpcPathGoal extends Goal {
    /** Re-paths in a row without getting closer before a point counts as unreachable and is skipped. */
    private static final int MAX_FAILED_PATHS = 6;
    /** Farther points are walked in legs of this length, inside the pathfinder's search range. */
    private static final int MAX_LEG = 24;
    /** How close counts as there: standing on the point before waiting, passing by when there is no wait. */
    private static final double REACH_WAIT = 0.6;
    private static final double REACH_PASS = 1.4;

    private final NpcEntity npc;
    private int failedPaths;
    private double lastDistance = Double.MAX_VALUE;
    @Nullable
    private BlockPos goal;
    @Nullable
    private BlockPos previousWaypoint;

    public NpcPathGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        BehaviorData behavior = npc.behavior();
        return npc.movement() == BehaviorData.Movement.PATH && !behavior.waypoints.isEmpty()
                && !npc.isFrozen() && npc.canResumeRoutineMovement() && !npc.pathState().finished;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        // A wait in progress (kept in the path state) goes on where it was; only the path is made anew.
        goal = null;
        previousWaypoint = null;
        resetProgress();
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
        goal = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        List<BehaviorData.Waypoint> waypoints = npc.behavior().waypoints;
        NpcEntity.PathState state = npc.pathState();
        // Edits can clear the route between goal selection and a running-goals tick.
        if (waypoints.isEmpty()) {
            stop();
            return;
        }
        if (state.index >= waypoints.size()) {
            state.index = 0;
        }
        if (state.waitLeft >= 0) {
            if (state.waitLeft-- > 0) {
                return;
            }
            state.waitLeft = -1;
            if (!next(waypoints.size())) {
                return;
            }
        }
        BehaviorData.Waypoint waypoint = waypoints.get(state.index);
        if (arrived(waypoint)) {
            if (waypoint.wait > 0) {
                npc.getNavigation().stop();
                goal = null;
                state.waitLeft = waypoint.wait - 1;
                return;
            }
            // No wait: straight on to the next point, without stopping in between.
            if (!next(waypoints.size())) {
                return;
            }
            waypoint = waypoints.get(state.index);
            if (arrived(waypoint)) {
                npc.getNavigation().stop();
                return;
            }
        }
        // Keep a long leg stable while walking it. Otherwise its destination slides ahead with every step.
        if (goal == null || !goal.equals(waypoint.pos) && (npc.getNavigation().isDone() || NpcMovement.isAt(npc, goal, 2))) {
            goal = legTowards(waypoint.pos);
        }
        boolean exact = waypoint.pos.equals(goal);
        BlockPos requested = goal == null ? waypoint.pos : goal;
        int attempts = npc.pathRequests().attempts();
        // Switching patrol points is a new destination, even when two points are only one block apart.
        npc.pathRequests().moveTo(waypoint, requested, exact ? (failedPaths % 2 == 0 ? 0 : 1) : 2, NpcMovement.speed(npc));
        if (npc.pathRequests().attempts() != attempts) {
            // Count attempts, not the ticks spent waiting for the next retry.
            double distance = NpcMovement.horizontalDistanceSqr(npc, waypoint.pos);
            failedPaths = distance < lastDistance - 0.5 ? 0 : failedPaths + 1;
            lastDistance = Math.min(lastDistance, distance);
            if (failedPaths > MAX_FAILED_PATHS) next(waypoints.size());
        }
    }

    /** At the point: close enough, or the exact path to it is walked and the NPC stands right next to it. */
    private boolean arrived(BehaviorData.Waypoint waypoint) {
        double reach = waypoint.wait > 0 ? REACH_WAIT : REACH_PASS;
        if (previousWaypoint != null && !previousWaypoint.equals(waypoint.pos)) {
            // Adjacent patrol points need disjoint arrival areas or a stationary NPC can visit both each tick.
            reach = Math.min(reach, Math.sqrt(previousWaypoint.distSqr(waypoint.pos)) * 0.45);
        }
        if (NpcMovement.isAt(npc, waypoint.pos, reach)) {
            return true;
        }
        PathNavigation navigation = npc.getNavigation();
        Path path = navigation.getPath();
        return navigation.isDone() && path != null && path.canReach() && waypoint.pos.equals(goal)
                && NpcMovement.isAt(npc, waypoint.pos, 1.5);
    }

    /** Moves on to the next point; false when the path is finished. */
    private boolean next(int count) {
        previousWaypoint = npc.behavior().waypoints.get(npc.pathState().index).pos;
        advance(count);
        resetProgress();
        goal = null;
        if (npc.pathState().finished) {
            npc.getNavigation().stop();
            return false;
        }
        return true;
    }

    /**
     * The point itself if it is near, otherwise a point up to {@link #MAX_LEG} blocks along the way to it; never in
     * a chunk that is not loaded (the pathfinder sees those as empty air, and looking at them would load them).
     * Null if even the first block towards it is not loaded.
     */
    @Nullable
    private BlockPos legTowards(BlockPos waypoint) {
        double dx = waypoint.getX() + 0.5 - npc.getX();
        double dz = waypoint.getZ() + 0.5 - npc.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        double step = Math.min(length, MAX_LEG);
        while (step >= 1.0) {
            double f = step / Math.max(length, 1.0E-4);
            BlockPos target = step >= length ? waypoint : BlockPos.containing(npc.getX() + dx * f,
                    Mth.lerp(f, npc.getY(), waypoint.getY()), npc.getZ() + dz * f);
            if (npc.level().isLoaded(target)) {
                return target;
            }
            step -= 8.0;
        }
        return npc.level().isLoaded(waypoint) ? waypoint : null;
    }

    private void advance(int count) {
        NpcEntity.PathState state = npc.pathState();
        state.waitLeft = -1;
        switch (npc.behavior().pathMode) {
            case RANDOM -> state.index=count<=1?0:(state.index+1+npc.getRandom().nextInt(count-1))%count;
            case LOOP -> state.index = (state.index + 1) % count;
            case ONCE -> {
                if (state.index + 1 >= count) {
                    state.finished = true;
                } else {
                    state.index++;
                }
            }
            case PING_PONG -> {
                if (count == 1) {
                    return;
                }
                int next = state.index + state.direction;
                if (next < 0 || next >= count) {
                    state.direction = -state.direction;
                    next = state.index + state.direction;
                }
                state.index = next;
            }
        }
    }

    private void resetProgress() {
        failedPaths = 0;
        lastDistance = Double.MAX_VALUE;
    }
}
