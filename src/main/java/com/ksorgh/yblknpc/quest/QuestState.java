package com.ksorgh.yblknpc.quest;

import java.util.Locale;

/** Where a player stands with a quest. */
public enum QuestState {
    NOT_STARTED, ACTIVE, READY, COMPLETED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static QuestState byId(String id) {
        for (QuestState state : values()) {
            if (state.id().equals(id)) {
                return state;
            }
        }
        return NOT_STARTED;
    }
}
