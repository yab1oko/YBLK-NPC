package com.ksorgh.yblknpc.role;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.api.role.RoleSettings;
import com.ksorgh.yblknpc.api.role.RoleType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registry of NPC roles: the built-in ones in their old order, then addon roles in registration order. NPCs keep the
 * built-in roles under their plain names ("bank"), exactly as before roles became registrable, so saved NPCs,
 * templates and JSON exports read and write the same data.
 */
public final class RoleTypes {
    private static final Map<ResourceLocation, RoleType<?>> TYPES = new LinkedHashMap<>();

    public static final RoleType<RoleSettings> NONE = builtin("none");
    public static final RoleType<RoleSettings> BANK = builtin("bank");
    public static final RoleType<RoleSettings> FOLLOWER = builtin("follower");
    public static final RoleType<RoleSettings> TRANSPORTER = builtin("transporter");
    public static final RoleType<RoleSettings> GUARD = builtin("guard");
    public static final RoleType<RoleSettings> HEALER = builtin("healer");
    public static final RoleType<RoleSettings> BARD = builtin("bard");
    public static final RoleType<RoleSettings> RESOURCE_GIVER = builtin("resource_giver");

    public static final RoleType<RoleSettings> RECRUITER = builtin("recruiter");

    private RoleTypes() {
    }

    private static RoleType<RoleSettings> builtin(String name) {
        RoleType<RoleSettings> type = RoleType.builtin(name);
        TYPES.put(type.id(), type);
        return type;
    }

    /** Adds an addon role; register during mod setup, before any world loads. */
    public static synchronized <S extends RoleSettings> RoleType<S> register(RoleType<S> type) {
        if (type.isBuiltin() || type.isUnknown()) {
            throw new IllegalArgumentException("Only addon roles can be registered: " + type.id());
        }
        if (TYPES.containsKey(type.id())) {
            throw new IllegalStateException("Duplicate NPC role " + type.id());
        }
        TYPES.put(type.id(), type);
        return type;
    }

    public static synchronized List<RoleType<?>> all() {
        return new ArrayList<>(TYPES.values());
    }

    @Nullable
    public static synchronized RoleType<?> get(ResourceLocation id) {
        return TYPES.get(id);
    }

    /**
     * The role an NPC was saved with: a built-in role by its plain name (any letter case, as the old enum was read) or
     * id, an addon role by its id. A role whose addon is missing is kept as an unknown role; nothing at all is no role.
     */
    public static RoleType<?> byStoredName(String name) {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            return NONE;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        ResourceLocation id = lower.indexOf(':') >= 0 ? ResourceLocation.tryParse(lower)
                : ResourceLocation.tryParse("yblk_npc:" + lower);
        RoleType<?> type = id != null ? get(id) : null;
        return type != null ? type : RoleType.unknown(trimmed);
    }
}
