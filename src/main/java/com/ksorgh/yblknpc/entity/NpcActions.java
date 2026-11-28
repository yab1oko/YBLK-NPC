package com.ksorgh.yblknpc.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import com.ksorgh.yblknpc.registry.ModItems;
import com.ksorgh.yblknpc.item.PathToolItem;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Editor commands sent with {@link com.ksorgh.yblknpc.network.NpcActionPacket}; every one requires edit rights. */
public final class NpcActions {
    public interface Handler {
        void run(ServerPlayer player, NpcEntity npc, CompoundTag data);
    }

    private static final Map<String, Handler> HANDLERS = new HashMap<>();

    static {
        register("reopen", (player, npc, data) -> NpcEditing.open(player, npc));
        register("heal", (player, npc, data) -> {
            npc.setHealth(npc.getMaxHealth());
            npc.clearFire();
            npc.removeAllEffects();
            player.displayClientMessage(Lang.msg("editor.healed", npc.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
        });
        register("teleport_to", (player, npc, data) -> {
            if (npc.level() instanceof ServerLevel level) {
                player.teleportTo(level, npc.getX(), npc.getY(), npc.getZ(), player.getYRot(), player.getXRot());
            }
        });
        register("summon", (player, npc, data) -> {
            if (npc.level() != player.level()) {
                player.displayClientMessage(Lang.msg("editor.other_dimension").withStyle(ChatFormatting.RED), true);
                return;
            }
            NpcTeleport.teleport(npc, player.serverLevel(), player.getX(), player.getY(), player.getZ(), npc.getYRot(), true);
        });
        register("give_path_tool", (player, npc, data) -> {
            ItemStack tool = new ItemStack(ModItems.PATH_TOOL.get());
            PathToolItem.select(tool, npc);
            if (!player.getInventory().add(tool)) {
                player.drop(tool, false);
            }
            PathEditing.sendView(player, npc);
        });
        EditorTools.install();
        register("remove", (player, npc, data) -> {
            player.displayClientMessage(Lang.msg("editor.removed", npc.getDisplayName()).withStyle(ChatFormatting.YELLOW), true);
            npc.discard();
        });
    }

    private NpcActions() {
    }

    public static void init() {}

    public static void register(String action, Handler handler) {
        HANDLERS.put(action, handler);
    }

    public static void handle(ServerPlayer player, int entityId, String action, CompoundTag data) {
        Handler handler = HANDLERS.get(action);
        if (handler == null) {
            return;
        }
        if (!NpcPermissions.canEdit(player)) {
            NpcEditing.denyPermission(player);
            return;
        }
        NpcEntity npc = NpcEditing.find(player.server, entityId, data.hasUUID("Uuid") ? data.getUUID("Uuid") : null);
        if (npc == null) {
            player.displayClientMessage(Lang.msg("editor.npc_gone").withStyle(ChatFormatting.RED), true);
            return;
        }
        handler.run(player, npc, data);
    }
}
