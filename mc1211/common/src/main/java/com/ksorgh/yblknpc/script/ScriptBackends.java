package com.ksorgh.yblknpc.script;

import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.data.ScriptData;
import com.ksorgh.yblknpc.script.api.ScriptApi;
import com.ksorgh.yblknpc.script.api.ScriptApiImpl;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Script engines by id. Only the rule engine is built in; others can be registered by add-ons. */
public final class ScriptBackends {
    public static final String RULES = "rules";
    private static final Map<String, ScriptApi.Backend> BACKENDS = new ConcurrentHashMap<>();

    static {
        register(new RuleBackend());
    }

    private ScriptBackends() {
    }

    public static void register(ScriptApi.Backend backend) {
        BACKENDS.put(backend.id(), backend);
    }

    public static ScriptApi.Backend get(String id) {
        return BACKENDS.getOrDefault(id, BACKENDS.get(RULES));
    }

    /** "When event, if conditions, do actions" rules built in the editor. */
    private static final class RuleBackend implements ScriptApi.Backend {
        @Override
        public String id() {
            return RULES;
        }

        @Override
        public void handle(ScriptApi.Environment environment, ScriptData script, ScriptRuntime runtime) {
            if (!(environment.event() instanceof ScriptApiImpl.EventImpl event)) {
                return;
            }
            ActionContext context = event.context();
            long now = context.level().getGameTime();
            ScriptEventType type = event.getType();
            for (int i = 0; i < script.rules.size(); i++) {
                ScriptRule rule = script.rules.get(i);
                if (!rule.enabled || rule.event != type || !runtime.ready(i, rule.cooldown, now)) {
                    continue;
                }
                if (type == ScriptEventType.TIMER && !String.valueOf(i).equals(context.value("rule"))) {
                    continue;
                }
                if (Conditions.testAll(rule.conditions, context)) {
                    runtime.ran(i, now);
                    Actions.runAll(rule.actions, context);
                }
            }
        }
    }
}
