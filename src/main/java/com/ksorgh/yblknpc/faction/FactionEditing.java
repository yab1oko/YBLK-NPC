package com.ksorgh.yblknpc.faction;

import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

public final class FactionEditing {
    public static final String CHANNEL_RULES = "faction_reputation_rules";
    public static final String CHANNEL_CREATE = "faction_create";
    public static final String CHANNEL_UPDATE = "faction_update";
    public static final String CHANNEL_DELETE = "faction_delete";
    public static final String CHANNEL_MOBS = "faction_mobs";

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_RULES, (player, tag) -> {
            if (!allowed(player)) return;
            FactionManager manager = FactionManager.get(player.server);
            manager.rules().load(tag);
            manager.changed();
        });
        NbtTransfer.registerServer(CHANNEL_CREATE, (player, tag) -> {
            if (allowed(player)) {
                Faction created = FactionManager.get(player.server).create(tag.getString("Name"), tag.getInt("Color") & 0xFFFFFF);
                if (created == null) {
                    player.displayClientMessage(Lang.msg("faction.exists").withStyle(ChatFormatting.RED), true);
                }
            }
        });
        NbtTransfer.registerServer(CHANNEL_UPDATE, (player, tag) -> {
            if (allowed(player)) {
                FactionManager.get(player.server).update(tag.getString("Id"), tag);
            }
        });
        NbtTransfer.registerServer(CHANNEL_DELETE, (player, tag) -> {
            if (allowed(player)) {
                FactionManager.get(player.server).delete(tag.getString("Id"));
            }
        });
        NbtTransfer.registerServer(CHANNEL_MOBS, (player, tag) -> {
            if (allowed(player)) {
                FactionManager.get(player.server).updateMobs(tag);
            }
        });
    }

    private static boolean allowed(ServerPlayer player) {
        if (!NpcPermissions.canEdit(player)) {
            player.displayClientMessage(Lang.msg("no_permission").withStyle(ChatFormatting.RED), true);
            return false;
        }
        return true;
    }

}
