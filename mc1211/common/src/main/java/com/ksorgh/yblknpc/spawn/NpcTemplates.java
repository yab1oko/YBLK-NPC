package com.ksorgh.yblknpc.spawn;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Saved NPC setups ({@code data/yblk_npc_templates.dat}), grouped in tabs. Spawners, natural spawning and the cloner
 * create NPCs from them.
 */
public final class NpcTemplates extends SavedData {
    public static final String CHANNEL_LIST = "template_list";
    public static final String CHANNEL_INDEX = "template_index";
    public static final String CHANNEL_SAVE = "template_save";
    public static final String CHANNEL_SPAWN = "template_spawn";
    public static final String CHANNEL_UPDATE = "template_update";
    public static final String CHANNEL_DELETE = "template_delete";
    public static final String CHANNEL_CLONER_OPEN = "cloner_open";
    public static final String CHANNEL_CLONER_SAVE = "cloner_save";
    public static final int MAX_TEMPLATES = 1024;
    private static final String DATA_NAME = "yblk_npc_templates";
    /** Entity state that belongs to one NPC in one place, not to its setup. */
    private static final List<String> TRANSIENT_KEYS = List.of("UUID", "Pos", "Motion", "Rotation", "FallDistance", "Fire", "Air",
            "OnGround", "PortalCooldown", "Leash", "Passengers", "HurtTime", "HurtByTimestamp", "DeathTime", "Brain");
    private static final List<String> TRANSIENT_NPC_KEYS = List.of("Hire", "PathState", "Spawner", "SpawnRule", "RespawnsUsed", "Lived", "Template",
            "Transient");

    public static final class Template {
        public final String id;
        public String name;
        public String tab;
        public BlockPos origin;
        public CompoundTag data;

        Template(String id, String name, String tab, BlockPos origin, CompoundTag data) {
            this.id = id;
            this.name = name;
            this.tab = tab;
            this.origin = origin;
            this.data = data;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", id);
            tag.putString("Name", name);
            tag.putString("Tab", tab);
            NbtUtil.putPos(tag, "Origin", origin);
            tag.put("Data", data);
            return tag;
        }

        static Template load(CompoundTag tag) {
            BlockPos origin = NbtUtil.getPos(tag, "Origin");
            return new Template(NbtUtil.getString(tag, "Id", "", 64), NbtUtil.getString(tag, "Name", "", 64),
                    NbtUtil.getString(tag, "Tab", "", 32), origin != null ? origin : BlockPos.ZERO, tag.getCompound("Data"));
        }
    }

    private final Map<String, Template> templates = new LinkedHashMap<>();

    public static NpcTemplates get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(NpcTemplates::new, (tag, registries) -> NpcTemplates.load(tag),null), DATA_NAME);
    }

    private static NpcTemplates load(CompoundTag tag) {
        NpcTemplates manager = new NpcTemplates();
        for (CompoundTag entry : NbtUtil.getCompounds(tag, "Templates", MAX_TEMPLATES)) {
            Template template = Template.load(entry);
            if (!template.id.isEmpty()) {
                manager.templates.put(template.id, template);
            }
        }
        return manager;
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) { return save(tag); }
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        templates.values().forEach(template -> list.add(template.save()));
        tag.put("Templates", list);
        return tag;
    }

    @Nullable
    public Template template(String id) {
        return templates.get(id);
    }

    public Collection<Template> all() {
        return templates.values();
    }

    /** The NPC's setup without its identity, position and momentary state. */
    public static CompoundTag capture(NpcEntity npc) {
        CompoundTag tag = npc.saveWithoutId(new CompoundTag());
        npc.resetTemplateEncounter(tag);
        TRANSIENT_KEYS.forEach(tag::remove);
        CompoundTag npcData = tag.getCompound(NpcEntity.TAG_NPC);
        npcData.getCompound("Memory").putLong("CapturedAt",npc.level().getGameTime());
        TRANSIENT_NPC_KEYS.forEach(npcData::remove);
        return tag;
    }

    /** Stores the NPC as a new template; null if the library is full. */
    @Nullable
    public Template add(NpcEntity npc, String name, String tab) {
        return add(name.isBlank() ? npc.getName().getString() : name, tab, npc.blockPosition(), capture(npc));
    }

    /** Stores a captured setup as a new template with an id made from its name; null if the library is full. */
    @Nullable
    public Template add(String name, String tab, BlockPos origin, CompoundTag data) {
        if (templates.size() >= MAX_TEMPLATES) {
            return null;
        }
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]+", "_").replaceAll("^_+|_+$", "");
        if (base.isEmpty()) {
            base = "npc";
        }
        String id = base;
        for (int i = 2; templates.containsKey(id); i++) {
            id = base + "_" + i;
        }
        Template template = new Template(id, name, tab, origin, data);
        templates.put(id, template);
        setDirty();
        return template;
    }

    /** Stores (or replaces) a template under a fixed id, e.g. the automatic one of an NPC's natural spawning. */
    public Template put(String id, String name, String tab, BlockPos origin, CompoundTag data) {
        Template template = new Template(id, name, tab, origin, data);
        templates.put(id, template);
        setDirty();
        return template;
    }

    public void remove(String id) {
        if (templates.remove(id) != null) {
            setDirty();
        }
    }

    /**
     * Creates an NPC from a template at a position: a fresh identity, its home where it appears and its path moved
     * along with it. Returns null if the spawn was refused.
     */
    @Nullable
    public static NpcEntity spawn(ServerLevel level, Template template, Vec3 pos, float yaw) {
        CompoundTag data = template.data.copy();
        data.getCompound(NpcEntity.TAG_NPC).putString("Template", template.id);
        return spawn(level, data, template.origin, pos, yaw);
    }

    @Nullable
    public static NpcEntity spawn(ServerLevel level, CompoundTag data, BlockPos origin, Vec3 pos, float yaw) {
        NpcEntity npc = prepare(level, data, origin, pos, yaw);
        return npc != null && level.addFreshEntity(npc) ? npc : null;
    }

    /** The NPC {@link #spawn} would add, set up but not in the world yet. */
    @Nullable
    public static NpcEntity prepare(ServerLevel level, CompoundTag data, BlockPos origin, Vec3 pos, float yaw) {
        NpcEntity npc = ModEntities.NPC.get().create(level);
        if (npc == null) {
            return null;
        }
        CompoundTag setup=data.copy();TRANSIENT_KEYS.forEach(setup::remove);TRANSIENT_NPC_KEYS.forEach(setup.getCompound(NpcEntity.TAG_NPC)::remove);com.ksorgh.yblknpc.entity.BossSnapshot.resetSavedEncounter(setup);
        CompoundTag memory=setup.getCompound(NpcEntity.TAG_NPC).getCompound("Memory");if(memory.contains("CapturedAt")){long shift=level.getGameTime()-Math.max(0,Math.min(9_000_000_000_000_000L,memory.getLong("CapturedAt")));for(var player:memory.getList("Players",10))for(var event:((CompoundTag)player).getList("Events",10)){var fact=(CompoundTag)event;fact.putLong("Time",fact.getLong("Time")+shift);}memory.remove("CapturedAt");}
        npc.load(setup);
        npc.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        BehaviorData behavior = npc.behavior().copy();
        BlockPos offset = BlockPos.containing(pos).subtract(origin);
        for (BehaviorData.Waypoint waypoint : behavior.waypoints) {
            waypoint.pos = waypoint.pos.offset(offset);
        }
        for(var entry:behavior.schedule.entries)entry.point=entry.point.offset(offset);
        if(behavior.home!=null)behavior.home=behavior.home.offset(offset);
        npc.setBehavior(behavior);
        return npc;
    }

    public static ListTag indexList(MinecraftServer server) {
        ListTag list = new ListTag();
        for (Template template : get(server).all()) {
            CompoundTag item = new CompoundTag();
            item.putString("Id", template.id);
            item.putString("Title", template.name);
            item.putString("Tab", template.tab);
            list.add(item);
        }
        return list;
    }

    private static void sendIndex(ServerPlayer player) {
        CompoundTag tag = new CompoundTag();
        tag.put("Templates", indexList(player.server));
        NbtTransfer.sendToPlayer(player, CHANNEL_INDEX, tag);
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_LIST, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_SAVE, (player, tag) -> {
            if (!NpcPermissions.canEdit(player)) {
                player.displayClientMessage(Lang.msg("no_permission").withStyle(ChatFormatting.RED), true);
                return;
            }
            Entity entity = player.serverLevel().getEntity(tag.getInt("Npc"));
            if (entity instanceof NpcEntity npc) {
                Template template = get(player.server).add(npc, NbtUtil.getString(tag, "Name", "", 64), NbtUtil.getString(tag, "Tab", "", 32));
                if (template != null) {
                    player.displayClientMessage(Lang.msg("template.saved", template.name).withStyle(ChatFormatting.GREEN), true);
                }
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_SPAWN, (player, tag) -> {
            Template template = get(player.server).template(tag.getString("Id"));
            Vec3 pos = new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"));
            if (!NpcPermissions.canEdit(player) || template == null || player.position().distanceToSqr(pos) > 64.0 * 64.0) {
                return;
            }
            NpcEntity npc = spawn(player.serverLevel(), template, pos, tag.getFloat("Yaw"));
            player.displayClientMessage(npc != null ? Lang.msg("npc_created", npc.getDisplayName()).withStyle(ChatFormatting.GREEN)
                    : Lang.msg("spawn_failed").withStyle(ChatFormatting.RED), true);
        });
        NbtTransfer.registerServer(CHANNEL_UPDATE, (player, tag) -> {
            NpcTemplates manager = get(player.server);
            Template template = manager.template(tag.getString("Id"));
            if (NpcPermissions.canEdit(player) && template != null) {
                template.name = NbtUtil.getString(tag, "Name", template.name, 64);
                template.tab = NbtUtil.getString(tag, "Tab", template.tab, 32);
                manager.setDirty();
                sendIndex(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_DELETE, (player, tag) -> {
            NpcTemplates manager = get(player.server);
            if (NpcPermissions.canEdit(player) && manager.templates.remove(tag.getString("Id")) != null) {
                manager.setDirty();
                sendIndex(player);
            }
        });
    }
}
