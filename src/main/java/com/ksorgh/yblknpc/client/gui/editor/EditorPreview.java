package com.ksorgh.yblknpc.client.gui.editor;

import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.entity.NpcEntity;

/** Puts the not yet saved state of the editor onto the client-only preview NPC. */
public final class EditorPreview {
    private EditorPreview() {
    }

    public static void apply(NpcEntity preview, EditorSession session) {
        AppearanceData appearance = session.get(NpcSections.APPEARANCE);
        if (appearance != null && !appearance.toTag().equals(preview.appearance().toTag())) {
            preview.setAppearance(appearance);
        }
    }
}
