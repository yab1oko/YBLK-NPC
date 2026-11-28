package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The "Behavior" tab: how the NPC moves around when it is not fighting. */
public final class BehaviorData implements SectionData {
    public static final int MAX_WAYPOINTS = 64;

    public enum Movement { STAND, WANDER, PATH, FOLLOW }

    public enum PathMode { LOOP, PING_PONG, ONCE, RANDOM }

    public static final class Waypoint {
        public BlockPos pos;
        /** Ticks to wait after reaching the point. */
        public int wait;

        public Waypoint(BlockPos pos, int wait) {
            this.pos = pos;
            this.wait = wait;
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            NbtUtil.putPos(tag, "Pos", pos);
            tag.putInt("Wait", wait);
            return tag;
        }

        static Waypoint fromTag(CompoundTag tag) {
            BlockPos pos = NbtUtil.getPos(tag, "Pos");
            return new Waypoint(pos != null ? pos : BlockPos.ZERO, NbtUtil.getInt(tag, "Wait", 0, 0, 20 * 60 * 10));
        }
    }

    public Movement movement = Movement.STAND;
    public float walkSpeed = 1.0F;
    public boolean overridePathfinding;
    public int pathRecomputeIntervalTicks = 20;
    public int pathRecomputeJitterTicks = 5;
    public double pathRetargetBlocks = 2.0;
    public int pathStuckTimeoutTicks = 80;
    public int wanderRadius = 8;
    public final List<Waypoint> waypoints = new ArrayList<>();
    public final ScheduleData schedule = new ScheduleData();
    public final PersonalityData personality = new PersonalityData();
    public PathMode pathMode = PathMode.LOOP;
    public String followPlayer = "";
    public float followDistance = 3.0F;
    public boolean followTeleport = true;
    @Nullable
    public BlockPos home;
    public float homeYaw;
    public boolean returnHome = true;
    public boolean lookAtPlayers = true;
    public float lookRange = 8.0F;
    public boolean openDoors = true;
    public boolean closeDoors = true;
    public boolean canSwim = true;
    /** No AI at all: the NPC stands still, never fights, and looks in one fixed direction. */
    public boolean aiDisabled;
    public float lookYaw;
    public float lookPitch;

    public int pathInterval() {
        return overridePathfinding ? pathRecomputeIntervalTicks : ServerConfig.PATH_RECOMPUTE_INTERVAL_TICKS.get();
    }

    public int pathJitter() {
        return overridePathfinding ? pathRecomputeJitterTicks : ServerConfig.PATH_RECOMPUTE_JITTER_TICKS.get();
    }

    public double pathRetarget() {
        return overridePathfinding ? pathRetargetBlocks : ServerConfig.PATH_RETARGET_BLOCKS.get();
    }

    public int pathStuckTimeout() {
        return overridePathfinding ? pathStuckTimeoutTicks : ServerConfig.PATH_STUCK_TIMEOUT_TICKS.get();
    }

    public BehaviorData copy() {
        BehaviorData copy = new BehaviorData();
        copy.load(toTag());
        return copy;
    }

    @Override
    public void save(CompoundTag tag) {
        NbtUtil.putEnum(tag, "Movement", movement);
        tag.putFloat("WalkSpeed", walkSpeed);
        tag.putBoolean("OverridePathfinding", overridePathfinding);
        tag.putInt("PathRecomputeIntervalTicks", pathRecomputeIntervalTicks);
        tag.putInt("PathRecomputeJitterTicks", pathRecomputeJitterTicks);
        tag.putDouble("PathRetargetBlocks", pathRetargetBlocks);
        tag.putInt("PathStuckTimeoutTicks", pathStuckTimeoutTicks);
        tag.putInt("WanderRadius", wanderRadius);
        ListTag list = new ListTag();
        for (Waypoint waypoint : waypoints) {
            list.add(waypoint.toTag());
        }
        tag.put("Waypoints", list);
        tag.put("Schedule",schedule.toTag());
        tag.put("Personality",personality.toTag());
        NbtUtil.putEnum(tag, "PathMode", pathMode);
        tag.putString("FollowPlayer", followPlayer);
        tag.putFloat("FollowDistance", followDistance);
        tag.putBoolean("FollowTeleport", followTeleport);
        NbtUtil.putPos(tag, "Home", home);
        tag.putFloat("HomeYaw", homeYaw);
        tag.putBoolean("ReturnHome", returnHome);
        tag.putBoolean("LookAtPlayers", lookAtPlayers);
        tag.putFloat("LookRange", lookRange);
        tag.putBoolean("OpenDoors", openDoors);
        tag.putBoolean("CloseDoors", closeDoors);
        tag.putBoolean("CanSwim", canSwim);
        tag.putBoolean("AiDisabled", aiDisabled);
        tag.putFloat("LookYaw", lookYaw);
        tag.putFloat("LookPitch", lookPitch);
    }

    @Override
    public void load(CompoundTag tag) {
        movement = NbtUtil.getEnum(tag, "Movement", Movement.STAND);
        walkSpeed = NbtUtil.getFloat(tag, "WalkSpeed", 1.0F, 0.1F, 3.0F);
        wanderRadius = NbtUtil.getInt(tag, "WanderRadius", 8, 1, 64);
        overridePathfinding = tag.getBoolean("OverridePathfinding");
        pathRecomputeIntervalTicks = NbtUtil.getInt(tag, "PathRecomputeIntervalTicks", 20, 1, 1200);
        pathRecomputeJitterTicks = NbtUtil.getInt(tag, "PathRecomputeJitterTicks", 5, 0, 200);
        pathRetargetBlocks = NbtUtil.getDouble(tag, "PathRetargetBlocks", 2.0, 0.1, 64.0);
        pathStuckTimeoutTicks = NbtUtil.getInt(tag, "PathStuckTimeoutTicks", 80, 10, 1200);
        waypoints.clear();
        schedule.load(tag.getCompound("Schedule"));
        personality.load(tag.getCompound("Personality"));
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Waypoints", MAX_WAYPOINTS)) {
            waypoints.add(Waypoint.fromTag(entry));
        }
        pathMode = NbtUtil.getEnum(tag, "PathMode", PathMode.LOOP);
        followPlayer = NbtUtil.getString(tag, "FollowPlayer", "", 16);
        followDistance = NbtUtil.getFloat(tag, "FollowDistance", 3.0F, 1.0F, 16.0F);
        followTeleport = NbtUtil.getBool(tag, "FollowTeleport", true);
        home = NbtUtil.getPos(tag, "Home");
        homeYaw = NbtUtil.getFloat(tag, "HomeYaw", 0.0F, -360.0F, 360.0F);
        returnHome = NbtUtil.getBool(tag, "ReturnHome", true);
        lookAtPlayers = NbtUtil.getBool(tag, "LookAtPlayers", true);
        lookRange = NbtUtil.getFloat(tag, "LookRange", 8.0F, 2.0F, 32.0F);
        openDoors = NbtUtil.getBool(tag, "OpenDoors", true);
        closeDoors = NbtUtil.getBool(tag, "CloseDoors", true);
        canSwim = NbtUtil.getBool(tag, "CanSwim", true);
        aiDisabled = tag.getBoolean("AiDisabled");
        lookYaw = NbtUtil.getFloat(tag, "LookYaw", 0.0F, -180.0F, 180.0F);
        lookPitch = NbtUtil.getFloat(tag, "LookPitch", 0.0F, -90.0F, 90.0F);
    }
}
