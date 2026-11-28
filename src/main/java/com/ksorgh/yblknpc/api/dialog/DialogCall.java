package com.ksorgh.yblknpc.api.dialog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.entity.NpcEntity;

/**
 * One run of an addon's dialog action or one check of its condition, on the server. Actions and conditions also run
 * outside dialogs (NPC scripts, quest rewards, resource givers), so the player or the NPC may be missing.
 */
public final class DialogCall {
    private final CompoundTag params;
    private final ActionContext context;

    DialogCall(CompoundTag params, ActionContext context) {
        this.params = params;
        this.context = context;
    }

    @Nullable
    public ServerPlayer player() {
        return context.player();
    }

    /** The NPC the player talks to. */
    @Nullable
    public NpcEntity npc() {
        return context.npc();
    }

    public ServerLevel level() {
        return context.level();
    }

    /** The action's or condition's settings, by {@link DialogParam#key()}. */
    public CompoundTag params() {
        return params;
    }

    /** Ends the conversation after this answer, e.g. because the action opened a screen of its own. */
    public void closeDialog() {
        context.closeDialog();
    }

    /** Event values: in dialogs "dialog", "node" and "option". */
    @Nullable
    public String value(String key) {
        return context.value(key);
    }
}
