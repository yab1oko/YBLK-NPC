package com.ksorgh.yblknpc.client.debug;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the server told the debug wand: all loaded NPCs for the screen, nearby ones for the overlay. */
public final class ClientDebug {
    /**
     * A loaded NPC, or (with {@code dead} set) one that died or left: then {@code pos} is where it comes back and
     * {@code id} is -1.
     */
    public record NpcInfo(UUID uuid, int id, String name, String dimension, Vec3 pos, String faction, String role, String template,
                          float health, float maxHealth, @Nullable Dead dead, CompoundTag healthDebug) {
        public NpcInfo(UUID uuid, int id, String name, String dimension, Vec3 pos, String faction, String role, String template,
                       float health, float maxHealth, @Nullable Dead dead) {
            this(uuid,id,name,dimension,pos,faction,role,template,health,maxHealth,dead,new CompoundTag());
        }
    }

    /**
     * Ticks until it comes back by itself as of {@code receivedAt} (-1 = only by an operator), the time of day it waits
     * for ("day", "night" or empty), where it died (null if it left instead) and where its corpse lies (null if none).
     */
    public record Dead(long respawnIn, String when, long goneFor, long receivedAt, @Nullable String deathDimension,
                       @Nullable Vec3 deathPos, @Nullable String corpseDimension, @Nullable Vec3 corpsePos) {
        /** Seconds left before it comes back by itself, counting down on the client; -1 if it does not. */
        public long secondsLeft() {
            if (respawnIn < 0) {
                return -1;
            }
            long elapsed = (System.currentTimeMillis() - receivedAt) / 1000L;
            return Math.max(0L, respawnIn / 20L - elapsed);
        }
    }

    public record FactionInfo(String id, String name, int color) {
    }

    public record OverlayNpc(int id, int color, float aggro, List<BlockPos> path, boolean loop, CompoundTag navigation) {
        public OverlayNpc(int id, int color, float aggro, List<BlockPos> path, boolean loop) {
            this(id, color, aggro, path, loop, new CompoundTag());
        }
    }

    private static List<NpcInfo> npcs = List.of();
    private static List<NpcInfo> dead = List.of();
    private static Map<String, FactionInfo> factions = Map.of();
    private static List<OverlayNpc> overlay = List.of();
    @Nullable
    public static OverlayNpc navigationNpc;
    private static String overlayDimension = "";
    private static int version;
    /** The overlay can be switched off in the screen (on by default). */
    public static boolean overlayEnabled = true;

    private ClientDebug() {
    }

    public static void onList(CompoundTag tag) {
        List<NpcInfo> list = new ArrayList<>();
        ListTag entries = tag.getList("Npcs", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag e = entries.getCompound(i);
            if (!e.hasUUID("Uuid")) {
                continue;
            }
            list.add(new NpcInfo(e.getUUID("Uuid"), e.getInt("Id"), e.getString("Name"), e.getString("Dimension"),
                    new Vec3(e.getDouble("X"), e.getDouble("Y"), e.getDouble("Z")), e.getString("Faction"), e.getString("Role"),
                    e.getString("Template"), e.getFloat("Health"), e.getFloat("MaxHealth"), null, e.getCompound("HealthDebug")));
        }
        List<NpcInfo> deadList = new ArrayList<>();
        ListTag deadEntries = tag.getList("Dead", Tag.TAG_COMPOUND);
        long now = System.currentTimeMillis();
        for (int i = 0; i < deadEntries.size(); i++) {
            CompoundTag e = deadEntries.getCompound(i);
            if (!e.hasUUID("Uuid")) {
                continue;
            }
            Dead info = new Dead(e.getLong("RespawnIn"), e.getString("When"), e.getLong("GoneFor"), now,
                    e.contains("DeathDimension") ? e.getString("DeathDimension") : null, e.contains("DeathDimension") ? vec(e, "Death") : null,
                    e.contains("CorpseDimension") ? e.getString("CorpseDimension") : null, e.contains("CorpseDimension") ? vec(e, "Corpse") : null);
            deadList.add(new NpcInfo(e.getUUID("Uuid"), -1, e.getString("Name"), e.getString("Dimension"), vec(e, ""), e.getString("Faction"),
                    e.getString("Role"), e.getString("Template"), 0.0F, 0.0F, info, new CompoundTag()));
        }
        Map<String, FactionInfo> factionMap = new LinkedHashMap<>();
        ListTag factionList = tag.getList("Factions", Tag.TAG_COMPOUND);
        for (int i = 0; i < factionList.size(); i++) {
            CompoundTag f = factionList.getCompound(i);
            factionMap.put(f.getString("Id"), new FactionInfo(f.getString("Id"), f.getString("Name"), f.getInt("Color")));
        }
        npcs = list;
        dead = deadList;
        factions = factionMap;
        version++;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof DebugWandScreen screen) {
            screen.refresh();
        } else if (tag.getBoolean("Open")) {
            minecraft.setScreen(new DebugWandScreen());
        }
    }

    public static void onOverlay(CompoundTag tag) {
        List<OverlayNpc> list = new ArrayList<>();
        navigationNpc = null;
        ListTag entries = tag.getList("Npcs", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag e = entries.getCompound(i);
            List<BlockPos> path = new ArrayList<>();
            ListTag points = e.getList("Path", Tag.TAG_COMPOUND);
            for (int p = 0; p < points.size(); p++) {
                BlockPos pos = NbtUtil.getPos(points.getCompound(p), "P");
                if (pos != null) {
                    path.add(pos);
                }
            }
            OverlayNpc info = new OverlayNpc(e.getInt("Id"), e.getInt("Color"), e.getFloat("Aggro"), path,
                    e.getBoolean("Loop"), e.getCompound("Navigation"));
            list.add(info);
            if (!info.navigation().isEmpty()) navigationNpc = info;
        }
        overlay = list;
        overlayDimension = tag.getString("Dimension");
    }

    public static List<NpcInfo> npcs() {
        return npcs;
    }

    public static List<NpcInfo> dead() {
        return dead;
    }

    private static Vec3 vec(CompoundTag tag, String prefix) {
        return new Vec3(tag.getDouble(prefix + "X"), tag.getDouble(prefix + "Y"), tag.getDouble(prefix + "Z"));
    }

    public static Map<String, FactionInfo> factions() {
        return factions;
    }

    public static List<OverlayNpc> overlay() {
        return overlay;
    }

    public static String overlayDimension() {
        return overlayDimension;
    }

    public static int version() {
        return version;
    }

    public static void onDisconnect() {
        npcs = List.of();
        dead = List.of();
        overlay = List.of();
        navigationNpc = null;
    }
}
