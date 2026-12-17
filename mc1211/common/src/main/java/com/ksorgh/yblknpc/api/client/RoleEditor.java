package com.ksorgh.yblknpc.api.client;

import com.ksorgh.yblknpc.api.role.RoleSettings;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;

/**
 * The settings of an addon role on the Role tab, below the role choice. The form's rows take their labels from the
 * translation keys {@code gui.<namespace>.<role path>.<key>} (and {@code .tooltip}), e.g.
 * {@code gui.my_addon.pawnbroker.markup}.
 */
@FunctionalInterface
public interface RoleEditor<S extends RoleSettings> {
    /**
     * @param settings the editor's working copy of the role's settings
     * @param changed  marks the Role tab changed; call it after changing {@code settings} yourself (the form's own
     *                 helpers call it already)
     */
    void build(EditorContext context, UiForm form, S settings, Runnable changed);
}
