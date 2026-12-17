package com.ksorgh.yblknpc.script;

import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.network.NbtTransfer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/** A rule owns its motion. Each key stores travel time followed by six XYZ rotations in degrees. */
public final class MotionClip {
    public static final String CHANNEL = "actor_motion";
    public static final String ACTION = "play_animation";
    public static final int LIMIT = 16;
    public static final int RETURN = 5;
    public static final int SIZE = 19;
    public static final String[] PRESETS = {"wave", "bow", "nod", "point", "cheer", "shrug",
            "talk", "explain", "listen", "ponder", "watch", "wait", "walk", "stride"};
    public final List<int[]> keys = new ArrayList<>();
    public String name = "custom";
    public int repeats = 1;

    private MotionClip() {}

    private void key(int ticks, int... pairs) {
        int[] pose = new int[SIZE];
        pose[0] = ticks;
        for (int i = 0; i < pairs.length; i += 2) pose[pairs[i]] = pairs[i+1];
        keys.add(pose);
    }

    public static MotionClip preset(String id) {
        var clip = new MotionClip();
        clip.name = id;
        // Head, torso, right arm, left arm, right leg, left leg.
        switch (id) {
            case "talk" -> {
                // Three beats with a short hesitation. The eyes lead the change of hand.
                clip.key(7, 1, -4, 2, 6, 5, 3, 7, -24, 9, 9);
                clip.key(6, 1, 6, 2, 4, 4, 4, 5, 6, 7, -56, 8, -9, 9, 14);
                clip.key(7, 1, 2, 3, -3, 5, 4, 7, -32, 9, 10);
                clip.key(5, 1, 5, 2, -5, 7, -43, 9, 7);
                clip.key(10, 1, -3, 2, -8, 3, 4, 5, -4, 7, -9, 10, -21, 12, -9);
                clip.key(7, 1, 6, 3, 3, 4, 3, 5, -6, 10, -49, 11, 6, 12, -13);
                clip.key(10, 1, 2, 10, -18, 12, -7);
                clip.key(8);
            }
            case "explain" -> {
                clip.key(8, 2, 18, 3, -4, 5, 6, 7, -32, 9, 18);
                clip.key(10, 1, -6, 2, 27, 5, 14, 7, -82, 8, 29, 9, 15, 10, -12);
                clip.key(9, 2, 3, 5, 9, 7, -74, 8, 25, 9, 12, 10, -16);
                clip.key(7, 1, 5, 4, 4, 7, -54, 8, -9, 10, -57, 11, 9);
                clip.key(9, 1, -5, 3, 3, 7, -51, 8, 17, 9, 23, 10, -53, 11, -18, 12, -24);
                clip.key(10, 1, 4, 7, -44, 9, 22, 10, -46, 12, -23);
                clip.key(12);
            }
            case "listen" -> {
                clip.key(10, 1, -4, 2, 7, 3, 10, 4, 4, 5, 4, 7, 6, 10, 9);
                clip.key(17, 2, 4, 3, 7, 4, 6, 5, 4, 7, 9, 10, 11);
                clip.key(6, 1, 16, 3, 4, 4, 8, 7, 6, 10, 8);
                clip.key(7, 1, -3, 3, 3, 4, 5, 7, 8, 10, 6);
                clip.key(6, 1, 10, 4, 5, 7, 7, 10, 6);
                clip.key(11);
            }
            case "ponder" -> {
                clip.key(10, 1, 12, 2, -10, 3, 3, 5, 5, 7, -48, 8, -14);
                clip.key(8, 1, 17, 2, 4, 3, 5, 4, 5, 7, -91, 8, -44, 9, -4, 10, 9);
                clip.key(21, 1, 12, 2, 9, 3, 5, 4, 4, 7, -95, 8, -42, 9, -4, 10, 8);
                clip.key(9, 1, -9, 2, 20, 5, 5, 7, -75, 8, -25, 10, 4);
                clip.key(14);
            }
            case "watch" -> {
                clip.key(9, 2, -33, 5, -6, 7, 4, 10, -8);
                clip.key(14, 1, -9, 2, -52, 5, -21, 7, 14, 10, -12, 12, -4);
                clip.key(10, 1, 2, 2, -40, 5, -18, 7, 12, 10, -10);
                clip.key(14, 1, -4, 2, 22, 5, 5, 7, -7, 10, 3);
                clip.key(12, 1, -7, 2, 48, 5, 18, 7, -13, 10, 10);
                clip.key(18, 1, 4, 2, 37, 5, 16, 7, -10, 10, 8);
                clip.key(15);
            }
            case "wait" -> {
                clip.key(12, 1, 4, 2, -9, 3, -4, 5, -5, 6, -7, 7, 7, 10, -6, 13, -9, 15, 6);
                clip.key(14, 1, 9, 2, -13, 6, -6, 7, 8, 10, -7, 13, -8, 15, 5);
                clip.key(6, 1, 6, 6, -5, 7, 6, 10, -4, 13, -17, 15, 6);
                clip.key(7, 1, 3, 6, -3, 13, -4);
                clip.key(13, 1, -6, 2, 12, 3, 4, 5, 6, 6, 6, 7, -7, 10, 8, 16, -9, 18, -5);
                clip.key(13, 1, -3, 2, 6, 6, 5, 7, -4, 10, 6, 16, -6, 18, -4);
                clip.key(11);
            }
            case "stride" -> {
                clip.key(5, 1, 2, 4, 5, 5, -8, 6, -3, 7, 33, 10, -33, 13, -43, 16, 43);
                clip.key(10, 1, 2, 4, 5, 5, 8, 6, 3, 7, -33, 10, 33, 13, 43, 16, -43);
                clip.repeats = 4;
            }
            case "walk" -> {
                // The implicit return crosses neutral at full speed on repeats.
                clip.key(5, 3, -2, 5, -5, 6, -2, 7, 23, 10, -23, 13, -32, 16, 32);
                clip.key(10, 3, 2, 5, 5, 6, 2, 7, -23, 10, 23, 13, 32, 16, -32);
                clip.repeats = 4;
            }
            case "bow" -> {
                clip.key(9, 1, 38, 4, 33, 7, 9, 10, 9, 9, 7, 12, -7);
                clip.key(11, 1, 42, 4, 34, 7, 10, 10, 10, 9, 7, 12, -7);
                clip.key(10);
            }
            case "nod" -> {
                clip.key(4, 1, -7);
                clip.key(5, 1, 26);
                clip.key(5, 1, -4);
                clip.key(4, 1, 16);
                clip.key(5);
            }
            case "point" -> {
                clip.key(6, 2, -15, 5, -12, 7, -93, 8, -9);
                clip.key(20, 2, -15, 5, -12, 7, -91, 8, -9);
                clip.key(7);
            }
            case "cheer" -> {
                clip.key(6, 1, -12, 7, -158, 9, -28, 10, -158, 12, 28, 15, 8, 18, -8);
                clip.key(5, 7, -125, 9, -16, 10, -125, 12, 16);
                clip.key(6, 1, -14, 7, -163, 9, -24, 10, -163, 12, 24, 15, 8, 18, -8);
                clip.key(10, 1, -8, 7, -156, 9, -26, 10, -156, 12, 26);
                clip.key(7);
            }
            case "shrug" -> {
                clip.key(7, 3, 12, 7, -35, 9, 52, 10, -35, 12, -52);
                clip.key(12, 3, 8, 7, -32, 9, 48, 10, -32, 12, -48);
                clip.key(6);
            }
            default -> {
                clip.name = "wave";
                clip.key(7, 3, -6, 7, -150, 9, -24);
                clip.key(6, 3, -6, 7, -156, 9, -53);
                clip.key(6, 3, -3, 7, -152, 9, -15);
                clip.key(6, 3, -5, 7, -156, 9, -48);
                clip.key(6, 7, -150, 9, -19);
                clip.key(8);
            }
        }
        return clip;
    }

    public static boolean gait(String name) {
        return "walk".equals(name) || "stride".equals(name);
    }

    public static MotionClip read(CompoundTag tag) {
        var clip = new MotionClip();
        var list = tag.getList("Frames", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < Math.min(list.size(), LIMIT); i++) {
            if (!(list.get(i) instanceof IntArrayTag key) || key.size() != SIZE) continue;
            int[] pose = key.getAsIntArray().clone();
            pose[0] = Mth.clamp(pose[0], 1, 80);
            for (int j = 1; j < SIZE; j++) pose[j] = Mth.clamp(pose[j], -180, 180);
            clip.keys.add(pose);
        }
        String id = tag.getString("Preset");
        if (clip.keys.isEmpty()) clip = preset(id);
        else if (List.of(PRESETS).contains(id)) clip.name = id;
        if (tag.contains("Repeats")) clip.repeats = Mth.clamp(tag.getInt("Repeats"), 1, 8);
        return clip;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        var list = new ListTag();
        for (int[] key : keys) list.add(new IntArrayTag(key.clone()));
        tag.put("Frames", list);
        tag.putString("Preset", name);
        tag.putInt("Repeats", repeats);
        return tag;
    }

    public int cycle() {
        int ticks = RETURN;
        for (int[] key : keys) ticks += key[0];
        return ticks;
    }

    /** The first and last segment blend with the actor's underlying pose. */
    public float[] sample(float time) {
        float[] out = new float[SIZE];
        if (time < 0 || time >= cycle() * repeats) return out;
        time %= cycle();
        int[] previous = null;
        for (int i = 0; i <= keys.size(); i++) {
            int[] next = i == keys.size() ? null : keys.get(i);
            int length = next == null ? RETURN : next[0];
            if (time <= length) {
                float t = time / length;
                float mix = t * t * (3 - 2 * t);
                if (gait(name)) {
                    if (previous == null) mix = Mth.sin(t * Mth.HALF_PI);
                    else if (next == null) mix = 1 - Mth.cos(t * Mth.HALF_PI);
                    else mix = .5F - .5F * Mth.cos(t * Mth.PI);
                }
                for (int j = 1; j < SIZE; j++)
                    out[j] = Mth.lerp(mix, previous == null ? 0 : previous[j], next == null ? 0 : next[j]);
                return out;
            }
            time -= length;
            previous = next;
        }
        return out;
    }

    public static void play(CompoundTag action, ActionContext context) {
        LivingEntity actor = action.getBoolean("Player") ? context.player() : context.npc();
        if (actor == null || !actor.isAlive() || actor.level() != context.level()) return;
        var clip = read(action.getCompound("Motion"));
        if (actor == context.npc()) context.npc().interruptMotion(clip.cycle() * clip.repeats);
        var packet = clip.write();
        packet.putInt("Actor", actor.getId());
        packet.putUUID("ActorUuid", actor.getUUID());
        for (var viewer : context.level().players()) {
            if (actor.distanceToSqr(viewer) <= 96 * 96 && !actor.isInvisibleTo(viewer))
                NbtTransfer.sendToPlayer(viewer, CHANNEL, packet);
        }
    }
}
