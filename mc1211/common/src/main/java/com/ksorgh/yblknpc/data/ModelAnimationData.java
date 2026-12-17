package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import java.util.EnumMap;
import java.util.Locale;

/** Per-NPC animation choices. Missing fields preserve old saves and original controllers. */
public final class ModelAnimationData implements SectionData {
    public enum State { IDLE, WALK, RUN, ATTACK, RANGED, HURT, DEATH, SWIM, FLY }
    public static final java.util.List<State> PRIMARY_STATES = java.util.List.of(State.IDLE, State.WALK, State.RUN, State.ATTACK);
    public enum Mode { AUTO, ORIGINAL, MAPPED }
    public Mode mode = Mode.AUTO;
    public boolean timedAttacks;
    public final EnumMap<State, String> mappings = new EnumMap<>(State.class);
    public final java.util.EnumSet<State> overrides = java.util.EnumSet.noneOf(State.class);
    public final AttackAnimations attacks = new AttackAnimations();
    public int attackTicks = 20;
    /** -1 uses the discovered hit marker or half the animation. */
    public int hitTick = -1;
    public int discoveredHitTick = 10;
    public float walkRate = 1;
    public int nativeHitTick = -1, nativeAttackTicks;
    public boolean wardenSonicBoom;

    public int effectiveHitTick() { return Math.min(attackTicks - 1, Math.max(0, hitTick < 0 ? discoveredHitTick : hitTick)); }

    @Override public void save(CompoundTag tag) {
        NbtUtil.putEnum(tag, "Mode", mode);
        tag.putBoolean("TimedAttacks", timedAttacks);
        CompoundTag values = new CompoundTag();
        mappings.forEach((state, name) -> values.putString(state.name(), name));
        tag.put("Mappings", values);
        tag.putString("Overrides", overrides.stream().map(Enum::name).collect(java.util.stream.Collectors.joining(",")));
        tag.put("AttackList", attacks.toTag());
        tag.putInt("AttackTicks", attackTicks);
        tag.putInt("HitTick", hitTick);
        tag.putInt("DiscoveredHitTick", discoveredHitTick);
        tag.putFloat("WalkRate", walkRate);
        tag.putInt("NativeHitTick", nativeHitTick); tag.putInt("NativeAttackTicks", nativeAttackTicks);
        tag.putBoolean("WardenSonicBoom", wardenSonicBoom);
    }

    @Override public void load(CompoundTag tag) {
        mode = NbtUtil.getEnum(tag, "Mode", Mode.AUTO);
        timedAttacks = tag.getBoolean("TimedAttacks");
        mappings.clear();
        overrides.clear();
        for (String name : tag.getString("Overrides").split(",")) try { overrides.add(State.valueOf(name)); } catch (IllegalArgumentException ignored) { }
        CompoundTag values = tag.getCompound("Mappings");
        for (State state : State.values()) {
            String value = values.getString(state.name());
            if (!value.isEmpty() && value.length() <= 256) mappings.put(state, value);
        }
        attacks.load(tag.getCompound("AttackList"));
        // Before attack lists the editor kept detected suggestions and explicit choices in the
        // same map. Only a user override (or an old explicit mapping) becomes a list of one.
        String previous = mappings.get(State.ATTACK);
        if (!tag.contains("AttackList") && previous != null && !previous.equals("-")
                && (overrides.contains(State.ATTACK) || mode == Mode.MAPPED || !tag.contains("Overrides"))) {
            attacks.entries.add(new AttackAnimations.Entry(previous));
        }
        attackTicks = NbtUtil.getInt(tag, "AttackTicks", 20, 1, 1200);
        hitTick = NbtUtil.getInt(tag, "HitTick", -1, -1, 1199);
        discoveredHitTick = NbtUtil.getInt(tag, "DiscoveredHitTick", attackTicks / 2, 0, 1199);
        walkRate = NbtUtil.getFloat(tag, "WalkRate", 1, 0.05F, 10);
        nativeHitTick = NbtUtil.getInt(tag, "NativeHitTick", -1, -1, 1199);
        nativeAttackTicks = NbtUtil.getInt(tag, "NativeAttackTicks", 0, 0, 1200);
        wardenSonicBoom = tag.getBoolean("WardenSonicBoom");
    }

    public static String key(State state) { return state.name().toLowerCase(Locale.ROOT); }
}
