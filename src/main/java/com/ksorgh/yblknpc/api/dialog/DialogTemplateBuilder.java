package com.ksorgh.yblknpc.api.dialog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/**
 * Builds a dialog template: lines of the NPC, each with answers. The first line added is where the conversation
 * starts unless an entry point ({@link Line#startsWhen}) picks another. Everything is made the way the simple dialog
 * editor makes it, so the result can be edited there.
 */
public interface DialogTemplateBuilder {
    /** Adds a line; {@code id} must be unique in the dialog ([A-Za-z0-9_-]), {@code textKey} is a translation key. */
    Line line(String id, String textKey);

    interface Line {
        String id();

        /** Adds an answer; by default it ends the conversation. */
        Answer answer(String textKey);

        /** The conversation begins at this line while the condition holds for the player. */
        Line startsWhen(ResourceLocation condition);
    }

    interface Answer {
        /** Goes on to another line. */
        Answer next(Line line);

        /** Opens the NPC's trades. */
        Answer trade();

        /** Runs a registered dialog action with its default settings. */
        Answer action(ResourceLocation action);

        /** Runs a registered dialog action with these settings (merged over the defaults). */
        Answer action(ResourceLocation action, CompoundTag params);

        /** The answer is shown only while the condition holds. */
        Answer showIf(ResourceLocation condition);

        /** The answer is shown only while the condition does not hold. */
        Answer showUnless(ResourceLocation condition);
    }
}
