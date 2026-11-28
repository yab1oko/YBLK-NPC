package com.ksorgh.yblknpc.action;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;
import java.util.function.BiPredicate;

/** A check scripts, dialog options and quests can make. Every condition can also be inverted. */
public interface ConditionType {
    String id();

    List<Param> params();

    boolean test(CompoundTag config, ActionContext context);

    /** The name shown in editors. */
    default Component label() {
        return Lang.gui("condition." + id());
    }

    default Component tooltip() {
        return Lang.gui("condition." + id() + ".tooltip");
    }

    /**
     * Offered by the simple dialog editor for showing an answer and for where a conversation begins (conditions
     * registered by addons are).
     */
    default boolean simple() {
        return false;
    }

    static ConditionType of(String id, List<Param> params, BiPredicate<CompoundTag, ActionContext> body) {
        return new ConditionType() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public List<Param> params() {
                return params;
            }

            @Override
            public boolean test(CompoundTag config, ActionContext context) {
                return body.test(config, context);
            }
        };
    }
}
