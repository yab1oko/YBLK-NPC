package com.ksorgh.yblknpc.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.api.journal.JournalEntry;

import java.util.ArrayList;
import java.util.List;

/** The local player's journal entries of addons, as last sent by the server. */
public final class ClientJournal {
    private static final List<JournalEntry> ENTRIES = new ArrayList<>();
    private static int version;

    private ClientJournal() {
    }

    public static void onSync(CompoundTag tag) {
        ENTRIES.clear();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            JournalEntry entry = JournalEntry.load(list.getCompound(i));
            if (entry != null) {
                ENTRIES.add(entry);
            }
        }
        version++;
    }

    public static void clear() {
        ENTRIES.clear();
        version++;
    }

    /** Changes whenever new entries arrive, so open screens can refresh. */
    public static int version() {
        return version;
    }

    public static List<JournalEntry> all() {
        return List.copyOf(ENTRIES);
    }

    /** Active entries, or finished ones (completed and failed). */
    public static List<JournalEntry> list(boolean finished) {
        List<JournalEntry> result = new ArrayList<>();
        for (JournalEntry entry : ENTRIES) {
            if (entry.isActive() != finished) {
                result.add(entry);
            }
        }
        return result;
    }

    @Nullable
    public static JournalEntry get(String id) {
        for (JournalEntry entry : ENTRIES) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    /** The entry shown on the HUD: the tracked one if it is still active. */
    @Nullable
    public static JournalEntry tracked() {
        JournalEntry entry = get(ClientFactions.player().trackedQuest());
        return entry != null && entry.isActive() ? entry : null;
    }
}
