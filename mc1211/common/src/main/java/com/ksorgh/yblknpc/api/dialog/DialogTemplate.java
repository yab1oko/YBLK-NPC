package com.ksorgh.yblknpc.api.dialog;

import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

/**
 * A ready-made dialog offered in the dialog editor's "new dialog" template list, after YBLK NPC's own templates. Its
 * texts are translation keys: a dialog made in the editor gets them in the editing player's language (like the
 * built-in templates); a dialog made on the server ({@link DialogApi#createDialog}) keeps the keys, so every player
 * reads it in their own language.
 *
 * @param labelKey   name in the template list ({@code labelKey + ".tooltip"} explains it)
 * @param content    adds the lines and answers
 */
public record DialogTemplate(ResourceLocation id, String labelKey, Consumer<DialogTemplateBuilder> content) {
}
