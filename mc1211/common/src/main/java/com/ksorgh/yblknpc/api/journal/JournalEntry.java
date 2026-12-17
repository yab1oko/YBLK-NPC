package com.ksorgh.yblknpc.api.journal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;

/**
 * An addon's entry in the player's journal: shown on the journal's Quests tab next to the quests, trackable with the
 * same button, and shown in the on-screen tracker while tracked.
 *
 * @param id          unique and namespaced, at most 64 characters, e.g. {@code my_addon:delivery_12}
 * @param title       the entry's name (translatable components are translated on the client)
 * @param description what to do
 * @param giver       who gave it (shown like a quest giver); empty for nobody
 * @param deadline    server game time ({@code level.getGameTime()}) it ends at, or {@link #NO_DEADLINE}; shown as a countdown
 * @param dimension   where the target is, or null for none
 * @param target      the place to go, or null for none
 */
public record JournalEntry(String id, Component title, Component description, String giver, long deadline,
                           @Nullable ResourceKey<Level> dimension, @Nullable BlockPos target, State state) {
    public static final long NO_DEADLINE = -1L;

    public enum State { ACTIVE, COMPLETED, FAILED }

    public JournalEntry {
        if (id.indexOf(':') <= 0 || id.length() > 64) {
            throw new IllegalArgumentException("Journal entry ids are namespaced and at most 64 characters: " + id);
        }
    }

    public boolean isActive() {
        return state == State.ACTIVE;
    }

    /** Ticks left until the deadline at the given game time; -1 without a deadline. */
    public long ticksLeft(long gameTime) {
        return deadline == NO_DEADLINE ? -1L : Math.max(0L, deadline - gameTime);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id);
        tag.putString("Title", Component.Serializer.toJson(title, com.ksorgh.yblknpc.platform.RegistryLookup.provider()));
        tag.putString("Description", Component.Serializer.toJson(description, com.ksorgh.yblknpc.platform.RegistryLookup.provider()));
        tag.putString("Giver", giver);
        tag.putLong("Deadline", deadline);
        if (dimension != null && target != null) {
            tag.putString("Dimension", dimension.location().toString());
            NbtUtil.putPos(tag, "Target", target);
        }
        NbtUtil.putEnum(tag, "State", state);
        return tag;
    }

    @Nullable
    public static JournalEntry load(CompoundTag tag) {
        try {
            Component title = Component.Serializer.fromJson(tag.getString("Title"), com.ksorgh.yblknpc.platform.RegistryLookup.provider());
            Component description = Component.Serializer.fromJson(tag.getString("Description"), com.ksorgh.yblknpc.platform.RegistryLookup.provider());
            ResourceLocation dimension = NbtUtil.getId(tag, "Dimension");
            return new JournalEntry(tag.getString("Id"), title != null ? title : Component.empty(),
                    description != null ? description : Component.empty(), NbtUtil.getString(tag, "Giver", "", 64),
                    tag.contains("Deadline") ? tag.getLong("Deadline") : NO_DEADLINE,
                    dimension != null ? ResourceKey.create(Registries.DIMENSION, dimension) : null, NbtUtil.getPos(tag, "Target"),
                    NbtUtil.getEnum(tag, "State", State.ACTIVE));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
