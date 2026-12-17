package com.ksorgh.yblknpc.ai.combat.ranged;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;

/**
 * The ranged weapon state of one NPC, owned by the NPC (not by its goal, which is recreated on every edit) and saved
 * with it: when it may fire next, the burst counter and an own reload in progress. Times are game ticks, so the
 * delay keeps counting while the NPC does something else and is stored as "ticks left".
 */
public final class RangedState {
    /** Game time from which the next shot may be fired. */
    public long nextShot;
    public int burst;
    /** Reloading done by the NPC itself (weapons without a reload of their own). */
    public boolean reloading;
    public long nextLoad;
    /** The weapon this state was set up for; another weapon restarts bursts and reloads, never the delay. */
    public String weaponKey = "";
    /** Whatever a handler needs to remember at runtime (not saved). */
    @Nullable
    public Object marker;

    public boolean ready(long now) {
        return now >= nextShot;
    }

    /** Ticks until the next shot is allowed. */
    public long remaining(long now) {
        return Math.max(0L, nextShot - now);
    }

    /** A shot was fired; the next one waits this many ticks. */
    public void fired(long now, int ticks) {
        nextShot = now + Math.max(1, ticks);
    }

    /** After an edit lowered the shot delay, a long wait from the old setting is cut down to it. */
    public void capDelay(long now, int ticks) {
        nextShot = Math.min(nextShot, now + ticks);
    }

    /** A different weapon in hand: bursts and own reloads start over. */
    public void switchTo(String key) {
        weaponKey = key;
        burst = 0;
        reloading = false;
        marker = null;
    }

    public CompoundTag save(long now) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Delay", remaining(now));
        tag.putInt("Burst", burst);
        tag.putBoolean("Reloading", reloading);
        tag.putLong("NextLoad", Math.max(0L, nextLoad - now));
        tag.putString("Weapon", weaponKey);
        return tag;
    }

    public void load(CompoundTag tag, long now) {
        nextShot = now + Math.max(0L, Math.min(tag.getLong("Delay"), 20L * 3600L));
        burst = Math.max(0, tag.getInt("Burst"));
        reloading = tag.getBoolean("Reloading");
        nextLoad = now + Math.max(0L, Math.min(tag.getLong("NextLoad"), 20L * 600L));
        weaponKey = NbtUtil.getString(tag, "Weapon", "", 256);
        marker = null;
    }
}
