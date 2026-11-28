package com.ksorgh.yblknpc.debug;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

/** Server-thread observations. Counting at findPath excludes vanilla cache hits and includes failed searches. */
public final class NavDiagnostics {
    private static final boolean TESTING = Boolean.getBoolean("yblk_npc.pathDiagnostics");
    private static final Map<NpcEntity, Sample> SAMPLES = new WeakHashMap<>();
    private static final int WINDOW = 20;
    public static final int MAX_NODES = 64;

    private NavDiagnostics() {}

    public static boolean enabled() {
        return TESTING || com.ksorgh.yblknpc.config.ServerConfig.PATH_DEBUG_OVERLAY.get();
    }

    private static final class Sample {
        final RouteMotion motion = new RouteMotion();
        final long[] times = new long[WINDOW];
        final int[] counts = new int[WINDOW];
        long total;
        String reason = "none";
        String requestReason = "explicit";
        long requestedAt = Long.MIN_VALUE;
        Vec3 requested;
        Vec3 builtFor;
        Path lastBuilt;
        long builtAt;
        boolean reused;
        int lowSpeedTicks;

        Sample() {
            Arrays.fill(times, Long.MIN_VALUE);
        }

        void count(long now) {
            int slot = Math.floorMod(now, WINDOW);
            if (times[slot] != now) {
                times[slot] = now;
                counts[slot] = 0;
            }
            counts[slot]++;
            total++;
        }

        int recent(long now) {
            int result = 0;
            for (int i = 0; i < WINDOW; i++) {
                if (times[i] > now - WINDOW && times[i] <= now) result += counts[i];
            }
            return result;
        }
    }

    public static void request(NpcEntity npc, String reason, Vec3 destination, boolean reused) {
        if (npc.level().isClientSide || !enabled()) return;
        Sample sample = SAMPLES.computeIfAbsent(npc, key -> new Sample());
        sample.requestedAt = npc.level().getGameTime();
        sample.requested = destination;
        sample.requestReason = reason;
        sample.reused = reused;
    }

    public static final class MeasuredFinder extends PathFinder {
        public MeasuredFinder(NodeEvaluator evaluator, int maxVisitedNodes) {
            super(evaluator, maxVisitedNodes);
        }

        @Override
        @Nullable
        public Path findPath(PathNavigationRegion region, Mob mob, Set<BlockPos> targets,
                             float followRange, int accuracy, float searchDepth) {
            Path path = super.findPath(region, mob, targets, followRange, accuracy, searchDepth);
            if (mob instanceof NpcEntity npc && !npc.level().isClientSide && enabled()) {
                long now = npc.level().getGameTime();
                Sample sample = SAMPLES.computeIfAbsent(npc, key -> new Sample());
                sample.count(now);
                boolean requested = sample.requestedAt == now && !sample.reused;
                sample.reason = requested ? sample.requestReason : "navigation";
                sample.lastBuilt = path;
                sample.builtAt = now;
                Vec3 destination = requested ? sample.requested : trackedTarget(npc);
                if (targets.size() > 1 && path != null) destination = Vec3.atBottomCenterOf(path.getTarget());
                if (destination == null && targets.size() == 1) {
                    destination = Vec3.atBottomCenterOf(targets.iterator().next());
                }
                sample.builtFor = destination;
                sample.reused = false;
            }
            return path;
        }
    }

    @Nullable
    private static Vec3 trackedTarget(NpcEntity npc) {
        if (npc.getTarget() != null) return npc.getTarget().position();
        if (npc.goals().getRunningGoals().anyMatch(g -> g.getGoal() instanceof com.ksorgh.yblknpc.ai.NpcFollowGoal)) {
            var target = npc.followTarget();
            if (target != null) return com.ksorgh.yblknpc.role.NpcSquads.destination(npc, target);
        }
        return null;
    }

    public static void observeTurn(NpcEntity npc) {
        if (!npc.level().isClientSide && enabled()) {
            Sample sample = SAMPLES.get(npc);
            if (sample == null && !npc.getNavigation().isDone()) {
                sample = SAMPLES.computeIfAbsent(npc, key -> new Sample());
            }
            if (sample != null) {
                sample.motion.observe(npc);
                sample.lowSpeedTicks = !npc.getNavigation().isDone() && npc.getDeltaMovement().horizontalDistance() < 0.025
                        ? sample.lowSpeedTicks + 1 : 0;
            }
        }
    }

    public static CompoundTag snapshot(NpcEntity npc) {
        CompoundTag tag = new CompoundTag();
        if (npc.level().isClientSide || !enabled()) return tag;
        var navigation = npc.getNavigation();
        Path path = navigation.getPath();
        boolean active = path != null && !path.isDone();
        long now = npc.level().getGameTime();
        Sample sample = SAMPLES.get(npc);
        if (sample != null) tag.put("Motion", sample.motion.snapshot());
        tag.putBoolean("Active", active);
        tag.putInt("LowTicks", sample == null ? 0 : sample.lowSpeedTicks);
        tag.putDouble("FeetY", npc.getY());
        tag.putDouble("Speed", npc.getDeltaMovement().horizontalDistance());
        tag.putBoolean("Blocked", npc.horizontalCollision);
        tag.putBoolean("Airborne", !npc.onGround());
        tag.putString("Floor", npc.level().getBlockState(npc.getOnPos()).getBlock().toString());
        if (active) tag.putInt("NodeY", path.getNextNode().y);
        tag.putString("Navigation", navigation.getClass().getSimpleName());
        tag.putString("MoveControl", npc.getMoveControl().getClass().getSimpleName());
        tag.putString("LookControl", npc.getLookControl().getClass().getSimpleName());
        tag.putString("Goal", npc.goals().getRunningGoals().filter(g -> g.getFlags().contains(Goal.Flag.MOVE))
                .map(g -> g.getGoal().getClass().getSimpleName()).collect(Collectors.joining(", ")));
        tag.putInt("Builds", sample == null ? 0 : sample.recent(now));
        tag.putLong("Total", sample == null ? 0 : sample.total);
        tag.putString("Reason", sample == null ? "none" : sample.reason);
        tag.putBoolean("Mounted", npc.getVehicle() instanceof Mob mount && mount.getNavigation() == navigation);
        tag.putBoolean("Reused", active && sample != null
                && (sample.reused || (sample.lastBuilt == path && sample.builtAt < now)));
        if (sample != null && sample.builtFor != null) {
            Vec3 current = sample.requestedAt >= now - 2 ? sample.requested : trackedTarget(npc);
            if (current == null) current = sample.requested;
            if (current != null) tag.putDouble("TargetDelta", sample.builtFor.distanceTo(current));
        }
        if (path != null) {
            tag.putInt("Length", path.getNodeCount());
            tag.putInt("Index", path.getNextNodeIndex());
            tag.put("Destination", NbtUtils.writeBlockPos(path.getTarget()));
            int start = Math.max(0, path.getNextNodeIndex() - 1);
            tag.putInt("First", start);
            ListTag nodes = new ListTag();
            for (int i = start; i < Math.min(start + MAX_NODES, path.getNodeCount()); i++) {
                nodes.add(NbtUtils.writeBlockPos(path.getNodePos(i)));
            }
            tag.put("Nodes", nodes);
        }
        return tag;
    }
}
