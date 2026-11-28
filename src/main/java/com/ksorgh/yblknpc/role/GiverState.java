package com.ksorgh.yblknpc.role;

import net.minecraft.nbt.CompoundTag;

/** What a resource giver remembers for everyone: when it last gave something, and how much it has left. */
public final class GiverState {
    /** Last time anyone received something: real time (epoch millis) and game time (ticks); 0 = never. */
    public long lastReal;
    public long lastGame;
    /** The game day of the last gift, for the daily reset in game time. */
    public long lastDay;
    /** Gifts left in stock; -1 = full (not counted yet). */
    public int stockLeft = -1;
    /** When stock was last added back, in the giver's clock (millis or ticks). */
    public long lastRestock;

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("LastReal", lastReal);
        tag.putLong("LastGame", lastGame);
        tag.putLong("LastDay", lastDay);
        tag.putInt("StockLeft", stockLeft);
        tag.putLong("LastRestock", lastRestock);
        return tag;
    }

    public static GiverState load(CompoundTag tag) {
        GiverState state = new GiverState();
        state.lastReal = tag.getLong("LastReal");
        state.lastGame = tag.getLong("LastGame");
        state.lastDay = tag.getLong("LastDay");
        state.stockLeft = tag.contains("StockLeft") ? Math.max(-1, tag.getInt("StockLeft")) : -1;
        state.lastRestock = tag.getLong("LastRestock");
        return state;
    }
}
