package com.ksorgh.yblknpc.api.role;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.role.RoleTypes;

import java.util.List;

/**
 * The role registry. Register addon roles during mod setup on both sides (the Role tab lists them on the client).
 * Saved NPCs refer to addon roles by id; an NPC whose role's addon is missing keeps the role and its settings and does
 * nothing special until the addon is back.
 */
public final class RoleApi {
    public static final RoleApi INSTANCE = new RoleApi();

    private RoleApi() {
    }

    public <S extends RoleSettings> RoleType<S> register(RoleType<S> type) {
        return RoleTypes.register(type);
    }

    /** Every role: the built-in ones ({@code yblk_npc:none}, {@code yblk_npc:bank} and so on), then addon roles. */
    public List<RoleType<?>> all() {
        return RoleTypes.all();
    }

    @Nullable
    public RoleType<?> get(ResourceLocation id) {
        return RoleTypes.get(id);
    }

    public RoleType<?> roleOf(NpcEntity npc) {
        return npc.role().type;
    }

    public boolean has(NpcEntity npc, RoleType<?> type) {
        return npc.role().type == type;
    }

    /** The NPC's settings of the role if it currently has it, else null. Changes are saved with the NPC. */
    @Nullable
    public <S extends RoleSettings> S settings(NpcEntity npc, RoleType<S> type) {
        return npc.role().type == type ? npc.role().settings(type) : null;
    }
}
