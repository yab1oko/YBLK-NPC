package com.ksorgh.yblknpc.client.gui.editor;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import com.ksorgh.yblknpc.api.client.EditorContext;
import com.ksorgh.yblknpc.api.client.EditorSection;
import com.ksorgh.yblknpc.api.client.RoleEditor;
import com.ksorgh.yblknpc.api.role.RoleSettings;
import com.ksorgh.yblknpc.api.role.RoleType;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.data.RoleData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What addons add to the NPC editor: sections on existing tabs and the settings of their roles. With none registered
 * the editor looks and works exactly as without addons.
 */
public final class EditorExtensions {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<String, List<EditorSection>> SECTIONS = new LinkedHashMap<>();
    private static final Map<ResourceLocation, RoleEditor<?>> ROLE_EDITORS = new HashMap<>();

    private EditorExtensions() {
    }

    public static synchronized void addSection(String tabId, EditorSection section) {
        SECTIONS.computeIfAbsent(tabId, id -> new ArrayList<>()).add(section);
    }

    public static synchronized <S extends RoleSettings> void registerRoleEditor(RoleType<S> role, RoleEditor<S> editor) {
        ROLE_EDITORS.put(role.id(), editor);
    }

    private static synchronized List<EditorSection> sections(String tabId) {
        return List.copyOf(SECTIONS.getOrDefault(tabId, List.of()));
    }

    /** Builds the tab's sections with the placement from {@code y}; returns where the tab's content continues. */
    static int build(NpcEditorScreen editor, String tabId, EditorSection.Placement placement, UiContainer target, int x, int y, int width) {
        int cursor = y;
        for (EditorSection section : sections(tabId)) {
            if (section.placement() != placement) {
                continue;
            }
            ResourceLocation id = section.id();
            UiForm form = new UiForm(target, "editor." + tabId, x, cursor, width)
                    .keys("gui." + id.getNamespace() + "." + id.getPath() + ".")
                    .onChange(() -> editor.markDirty(tabId));
            try {
                section.build(editor.context(target), form);
            } catch (RuntimeException e) {
                LOGGER.error("Editor section {} failed to build", id, e);
            }
            cursor = form.y() + (placement == EditorSection.Placement.TOP ? 6 : 0);
        }
        return cursor;
    }

    /** Whether a section shows the tab's own settings read-only. */
    public static boolean locked(NpcEditorScreen editor, String tabId) {
        EditorContext context = editor.context(null);
        for (EditorSection section : sections(tabId)) {
            if (section.locksTab(context)) {
                return true;
            }
        }
        return false;
    }

    /** The settings of an addon role; false if the role has no editor on this client. */
    public static <S extends RoleSettings> boolean buildRole(NpcEditorScreen editor, UiContainer target, UiForm form, RoleData data,
                                                             RoleType<S> role, Runnable dirty) {
        RoleEditor<S> roleEditor = roleEditor(role);
        if (roleEditor == null) {
            return false;
        }
        try {
            roleEditor.build(editor.context(target), form, data.settings(role), dirty);
        } catch (RuntimeException e) {
            LOGGER.error("Role editor of {} failed to build", role.id(), e);
        }
        return true;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    private static synchronized <S extends RoleSettings> RoleEditor<S> roleEditor(RoleType<S> role) {
        return (RoleEditor<S>) ROLE_EDITORS.get(role.id());
    }
}
