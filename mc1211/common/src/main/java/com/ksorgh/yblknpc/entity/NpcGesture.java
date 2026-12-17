package com.ksorgh.yblknpc.entity;

/**
 * Short body animations of the player model, played on cue (e.g. per dialog line). TALK lasts as long as the line
 * it belongs to; the others play once for their own length.
 */
public enum NpcGesture {
    NONE(0),
    TALK(0),
    WAVE(40),
    NOD(24),
    SHAKE_HEAD(28),
    POINT(40),
    BOW(36),
    SHRUG(30),
    THINK(60),
    CHEER(40),
    ANGRY(36);

    private final int ticks;

    NpcGesture(int ticks) {
        this.ticks = ticks;
    }

    /** How long the gesture plays; TALK follows the length of the text being said. */
    public int ticksFor(int textLength) {
        if (this == TALK) {
            return Math.max(30, Math.min(400, 20 + textLength * 20 / 35));
        }
        return ticks;
    }

    public static NpcGesture byId(int id) {
        NpcGesture[] values = values();
        return id >= 0 && id < values.length ? values[id] : NONE;
    }
}
