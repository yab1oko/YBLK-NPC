package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.script.MotionClip;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/** Only edited clips carry keyframes. Store the names of built-in presets. */
public final class RoutineData implements SectionData {
    public static final List<String> GAITS = List.of("walk", "stride");
    public static final List<String> GESTURES = List.of(MotionClip.PRESETS).stream()
            .filter(id -> !MotionClip.gait(id)).toList();
    private static final List<String> DEFAULT_IDLE = List.of("watch", "wait", "ponder");
    public boolean walking;
    public boolean talking = true;
    public boolean randomIdle;
    public MotionClip walk = MotionClip.preset("walk");
    public MotionClip talk = MotionClip.preset("talk");
    public final List<String> idle = new ArrayList<>(DEFAULT_IDLE);
    public int minPause = 5, maxPause = 12;

    public void enableIdle(boolean enabled) {
        if (enabled && idle.isEmpty()) idle.addAll(DEFAULT_IDLE);
        randomIdle = enabled;
    }

    public boolean idleEnabled() {
        return randomIdle && !idle.isEmpty();
    }

    public int pauseTicks(RandomSource random) {
        return 20 * (minPause + random.nextInt(maxPause - minPause + 1));
    }

    public String pick(RandomSource random, String last) {
        int skip = idle.indexOf(last);
        if (skip < 0 || idle.size() < 2) return idle.get(random.nextInt(idle.size()));
        int next = random.nextInt(idle.size() - 1);
        return idle.get(next < skip ? next : next + 1);
    }

    private static CompoundTag store(MotionClip clip) {
        if ("custom".equals(clip.name)) return clip.write();
        CompoundTag tag = new CompoundTag();
        tag.putString("Preset", clip.name);
        return tag;
    }

    private static MotionClip loadClip(CompoundTag tag, List<String> choices, String fallback) {
        String name = tag.getString("Preset");
        if ("custom".equals(name)) {
            var clip = MotionClip.read(tag);
            if ("custom".equals(clip.name)) return clip;
        }
        return MotionClip.preset(choices.contains(name) ? name : fallback);
    }

    @Override public void save(CompoundTag tag) {
        tag.putBoolean("Walking", walking);
        tag.putBoolean("Talking", talking);
        tag.putBoolean("Random", randomIdle);
        tag.put("Walk", store(walk));
        tag.put("Talk", store(talk));
        tag.put("Idle", NbtUtil.strings(idle));
        tag.putInt("MinPause", minPause);
        tag.putInt("MaxPause", maxPause);
    }

    @Override public void load(CompoundTag tag) {
        walking = tag.getBoolean("Walking");
        talking = NbtUtil.getBool(tag, "Talking", true);
        randomIdle = tag.getBoolean("Random");
        walk = loadClip(tag.getCompound("Walk"), GAITS, "walk");
        talk = loadClip(tag.getCompound("Talk"), GESTURES, "talk");
        minPause = NbtUtil.getInt(tag, "MinPause", 5, 1, 60);
        maxPause = Math.max(minPause, NbtUtil.getInt(tag, "MaxPause", 12, 1, 60));
        idle.clear();
        var selected = tag.contains("Idle") ? NbtUtil.getStrings(tag, "Idle", GESTURES.size(), 32) : DEFAULT_IDLE;
        for (String id : selected) if (GESTURES.contains(id) && !idle.contains(id)) idle.add(id);
        if (idle.isEmpty()) randomIdle = false;
    }
}
