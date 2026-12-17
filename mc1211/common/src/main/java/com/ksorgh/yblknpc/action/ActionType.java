package com.ksorgh.yblknpc.action;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;
import java.util.function.BiConsumer;

/** Something scripts, dialog options and quest rewards can do. */
public interface ActionType {
    String id();

    List<Param> params();

    void run(CompoundTag config, ActionContext context);

    /** The name shown in editors. */
    default Component label() {
        return Lang.gui("action." + id());
    }

    default Component tooltip() {
        return Lang.gui("action." + id() + ".tooltip");
    }

    /** Offered by the simple dialog editor as what an answer does (actions registered by addons are). */
    default boolean simple() {
        return false;
    }

    static ActionType of(String id, List<Param> params, BiConsumer<CompoundTag, ActionContext> body) {
        return new ActionType() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public List<Param> params() {
                return params;
            }

            @Override
            public void run(CompoundTag config, ActionContext context) {
                body.accept(config, context);
            }
        };
    }
}
