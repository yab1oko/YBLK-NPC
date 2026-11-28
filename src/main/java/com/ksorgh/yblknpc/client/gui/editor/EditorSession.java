package com.ksorgh.yblknpc.client.gui.editor;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.SectionData;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The client's working copy of an NPC being edited, with per-section dirty tracking. */
public final class EditorSession {
    private final int entityId;
    private final UUID uuid;
    private final Map<String, SectionData> sections = new HashMap<>();
    private final Set<String> dirty = new HashSet<>();
    private CompoundTag context;

    public EditorSession(CompoundTag payload) {
        this.entityId = payload.getInt("Entity");
        this.uuid = payload.getUUID("Uuid");
        this.context = payload.getCompound("Context");
        load(payload.getCompound("Sections"));
    }

    /** Replaces the working copy with server data, e.g. after a save was applied. */
    public void load(CompoundTag tag) {
        sections.clear();
        dirty.clear();
        for (String id : NpcSections.ids()) {
            SectionData data = NpcSections.create(id);
            if (data != null) {
                data.load(tag.contains(id, Tag.TAG_COMPOUND) ? tag.getCompound(id) : new CompoundTag());
                sections.put(id, data);
            }
        }
    }

    public void setContext(CompoundTag context) {
        this.context = context;
    }

    public int entityId() {
        return entityId;
    }

    public UUID uuid() {
        return uuid;
    }

    /** Lists sent by the server for choices: factions, dialogs, quests… */
    public CompoundTag context() {
        return context;
    }

    @SuppressWarnings("unchecked")
    public <T extends SectionData> T get(String id) {
        return (T) sections.get(id);
    }

    public void markDirty(String id) {
        dirty.add(id);
    }

    public boolean isDirty() {
        return !dirty.isEmpty();
    }

    public boolean isDirty(String id) {
        return dirty.contains(id);
    }

    /** The live NPC on the client, if it is still loaded. */
    @Nullable
    public NpcEntity entity() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getEntity(entityId) instanceof NpcEntity npc) {
            return npc;
        }
        return null;
    }

    public CompoundTag buildSave(boolean close) {
        CompoundTag payload = new CompoundTag();
        payload.putInt("Entity", entityId);
        payload.putUUID("Uuid", uuid);
        payload.putBoolean("Close", close);
        CompoundTag changed = new CompoundTag();
        for (String id : dirty) {
            SectionData data = sections.get(id);
            if (data != null) {
                changed.put(id, data.toTag());
            }
        }
        payload.put("Sections", changed);
        return payload;
    }

    public void clearDirty() {
        dirty.clear();
    }
}
