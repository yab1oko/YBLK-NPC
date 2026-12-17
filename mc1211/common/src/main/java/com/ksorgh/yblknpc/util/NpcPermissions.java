package com.ksorgh.yblknpc.util;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import com.ksorgh.yblknpc.config.ServerConfig;

public final class NpcPermissions {
    private NpcPermissions() {
    }

    /** Server side only: the server config is not available on a remote client. */
    public static boolean canEdit(Player player) {
        return player.hasPermissions(ServerConfig.EDIT_PERMISSION_LEVEL.get())
                || ServerConfig.CREATIVE_PLAYERS_CAN_EDIT.get() && player.isCreative();
    }

    /** False if the data holds a "run command" action and the player may not run commands at that level. */
    public static boolean canSaveCommands(ServerPlayer player, Tag data) {
        return player.hasPermissions(ServerConfig.COMMAND_PERMISSION_LEVEL.get()) || !containsCommand(data, 0);
    }

    /** The same check for command sources such as {@code /npc import}. */
    public static boolean canUseCommands(CommandSourceStack source, Tag data) {
        return source.hasPermission(ServerConfig.COMMAND_PERMISSION_LEVEL.get()) || !containsCommand(data, 0);
    }

    public static void denyCommands(ServerPlayer player) {
        player.displayClientMessage(Lang.msg("no_command_permission").withStyle(ChatFormatting.RED), false);
    }

    private static boolean containsCommand(Tag tag, int depth) {
        if (depth > 64) {
            return true;
        }
        if (tag instanceof CompoundTag compound) {
            if ("command".equals(compound.getString("Type"))) {
                return true;
            }
            for (String key : compound.getAllKeys()) {
                Tag child = compound.get(key);
                if ((child instanceof CompoundTag || child instanceof ListTag) && containsCommand(child, depth + 1)) {
                    return true;
                }
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) {
                if (containsCommand(child, depth + 1)) {
                    return true;
                }
            }
        }
        return false;
    }
}
