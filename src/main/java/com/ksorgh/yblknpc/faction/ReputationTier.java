package com.ksorgh.yblknpc.faction;

import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.util.Lang;

import java.util.Locale;

/** Named bands of reputation; the boundaries are set in the server config. */
public enum ReputationTier {
    HATED, UNFRIENDLY, NEUTRAL, FRIENDLY, HONORED;

    public static ReputationTier of(int reputation) {
        return of(reputation, thresholds());
    }

    public static ReputationTier of(int reputation, int[] t) {
        if (reputation <= t[0]) {
            return HATED;
        }
        if (reputation <= t[1]) {
            return UNFRIENDLY;
        }
        if (reputation < t[2]) {
            return NEUTRAL;
        }
        if (reputation < t[3]) {
            return FRIENDLY;
        }
        return HONORED;
    }

    /** Upper bound of Hated, upper bound of Unfriendly, start of Friendly, start of Honored. */
    public static int[] thresholds() {
        try {
            int[] limits = {ServerConfig.HATED_AT.get(), ServerConfig.UNFRIENDLY_AT.get(), ServerConfig.FRIENDLY_AT.get(),
                    ServerConfig.HONORED_AT.get()};
            return limits[0] < limits[1] && (long)limits[1] + 1 < limits[2] && limits[2] < limits[3]
                    ? limits : new int[]{-500, -100, 100, 500};
        } catch (IllegalStateException e) {
            return new int[]{-500, -100, 100, 500};
        }
    }

    /** The lowest reputation that falls into this tier (used as a progress bar origin). */
    public int minimum() {
        return minimum(thresholds());
    }

    public int minimum(int[] t) {
        return switch (this) {
            case HATED -> ReputationRules.MIN;
            case UNFRIENDLY -> t[0] + 1;
            case NEUTRAL -> t[1] + 1;
            case FRIENDLY -> t[2];
            case HONORED -> t[3];
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component displayName() {
        return Lang.gui("reputation.tier." + id());
    }

    public int color() {
        return switch (this) {
            case HATED -> 0xC93C37;
            case UNFRIENDLY -> 0xE08A3C;
            case NEUTRAL -> 0xC9CED6;
            case FRIENDLY -> 0x57C26A;
            case HONORED -> 0x4FB3E8;
        };
    }

    public static ReputationTier byName(String name, ReputationTier fallback) {
        for (ReputationTier tier : values()) {
            if (tier.id().equalsIgnoreCase(name)) {
                return tier;
            }
        }
        return fallback;
    }
}
