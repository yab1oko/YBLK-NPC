package com.ksorgh.yblknpc.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import com.ksorgh.yblknpc.YblkNpc;

/**
 * Translation key scheme: {@code <category>.yblk_npc.<path>}, e.g. {@code gui.yblk_npc.editor.tab.appearance}
 * or {@code message.yblk_npc.no_permission}. Every user-facing string goes through these helpers.
 */
public final class Lang {
    private Lang() {
    }

    public static String key(String category, String path) {
        return category + "." + YblkNpc.MODID + "." + path;
    }

    public static MutableComponent gui(String path, Object... args) {
        return Component.translatable(key("gui", path), args);
    }

    public static MutableComponent msg(String path, Object... args) {
        return Component.translatable(key("message", path), args);
    }

    public static MutableComponent cmd(String path, Object... args) {
        return Component.translatable(key("command", path), args);
    }

    /** A length of time: "2 h 5 min", "5 min 3 s" or "40 s". */
    public static MutableComponent duration(long seconds) {
        seconds = Math.max(0L, seconds);
        long hours = seconds / 3600L;
        long minutes = seconds / 60L % 60L;
        if (hours > 0) {
            return gui("time.hours_minutes", hours, minutes);
        }
        if (minutes > 0) {
            return gui("time.minutes_seconds", minutes, seconds % 60L);
        }
        return gui("time.seconds", seconds);
    }
}
