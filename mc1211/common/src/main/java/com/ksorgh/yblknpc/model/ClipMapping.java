package com.ksorgh.yblknpc.model;
import com.ksorgh.yblknpc.data.ModelAnimationData;
import com.ksorgh.yblknpc.data.ModelAnimationData.State;
import com.ksorgh.yblknpc.data.ModelAnimationProfile;

public final class ClipMapping {
    private ClipMapping() {}
    public static String mapped(ModelAnimationData data,ModelDefinition model,State state) {
        return effective(data, model, null, state);
    }

    public static String auto(ModelDefinition model, ModelAnimationProfile profile, State state) {
        if (model.sourceEntity && state == State.ATTACK && profile != null && !profile.attacks.isEmpty()) {
            String registered = profile.attacks.get(0).animation();
            if (model.animations.containsKey(registered)) return registered;
        }
        return model.guess(state);
    }

    public static boolean hasOverride(ModelAnimationData data, ModelDefinition model, State state) {
        String name = data.mappings.get(state);
        return name != null && (!model.sourceEntity || name.equals("-") || data.overrides.contains(state) || data.mode == ModelAnimationData.Mode.MAPPED)
                && (name.equals("-") || model.animations.containsKey(name));
    }

    public static String effective(ModelAnimationData data, ModelDefinition model, ModelAnimationProfile profile, State state) {
        if (!model.sourceEntity && data.mappings.containsKey(state)) {
            String saved = data.mappings.get(state);
            return model.animations.containsKey(saved) ? saved : "";
        }
        if (hasOverride(data, model, state)) {
            String selected = data.mappings.get(state);
            return selected.equals("-") ? "" : selected;
        }
        return auto(model, profile, state);
    }
}
