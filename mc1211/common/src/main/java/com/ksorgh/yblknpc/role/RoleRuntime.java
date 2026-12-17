package com.ksorgh.yblknpc.role;

import org.jetbrains.annotations.Nullable;

/** Per-NPC role state that is not saved: the bard's current song. */
public final class RoleRuntime {
    public long songStarted = -1;
    /** Sound id of the song being played. */
    @Nullable
    public String song;
}
