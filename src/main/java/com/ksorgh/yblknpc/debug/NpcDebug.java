package com.ksorgh.yblknpc.debug;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.data.FactionData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.entity.NameVisibility;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.NpcTeleport;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.item.NpcDebugWandItem;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.NpcRespawns;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Server side of the NPC Debug Wand: lists every loaded NPC and every dead or absent one to operators, carries out
 * their actions on single NPCs or whole groups (each request is checked here), and feeds the in-world overlay of
 * wand holders.
 */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class NpcDebug {
    public static final String CHANNEL_LIST = "debug_list";
    public static final String CHANNEL_REQUEST = "debug_request";
    public static final String CHANNEL_ACTION = "debug_action";
    public static final String CHANNEL_OVERLAY = "debug_overlay";
    private static final int MAX_LISTED = 4000;
    private static final int MAX_TARGETS = 4000;
    private static final double OVERLAY_RANGE = 64.0;

    private NpcDebug() {
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_REQUEST, (player, tag) -> {
            if (allowed(player)) {
                sendList(player, false);
            }
        });
        NbtTransfer.registerServer(CHANNEL_ACTION, NpcDebug::handleAction);
    }

    /** Operators only (permission level 2), whatever the editor permission is set to. */
    public static boolean allowed(Player player) {
        return player.hasPermissions(2);
    }

    // ---- list --------------------------------------------------------------------------------------------------

    public static void sendList(ServerPlayer player, boolean open) {
        ListTag npcs = new ListTag();
        FactionManager factions = FactionManager.get(player.server);
        for (ServerLevel level : player.server.getAllLevels()) {
            String dimension = level.dimension().location().toString();
            for (NpcEntity npc : level.getEntities(EntityTypeTest.forClass(NpcEntity.class), npc -> npc.isAlive())) {
                if (npcs.size() >= MAX_LISTED) {
                    break;
                }
                CompoundTag entry = new CompoundTag();
                entry.putUUID("Uuid", npc.getUUID());
                entry.putInt("Id", npc.getId());
                entry.putString("Name", npc.getName().getString());
                entry.putString("Dimension", dimension);
                entry.putDouble("X", npc.getX());
                entry.putDouble("Y", npc.getY());
                entry.putDouble("Z", npc.getZ());
                entry.putString("Faction", npc.factionId());
                entry.putString("Role", npc.role().type.storedName());
                entry.putString("Template", npc.templateId());
                entry.putFloat("Health", npc.getHealth());
                entry.putFloat("MaxHealth", npc.getMaxHealth());
                entry.put("HealthDebug", NpcHealthInfo.capture(npc));
                npcs.add(entry);
            }
        }
        ListTag factionList = new ListTag();
        for (Faction faction : factions.all()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Id", faction.id());
            entry.putString("Name", faction.name);
            entry.putInt("Color", faction.color);
            factionList.add(entry);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Npcs", npcs);
        tag.put("Dead", NpcRespawns.describe(player.server, MAX_LISTED));
        tag.put("Factions", factionList);
        tag.putBoolean("Open", open);
        NbtTransfer.sendToPlayer(player, CHANNEL_LIST, tag);
    }

    // ---- actions -----------------------------------------------------------------------------------------------

    private static void handleAction(ServerPlayer player, CompoundTag tag) {
        if (!allowed(player)) {
            NpcEditing.denyPermission(player);
            return;
        }
        String action = tag.getString("Action");
        if (action.startsWith("dead_")) {
            deadAction(player, action, uuids(tag.getList("Npcs", Tag.TAG_INT_ARRAY)));
            sendList(player, false);
            return;
        }
        List<NpcEntity> targets = targets(player.server, tag.getList("Npcs", Tag.TAG_INT_ARRAY));
        if (targets.isEmpty()) {
            player.displayClientMessage(Lang.msg("debug.none_found").withStyle(ChatFormatting.YELLOW), true);
            sendList(player, false);
            return;
        }
        switch (action) {
            case "tp_to" -> {
                NpcEntity npc = targets.get(0);
                player.teleportTo((ServerLevel) npc.level(), npc.getX(), npc.getY(), npc.getZ(), player.getYRot(), player.getXRot());
            }
            case "tp_here" -> {
                // A riding NPC comes with its mount unless the operator asked to take it off first.
                boolean withMount = !tag.contains("WithMount") || tag.getBoolean("WithMount");
                for (NpcEntity npc : targets) {
                    NpcTeleport.teleport(npc, player.serverLevel(), player.getX(), player.getY(), player.getZ(), npc.getYRot(), withMount);
                }
            }
            case "edit" -> NpcEditing.open(player, targets.get(0));
            case "glow" -> {
                for (NpcEntity npc : targets) {
                    npc.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 15, 0, false, false));
                }
            }
            case "delete" -> {
                for (NpcEntity npc : targets) {
                    npc.discard();
                }
                player.displayClientMessage(Lang.msg("debug.deleted", targets.size()).withStyle(ChatFormatting.YELLOW), true);
            }
            case "bulk" -> bulkEdit(targets, tag.getCompound("Changes"));
            default -> {
                return;
            }
        }
        if (!action.equals("edit")) {
            sendList(player, false);
        }
    }

    /** Actions on dead or absent NPCs, which exist only in the respawn list. */
    private static void deadAction(ServerPlayer player, String action, List<UUID> ids) {
        if (ids.isEmpty()) {
            return;
        }
        switch (action) {
            case "dead_respawn" -> {
                int count = NpcRespawns.respawnNow(player.server, ids);
                player.displayClientMessage(Lang.msg("debug.respawned", count).withStyle(ChatFormatting.GREEN), true);
            }
            case "dead_tp_corpse", "dead_tp_death" -> {
                NpcRespawns.Location location = action.equals("dead_tp_corpse") ? NpcRespawns.corpseLocation(player.server, ids.get(0))
                        : NpcRespawns.deathLocation(player.server, ids.get(0));
                if (location == null) {
                    player.displayClientMessage(Lang.msg("debug.no_location").withStyle(ChatFormatting.YELLOW), true);
                    return;
                }
                player.teleportTo(location.level(), location.pos().x, location.pos().y, location.pos().z, player.getYRot(), player.getXRot());
            }
            case "dead_forget" -> {
                int count = NpcRespawns.forget(player.server, ids);
                player.displayClientMessage(Lang.msg("debug.forgotten", count).withStyle(ChatFormatting.YELLOW), true);
            }
            default -> {
            }
        }
    }

    private static List<UUID> uuids(ListTag ids) {
        List<UUID> result = new ArrayList<>();
        for (int i = 0; i < ids.size() && result.size() < MAX_TARGETS; i++) {
            try {
                result.add(NbtUtils.loadUUID(ids.get(i)));
            } catch (IllegalArgumentException ignored) {
                // Not a UUID; skipped.
            }
        }
        return result;
    }

    /** NPCs by UUID in every loaded dimension, at most {@link #MAX_TARGETS}. */
    private static List<NpcEntity> targets(MinecraftServer server, ListTag ids) {
        List<NpcEntity> result = new ArrayList<>();
        for (int i = 0; i < ids.size() && result.size() < MAX_TARGETS; i++) {
            UUID id;
            try {
                id = NbtUtils.loadUUID(ids.get(i));
            } catch (IllegalArgumentException e) {
                continue;
            }
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(id) instanceof NpcEntity npc && npc.isAlive()) {
                    result.add(npc);
                    break;
                }
            }
        }
        return result;
    }

    /** Applies only the settings present in the request; everything is clamped like an editor save. */
    private static void bulkEdit(List<NpcEntity> npcs, CompoundTag changes) {
        for (NpcEntity npc : npcs) {
            if (changes.contains("Faction", Tag.TAG_STRING)) {
                FactionData faction = npc.factionData().copy();
                String id = NbtUtil.getString(changes, "Faction", Faction.NEUTRAL, 64);
                faction.faction = id.isEmpty() ? Faction.NEUTRAL : id;
                npc.setFactionData(faction);
            }
            if (changes.contains("Combat", Tag.TAG_ANY_NUMERIC)) {
                CombatData combat = npc.combat().copy();
                combat.enabled = changes.getBoolean("Combat");
                npc.setCombat(combat);
            }
            if (changes.contains("Movement", Tag.TAG_STRING)) {
                BehaviorData behavior = npc.behavior().copy();
                behavior.movement = NbtUtil.getEnum(changes, "Movement", behavior.movement);
                npc.setBehavior(behavior);
            }
            if (changes.contains("NameVisibility", Tag.TAG_STRING)) {
                npc.setNameVisibility(NameVisibility.byName(changes.getString("NameVisibility")));
            }
            if (changes.contains("Respawn", Tag.TAG_ANY_NUMERIC)) {
                SpawnData spawn = npc.spawnData().copy();
                spawn.respawn = changes.getBoolean("Respawn");
                npc.setSpawnData(spawn);
            }
        }
    }

    // ---- overlay -----------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (NpcDebugWandItem.isHolding(player) && allowed(player)) {
                sendOverlay(player);
            }
        }
    }

    private static void sendOverlay(ServerPlayer player) {
        FactionManager factions = FactionManager.get(player.server);
        ListTag list = new ListTag();
        AABB area = player.getBoundingBox().inflate(OVERLAY_RANGE);
        List<NpcEntity> nearby = player.serverLevel().getEntitiesOfClass(NpcEntity.class, area, NpcEntity::isAlive);
        NpcEntity selected = com.ksorgh.yblknpc.config.ServerConfig.PATH_DEBUG_OVERLAY.get()
                ? selectNavigationNpc(player, nearby) : null;
        for (NpcEntity npc : nearby) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("Id", npc.getId());
            if (npc == selected) entry.put("Navigation", NavDiagnostics.snapshot(npc));
            Faction faction = factions.get(npc.factionId());
            entry.putInt("Color", faction != null ? faction.color : 0xFFFFFF);
            entry.putFloat("Aggro", npc.combat().enabled ? npc.combat().aggroRadius : 0.0F);
            BehaviorData behavior = npc.behavior();
            if (behavior.movement == BehaviorData.Movement.PATH) {
                ListTag points = new ListTag();
                for (BehaviorData.Waypoint waypoint : behavior.waypoints) {
                    CompoundTag point = new CompoundTag();
                    NbtUtil.putPos(point, "P", waypoint.pos);
                    points.add(point);
                }
                entry.put("Path", points);
                entry.putBoolean("Loop", behavior.pathMode == BehaviorData.PathMode.LOOP);
            }
            list.add(entry);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Npcs", list);
        tag.putString("Dimension", player.serverLevel().dimension().location().toString());
        NbtTransfer.sendToPlayer(player, CHANNEL_OVERLAY, tag);
    }

    private static NpcEntity selectNavigationNpc(ServerPlayer player, List<NpcEntity> nearby) {
        var eye = player.getEyePosition();
        var end = eye.add(player.getLookAngle().scale(32));
        double closestHit = 32 * 32;
        double closestNpc = 32 * 32;
        NpcEntity pointed = null;
        NpcEntity nearest = null;
        for (NpcEntity npc : nearby) {
            double distance = player.distanceToSqr(npc);
            if (distance < closestNpc) {
                closestNpc = distance;
                nearest = npc;
            }
            var box = npc.getBoundingBox().inflate(0.15);
            double hit = box.contains(eye) ? 0.0 : box.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
            if (hit < closestHit) {
                closestHit = hit;
                pointed = npc;
            }
        }
        return pointed != null ? pointed : nearest;
    }
}
