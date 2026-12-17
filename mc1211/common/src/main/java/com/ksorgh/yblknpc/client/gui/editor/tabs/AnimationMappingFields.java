package com.ksorgh.yblknpc.client.gui.editor.tabs;

import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.model.ModelAnimationPlayer;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.ModelAnimationData.State;
import com.ksorgh.yblknpc.model.ModelDefinition;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Both Appearance and the preview screen edit the same per-NPC state mappings. */
public final class AnimationMappingFields {
    private AnimationMappingFields() { }

    public static void add(UiForm form, AppearanceData data, ModelDefinition model, List<State> states,
                           Consumer<State> onSelect) {
        List<String> options = new ArrayList<>();
        options.add("");
        options.add("-");
        options.addAll(model.animations.keySet());
        for (State state : states) {
            String guess = ModelAnimationPlayer.auto(model, data.profile, state);
            form.dropdown("state." + com.ksorgh.yblknpc.data.ModelAnimationData.key(state), () -> options,
                    name -> name.isEmpty() ? Lang.gui("models.auto", guess.isEmpty() ? Lang.gui("common.none") : guess)
                            : name.equals("-") ? Lang.gui("common.none") : Component.literal(name),
                    () -> selected(data, model, state),
                    name -> {
                        if (name.isEmpty()) {
                            data.animations.mappings.remove(state);
                            data.animations.overrides.remove(state);
                        } else {
                            data.animations.mappings.put(state, name);
                            data.animations.overrides.add(state);
                        }
                        if (state == State.ATTACK) {
                            data.animations.attacks.entries.clear();
                            if (!name.isEmpty() && !name.equals("-"))
                                data.animations.attacks.entries.add(new com.ksorgh.yblknpc.data.AttackAnimations.Entry(name));
                            ModelSettingsEditor.timing(data, model);
                        }
                        onSelect.accept(state);
                    }).popupWidth(Math.max(230, form.width()));
        }
    }

    private static String selected(AppearanceData data, ModelDefinition model, State state) {
        if (!ModelAnimationPlayer.hasOverride(data.animations, model, state)) return "";
        String saved = data.animations.mappings.getOrDefault(state, "");
        return saved.equals("-") || model.animations.containsKey(saved) ? saved : "";
    }
}
