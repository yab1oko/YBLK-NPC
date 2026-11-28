package com.ksorgh.yblknpc.faction;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import com.ksorgh.yblknpc.util.Lang;

import java.util.Locale;

/** How one faction treats another. */
public enum Relation implements StringRepresentable {
    ALLY, NEUTRAL, ENEMY;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component displayName() {
        return Lang.gui("faction.relation." + getSerializedName());
    }

    public int color() {
        return switch (this) {
            case ALLY -> 0x3FB950;
            case NEUTRAL -> 0x9BA3AF;
            case ENEMY -> 0xE5534B;
        };
    }

    public static Relation byName(String name) {
        for (Relation relation : values()) {
            if (relation.getSerializedName().equalsIgnoreCase(name)) {
                return relation;
            }
        }
        return NEUTRAL;
    }
}
