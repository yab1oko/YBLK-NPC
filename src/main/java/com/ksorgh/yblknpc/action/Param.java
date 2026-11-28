package com.ksorgh.yblknpc.action;

import org.jetbrains.annotations.Nullable;

/**
 * One configurable parameter of an action or condition. The kind tells the editor which widget to show;
 * the value is stored in the action's compound under {@link #key()}. Parameters of addons bring their own translation
 * key for the label ({@code <labelKey>.tooltip} for the tooltip); YBLK NPC's own use {@code gui.yblk_npc.param.<key>}.
 */
public record Param(String key, Kind kind, Object defaultValue, @Nullable String labelKey) {
    public enum Kind {
        TEXT, NUMBER, INTEGER, BOOLEAN, ITEM, FACTION, TIER, COMPARE, OPERATION, QUEST, QUEST_STATE, DIALOG, SOUND, DIMENSION,
        SCRIPT, ENTITY_TYPE
    }

    public Param(String key, Kind kind, Object defaultValue) {
        this(key, kind, defaultValue, null);
    }

    public static Param text(String key, String value) {
        return new Param(key, Kind.TEXT, value);
    }

    public static Param number(String key, double value) {
        return new Param(key, Kind.NUMBER, value);
    }

    public static Param integer(String key, int value) {
        return new Param(key, Kind.INTEGER, value);
    }

    public static Param bool(String key, boolean value) {
        return new Param(key, Kind.BOOLEAN, value);
    }

    public static Param of(String key, Kind kind) {
        return new Param(key, kind, switch (kind) {
            case NUMBER -> 0.0;
            case INTEGER -> 0;
            case BOOLEAN -> false;
            case COMPARE -> ">=";
            case OPERATION -> "set";
            case TIER -> "neutral";
            case FACTION -> "neutral";
            case QUEST_STATE -> "active";
            case DIMENSION -> "minecraft:overworld";
            default -> "";
        });
    }
}
