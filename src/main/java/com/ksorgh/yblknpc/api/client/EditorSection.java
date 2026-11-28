package com.ksorgh.yblknpc.api.client;

import net.minecraft.resources.ResourceLocation;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;

/**
 * A block of an addon's own settings and buttons on an existing tab of the NPC editor, above or below the tab's own
 * settings. Its rows take their labels from {@code gui.<namespace>.<path>.<key>} (and {@code .tooltip}) of its id.
 */
public interface EditorSection {
    enum Placement { TOP, BOTTOM }

    /** Names the section; also the base of its translation keys. */
    ResourceLocation id();

    default Placement placement() {
        return Placement.BOTTOM;
    }

    void build(EditorContext context, UiForm form);

    /**
     * True to show the tab's own settings read-only, e.g. while they come from somewhere else. Tabs that support it:
     * "trading" (the offers).
     */
    default boolean locksTab(EditorContext context) {
        return false;
    }
}
