package com.ksorgh.yblknpc.api.journal;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.quest.ExternalJournal;

import java.util.List;

/**
 * Journal entries of addons. A provider lists a player's entries on the server whenever the journal is refreshed: when
 * the player logs in and whenever the addon calls {@link #refresh} after its data changed. Entries are tracked with the
 * journal's own track/untrack button (only one thing is tracked at a time, quest or entry); a tracked entry that is no
 * longer active stops being tracked on the next refresh.
 */
public final class JournalApi {
    @FunctionalInterface
    public interface Provider {
        /** The player's entries, active and finished ones (keep the finished list short). */
        List<JournalEntry> entries(ServerPlayer player);
    }

    public static final JournalApi INSTANCE = new JournalApi();

    private JournalApi() {
    }

    public void registerProvider(ResourceLocation id, Provider provider) {
        ExternalJournal.register(id, provider);
    }

    /** Collects the player's entries from every provider and sends them to the player. */
    public void refresh(ServerPlayer player) {
        ExternalJournal.refresh(player);
    }

    /** Tracks an entry instead of whatever the player tracked. */
    public void track(ServerPlayer player, String entryId) {
        PlayerNpcData.get(player).setTrackedQuest(entryId);
    }

    /** Stops tracking the entry, if it is the tracked one. */
    public void untrack(ServerPlayer player, String entryId) {
        PlayerNpcData data = PlayerNpcData.get(player);
        if (data.trackedQuest().equals(entryId)) {
            data.setTrackedQuest("");
        }
    }

    public boolean isTracked(ServerPlayer player, String entryId) {
        return PlayerNpcData.get(player).trackedQuest().equals(entryId);
    }
}
