package com.ksorgh.yblknpc.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** The admin overview of all loaded NPCs, with bulk removal and copying editor tabs between NPCs. */
public final class NpcAdmin {
    public static final String CHANNEL_LIST = "admin_list";
    public static final String CHANNEL_NPCS = "admin_npcs";
    public static final String CHANNEL_REMOVE = "admin_remove";
    public static final String CHANNEL_COPY = "admin_copy";
    private static final int MAX_LISTED = 2000;

    private NpcAdmin() {
    }

    public static List<NpcEntity> loaded(MinecraftServer server) {
        List<NpcEntity> npcs = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            npcs.addAll(level.getEntities(EntityTypeTest.forClass(NpcEntity.class), NpcEntity::isAlive));
        }
        return npcs;
    }

    @Nullable
    private static NpcEntity byUuid(MinecraftServer server, UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(uuid) instanceof NpcEntity npc) {
                return npc;
            }
        }
        return null;
    }

    public static void sendList(ServerPlayer player) {
        ListTag list = new ListTag();
        for (NpcEntity npc : loaded(player.server)) {
            if (list.size() >= MAX_LISTED) {
                break;
            }
            CompoundTag entry = new CompoundTag();
            entry.putInt("Id", npc.getId());
            entry.putUUID("Uuid", npc.getUUID());
            entry.putString("Name", npc.getName().getString());
            entry.putString("Dimension", npc.level().dimension().location().toString());
            entry.putInt("X", npc.getBlockX());
            entry.putInt("Y", npc.getBlockY());
            entry.putInt("Z", npc.getBlockZ());
            entry.putString("Faction", npc.factionId());
            entry.putString("Role", npc.role().type.storedName());
            entry.putFloat("Health", npc.getHealth());
            entry.putFloat("MaxHealth", npc.getMaxHealth());
            entry.putDouble("Distance", npc.level() == player.level() ? Math.sqrt(npc.distanceToSqr(player)) : -1);
            list.add(entry);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Npcs", list);
        tag.put("Sections", NbtUtil.strings(NpcSections.ids()));
        NbtTransfer.sendToPlayer(player, CHANNEL_NPCS, tag);
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_LIST, (player, tag) -> {
            if (NpcPermissions.canEdit(player)) {
                sendList(player);
            } else {
                NpcEditing.denyPermission(player);
            }
        });
        NbtTransfer.registerServer(CHANNEL_REMOVE, (player, tag) -> {
            if (!NpcPermissions.canEdit(player)) {
                return;
            }
            int removed = 0;
            for (UUID uuid : uuids(tag)) {
                NpcEntity npc = byUuid(player.server, uuid);
                if (npc != null) {
                    npc.discard();
                    removed++;
                }
            }
            player.displayClientMessage(Lang.msg("admin.removed", removed).withStyle(ChatFormatting.YELLOW), true);
            sendList(player);
        });
        NbtTransfer.registerServer(CHANNEL_COPY, (player, tag) -> {
            if (!NpcPermissions.canEdit(player) || !tag.hasUUID("Source")) {
                return;
            }
            NpcEntity source = byUuid(player.server, tag.getUUID("Source"));
            if (source == null) {
                return;
            }
            CompoundTag sections = NpcSections.writeAll(source);
            CompoundTag chosen = new CompoundTag();
            ListTag ids = tag.getList("Sections", Tag.TAG_STRING);
            for (int i = 0; i < ids.size(); i++) {
                if (sections.contains(ids.getString(i), Tag.TAG_COMPOUND)) {
                    chosen.put(ids.getString(i), sections.getCompound(ids.getString(i)));
                }
            }
            if (!NpcPermissions.canSaveCommands(player, chosen)) {
                NpcPermissions.denyCommands(player);
                return;
            }
            int changed = 0;
            for (UUID uuid : uuids(tag)) {
                NpcEntity target = byUuid(player.server, uuid);
                if (target != null && target != source) {
                    for (String id : chosen.getAllKeys()) {
                        NpcSections.apply(target, id, chosen.getCompound(id).copy(), player);
                    }
                    NpcEditing.afterSave(player, target, java.util.Set.copyOf(chosen.getAllKeys()));
                    changed++;
                }
            }
            player.displayClientMessage(Lang.msg("admin.copied", changed).withStyle(ChatFormatting.GREEN), true);
            sendList(player);
        });
    }

    private static List<UUID> uuids(CompoundTag tag) {
        List<UUID> result = new ArrayList<>();
        ListTag list = tag.getList("Targets", Tag.TAG_INT_ARRAY);
        for (Tag entry : list) {
            result.add(NbtUtils.loadUUID(entry));
        }
        return result;
    }
}
