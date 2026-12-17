package com.ksorgh.yblknpc.entity;

import net.minecraft.nbt.CompoundTag;

public class NpcPathState {
    public int index;
    public int direction = 1;
    public boolean finished;
    /** Ticks still to wait at the current point; -1 while walking. Kept so a fight does not restart the wait. */
    public int waitLeft = -1;

    public void reset() {
        index = 0;
        direction = 1;
        finished = false;
        waitLeft = -1;
    }

    CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Index", index);
        tag.putInt("Direction", direction);
        tag.putBoolean("Finished", finished);
        tag.putInt("WaitLeft", waitLeft);
        return tag;
    }

    void load(CompoundTag tag) {
        index = Math.max(0, tag.getInt("Index"));
        direction = tag.getInt("Direction") < 0 ? -1 : 1;
        finished = tag.getBoolean("Finished");
        waitLeft = tag.contains("WaitLeft") ? Math.max(-1, tag.getInt("WaitLeft")) : -1;
    }
}
