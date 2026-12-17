package com.ksorgh.yblknpc.client.gui.editor;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.util.Lang;

/** One tab of the NPC editor. Tabs build their widgets into the scrolling content area on every switch. */
public abstract class EditorTab {
    private final String id;
    private final ItemStack icon;

    protected EditorTab(String id, ItemStack icon) {
        this.id = id;
        this.icon = icon;
    }

    /** Section id of the data this tab edits; also the translation path of its title. */
    public String id() {
        return id;
    }

    public ItemStack icon() {
        return icon;
    }

    public Component title() {
        return Lang.gui("editor.tab." + id);
    }

    public abstract void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width);

    /** Called before the editor sends a save in which this tab's section is dirty. */
    public void onSave(NpcEditorScreen editor) {
    }

    /** Files dropped onto the game window while this tab is open; true if they were used. */
    public boolean onFilesDropped(NpcEditorScreen editor, java.util.List<java.nio.file.Path> files) {
        return false;
    }

    /** A form whose changes mark this tab's section dirty. */
    protected UiForm form(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        return new UiForm(content, "editor." + id, x, y, width).onChange(() -> editor.markDirty(id));
    }
}
