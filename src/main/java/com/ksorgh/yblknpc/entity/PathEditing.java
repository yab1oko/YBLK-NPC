package com.ksorgh.yblknpc.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.NpcPermissions;

/** Sends waypoint previews to editors holding the Path Tool, so the client can draw the path in the world. */
public final class PathEditing {
    public static final String CHANNEL_VIEW = "path_view";
    public static final String CHANNEL_REQUEST = "path_view_request";

    private PathEditing() {
    }

    public static void init() {
        NbtTransfer.registerServer(CHANNEL_REQUEST, (player, tag) -> {
            if (!tag.hasUUID("Npc") || !NpcPermissions.canEdit(player)) {
                return;
            }
            NpcEntity npc = NpcEditing.find(player.server, -1, tag.getUUID("Npc"));
            if (npc != null) {
                sendView(player, npc);
            } else {
                CompoundTag gone = new CompoundTag();
                gone.putUUID("Npc", tag.getUUID("Npc"));
                gone.putBoolean("Missing", true);
                NbtTransfer.sendToPlayer(player, CHANNEL_VIEW, gone);
            }
        });
    }

    public static void sendView(ServerPlayer player, NpcEntity npc) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Npc", npc.getUUID());
        tag.putString("Dimension", npc.level().dimension().location().toString());
        BehaviorData behavior = npc.behavior();
        ListTag points = new ListTag();
        for (BehaviorData.Waypoint waypoint : behavior.waypoints) {
            CompoundTag point = new CompoundTag();
            NbtUtil.putPos(point, "Pos", waypoint.pos);
            point.putInt("Wait", waypoint.wait);
            points.add(point);
        }
        tag.put("Waypoints", points);
        NbtUtil.putEnum(tag, "Mode", behavior.pathMode);
        tag.putInt("Current", npc.pathState().index);
        NbtUtil.putPos(tag, "Home", behavior.home);
        NbtTransfer.sendToPlayer(player, CHANNEL_VIEW, tag);
    }
}
