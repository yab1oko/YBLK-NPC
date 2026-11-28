package com.ksorgh.yblknpc.action;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * Who and where an action or condition is evaluated for: the level, usually an NPC and usually a player,
 * plus event values (the damage taken, the chosen dialog option…) readable as {@code {event:name}} in texts.
 */
public final class ActionContext {
    private final ServerLevel level;
    @Nullable
    private final NpcEntity npc;
    @Nullable
    private final ServerPlayer player;
    private final Map<String, String> values = new HashMap<>();
    private boolean cancelled;
    private boolean dialogClosed;

    public ActionContext(ServerLevel level, @Nullable NpcEntity npc, @Nullable ServerPlayer player) {
        this.level = level;
        this.npc = npc;
        this.player = player;
    }

    public static ActionContext of(NpcEntity npc, @Nullable ServerPlayer player) {
        return new ActionContext((ServerLevel) npc.level(), npc, player);
    }

    public static ActionContext of(ServerPlayer player) {
        return new ActionContext(player.serverLevel(), null, player);
    }

    public ServerLevel level() {
        return level;
    }

    @Nullable
    public NpcEntity npc() {
        return npc;
    }

    @Nullable
    public ServerPlayer player() {
        return player;
    }

    public ActionContext with(String key, Object value) {
        values.put(key, String.valueOf(value));
        return this;
    }

    @Nullable
    public String value(String key) {
        return values.get(key);
    }

    public Map<String, String> values() {
        return values;
    }

    /** Set by the "cancel" action: the game's default reaction to the event is skipped. */
    public void cancel() {
        cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    /** Set by the "close dialog" action. */
    public void closeDialog() {
        dialogClosed = true;
    }

    public boolean isDialogClosed() {
        return dialogClosed;
    }
}
