package com.ksorgh.yblknpc.api;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.spawn.NpcTemplates;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * NPCs and templates. A transient NPC is placed for a while by an addon (a quest target, a delivery recipient): it
 * never respawns, leaves no corpse, is not listed among the dead, has no spawner and no natural spawning, and does not
 * leave the world by the despawn rules of its template; the addon removes it when it is done.
 */
public final class NpcApi {
    public static final NpcApi INSTANCE = new NpcApi();

    private NpcApi() {
    }

    public boolean isNpc(@Nullable Entity entity) {
        return entity instanceof NpcEntity;
    }

    /** Ids of the world's NPC templates (Cloner, spawners, the template browser). */
    public List<String> templateIds(MinecraftServer server) {
        List<String> ids = new ArrayList<>();
        NpcTemplates.get(server).all().forEach(template -> ids.add(template.id));
        return ids;
    }

    /** The template's name, or null if there is no such template. */
    @Nullable
    public Component templateName(MinecraftServer server, String templateId) {
        NpcTemplates.Template template = NpcTemplates.get(server).template(templateId);
        return template != null ? Component.literal(template.name) : null;
    }

    /** Creates an NPC from a template; null if there is no such template or the world refused the entity. */
    @Nullable
    public NpcEntity spawnFromTemplate(ServerLevel level, String templateId, Vec3 pos, float yaw, boolean transientNpc) {
        NpcTemplates.Template template = NpcTemplates.get(level.getServer()).template(templateId);
        if (template == null) {
            return null;
        }
        NpcEntity npc = NpcTemplates.prepare(level, template.data.copy(), template.origin, pos, yaw);
        if (npc == null) {
            return null;
        }
        npc.setTemplateId(template.id);
        if (transientNpc) {
            makeTransient(npc);
        }
        return level.addFreshEntity(npc) ? npc : null;
    }

    /** Creates a plain NPC with the default look and settings and the given name. */
    @Nullable
    public NpcEntity spawnBasic(ServerLevel level, Vec3 pos, float yaw, Component name, boolean transientNpc) {
        NpcEntity npc = ModEntities.NPC.get().create(level);
        if (npc == null) {
            return null;
        }
        npc.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setCustomName(name);
        BehaviorData behavior = npc.behavior().copy();
        behavior.home = BlockPos.containing(pos);
        behavior.homeYaw = yaw;
        npc.setBehavior(behavior);
        if (transientNpc) {
            makeTransient(npc);
        }
        return level.addFreshEntity(npc) ? npc : null;
    }

    public boolean isTransient(NpcEntity npc) {
        return npc.isTransient();
    }

    /** Marks an NPC transient and switches off what would bring it back or keep copies of it around. */
    public void makeTransient(NpcEntity npc) {
        npc.setTransient(true);
        SpawnData spawn = npc.spawnData().copy();
        spawn.respawn = false;
        spawn.corpse = false;
        spawn.natural = false;
        spawn.despawn = SpawnData.Despawn.NEVER;
        spawn.spawner = null;
        npc.setSpawnData(spawn);
        npc.setSpawner(null);
        npc.setSpawnRule("");
    }

    /** A loaded NPC by UUID, in any dimension. */
    @Nullable
    public NpcEntity find(MinecraftServer server, UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(uuid) instanceof NpcEntity npc) {
                return npc;
            }
        }
        return null;
    }
}
