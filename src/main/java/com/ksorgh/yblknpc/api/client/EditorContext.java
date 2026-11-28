package com.ksorgh.yblknpc.api.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiHost;
import com.ksorgh.yblknpc.data.SectionData;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.UUID;

/**
 * The NPC editor as an addon's editor section or role editor sees it: the NPC being edited, the editor's working copy
 * of its settings (sections are named by {@link com.ksorgh.yblknpc.data.NpcSections} ids, e.g. "trading", or by an
 * addon section's id), and the interface to add widgets, popups and notices to. Client side only.
 */
public interface EditorContext {
    /** Network id of the edited NPC. */
    int entityId();

    UUID npcUuid();

    /** The live NPC on the client, if it is loaded. */
    @Nullable
    NpcEntity entity();

    /** The editor's working copy of a section; changes are sent when the player saves. */
    <T extends SectionData> T section(String sectionId);

    /** Marks a section changed, so the next save sends it. */
    void markDirty(String sectionId);

    boolean isDirty(String sectionId);

    /** Replaces the working copy of a section with data from the server without marking it changed, then rebuilds. */
    void reload(String sectionId, CompoundTag data);

    /** Builds the current tab again, keeping the scroll position (e.g. after a list grew). */
    void rebuild();

    /** Popups, notices ({@link UiHost#toast}) and focus. */
    UiHost ui();

    /** The scrolling area the tab is built into. */
    UiContainer content();

    /** Data the server sent with the editor ({@link com.ksorgh.yblknpc.api.YblkNpcApi#addEditorContext}). */
    CompoundTag serverContext();

    /** The editor screen, e.g. as the parent of a screen opened from a section. */
    Screen screen();
}
