package com.ksorgh.yblknpc.script;

import java.util.HashMap;
import java.util.Map;

/** Per-NPC, not saved: when each rule last ran, for cooldowns. */
public final class ScriptRuntime {
    private final Map<Integer, Long> lastRun = new HashMap<>();

    public boolean ready(int rule, int cooldownSeconds, long gameTime) {
        Long last = lastRun.get(rule);
        return cooldownSeconds <= 0 || last == null || gameTime - last >= cooldownSeconds * 20L;
    }

    public void ran(int rule, long gameTime) {
        lastRun.put(rule, gameTime);
    }

    public void reset() {
        lastRun.clear();
    }
}
