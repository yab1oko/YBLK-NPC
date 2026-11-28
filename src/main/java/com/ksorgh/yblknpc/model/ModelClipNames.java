package com.ksorgh.yblknpc.model;

import com.ksorgh.yblknpc.data.ModelAnimationData.State;
import java.util.*;
import java.util.regex.Pattern;

/** Deterministic ordering of real source clips. Lower scores are better. */
public final class ModelClipNames {
    public static final int NO_MATCH = 1_000_000;
    private static final Map<State,List<String>> WORDS = Map.of(
            State.IDLE, List.of("idle", "idle_combat", "sphere_mode_idle", "stand", "rest"),
            State.WALK, List.of("walk_forward", "move_forward", "walk", "walking", "movement", "move", "locomotion", "walk_cycle"),
            State.RUN, List.of("run_forward", "run", "sprint"),
            State.ATTACK, List.of("attack", "melee", "bite", "swing", "slam", "strike", "smash", "punch", "slash"),
            State.RANGED, List.of("shoot", "shooting", "cast", "ranged", "range", "bow", "attack"),
            State.HURT, List.of("hurt", "damage"),
            State.DEATH, List.of("death", "die"),
            State.SWIM, List.of("swim", "swimming"),
            State.FLY, List.of("fly", "flying", "flight"));
    private static final Pattern CAMEL = Pattern.compile("([a-z0-9])([A-Z])");
    private static final Pattern SEPARATOR = Pattern.compile("[^a-z0-9]+");
    private static final Pattern NUMBER = Pattern.compile("_?(\\d+)$");

    private ModelClipNames() {}

    public static int score(State state, String name) {
        String lower = CAMEL.matcher(name).replaceAll("$1_$2").toLowerCase(Locale.ROOT);
        // Bedrock's animation.<model>.<clip> prefix can itself contain words such as "wolf", "walk" or "attack".
        if (lower.startsWith("animation.")) {
            int modelEnd = lower.indexOf('.', "animation.".length());
            if (modelEnd >= 0) lower = lower.substring(modelEnd + 1);
        }
        String key = SEPARATOR.matcher(lower).replaceAll("_");
        var suffix = NUMBER.matcher(key);
        boolean numbered = suffix.find();
        int variant = 0;
        if (numbered) {
            String number = suffix.group(1);
            variant = number.length() > 3 ? 999 : Integer.parseInt(number);
            key = key.substring(0, suffix.start());
        }
        List<String> terms = WORDS.get(state);
        int best = NO_MATCH;
        for (int i = 0; i < terms.size(); i++) {
            String term = terms.get(i);
            int match;
            if (key.equals(term)) match = 0;
            else if (key.endsWith("_" + term)) match = 2000;
            else if (("_" + key + "_").contains("_" + term + "_")) match = 4000;
            else continue;
            int direction = state == State.WALK || state == State.RUN ? directionPenalty(key) : 0;
            best = Math.min(best, match + direction + i * 100 + (numbered ? 1 + Math.min(variant, 98) : 0));
        }
        return best;
    }

    private static int directionPenalty(String key) {
        return key.contains("back") || key.contains("strafe") || key.contains("left") || key.contains("right") ? 10000 : 0;
    }

    public static String choose(State state, Collection<String> names) {
        int best = NO_MATCH;
        String choice = "";
        for (String name : names) {
            int score = score(state, name);
            if (score < best || score == best && score < NO_MATCH && name.compareTo(choice) < 0) {
                best = score;
                choice = name;
            }
        }
        return choice;
    }
}
