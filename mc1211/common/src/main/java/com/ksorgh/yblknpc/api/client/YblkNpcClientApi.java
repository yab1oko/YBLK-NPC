package com.ksorgh.yblknpc.api.client;

import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.api.journal.JournalEntry;
import com.ksorgh.yblknpc.api.role.RoleSettings;
import com.ksorgh.yblknpc.api.role.RoleType;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.ClientJournal;
import com.ksorgh.yblknpc.client.gui.editor.EditorExtensions;

import java.util.List;

/**
 * Client-side part of the API: the NPC editor's extensions and the local player's journal. Register editor extensions
 * in {@code FMLClientSetupEvent#enqueueWork}. The interface itself (panels, forms, buttons, themes) is YBLK NPC's
 * framework in {@code com.ksorgh.yblknpc.client.gui.ui}; addon screens built with it follow the selected theme.
 */
public final class YblkNpcClientApi {
    private YblkNpcClientApi() {
    }

    /** The settings of an addon role on the Role tab. */
    public static <S extends RoleSettings> void registerRoleEditor(RoleType<S> role, RoleEditor<S> editor) {
        EditorExtensions.registerRoleEditor(role, editor);
    }

    /**
     * Adds a section to a tab of the NPC editor. Tab ids are the section ids of {@link com.ksorgh.yblknpc.data.NpcSections}:
     * appearance, stats, inventory, behavior, combat, drops, trading, dialogs, quests, role, faction, spawn, scripts.
     */
    public static void addEditorSection(String tabId, EditorSection section) {
        EditorExtensions.addSection(tabId, section);
    }

    /** The local player's journal entries of addons, as last sent by the server. */
    public static List<JournalEntry> journalEntries() {
        return ClientJournal.all();
    }

    /** The journal entry the local player tracks, if an addon's entry is tracked and still active. */
    @Nullable
    public static JournalEntry trackedJournalEntry() {
        return ClientJournal.tracked();
    }

    /** The id of whatever the local player tracks (a quest or an entry); empty for nothing. */
    public static String trackedId() {
        return ClientFactions.player().trackedQuest();
    }

    /** Whether the player shows the tracker on the screen (the journal's switch). */
    public static boolean trackerShown() {
        return ClientFactions.player().questHud();
    }
}
