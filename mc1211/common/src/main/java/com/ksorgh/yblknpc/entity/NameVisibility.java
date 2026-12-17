package com.ksorgh.yblknpc.entity;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/** When the name tag above an NPC is rendered. */
public enum NameVisibility implements StringRepresentable {
    ALWAYS("always"),
    HOVER("hover"),
    NEVER("never");

    private static final NameVisibility[] VALUES = values();

    private final String serializedName;

    NameVisibility(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public Component getDisplayName() {
        return Component.translatable("gui.yblk_npc.name_visibility." + serializedName);
    }

    public static NameVisibility byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : ALWAYS;
    }

    public static NameVisibility byName(String name) {
        for (NameVisibility visibility : VALUES) {
            if (visibility.serializedName.equals(name)) {
                return visibility;
            }
        }
        return ALWAYS;
    }
}
