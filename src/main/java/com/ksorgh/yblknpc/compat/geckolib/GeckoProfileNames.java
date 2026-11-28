package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.data.ModelAnimationData.State;
import com.ksorgh.yblknpc.model.ModelClipNames;

/** Common side name fallback, separate from all client renderer types. */
final class GeckoProfileNames {
    private GeckoProfileNames(){ }
    static boolean attack(String name) {
        return ModelClipNames.score(State.ATTACK, name) < ModelClipNames.NO_MATCH;
    }
}
