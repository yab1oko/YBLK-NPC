package com.ksorgh.yblknpc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.PathEditing;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.List;
import java.util.UUID;

/**
 * Places waypoints: right-click an NPC to select it, right-click blocks to add points, sneak + right-click a block
 * to remove the nearest point, sneak + right-click the air to undo the last one.
 */
public class PathToolItem extends Item implements NpcTool {
    private static final String TAG_NPC = "Npc";
    private static final String TAG_NAME = "NpcName";

    public PathToolItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static UUID selected(ItemStack stack) {
        CompoundTag tag = com.ksorgh.yblknpc.platform.StackData.data(stack);
        return tag != null && tag.hasUUID(TAG_NPC) ? tag.getUUID(TAG_NPC) : null;
    }

    public static void select(ItemStack stack, NpcEntity npc) {
        com.ksorgh.yblknpc.platform.StackData.update(stack,tag -> {
        tag.putUUID(TAG_NPC, npc.getUUID());
        tag.putString(TAG_NAME, npc.getName().getString());
        });
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof NpcEntity npc)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if (!NpcPermissions.canEdit(player)) {
            NpcEditing.denyPermission(serverPlayer);
            return InteractionResult.FAIL;
        }
        // The stack passed in is a copy in creative mode, so the held stack itself is changed.
        select(player.getItemInHand(hand), npc);
        player.displayClientMessage(Lang.msg("path.selected", npc.getDisplayName(), npc.behavior().waypoints.size())
                .withStyle(ChatFormatting.GREEN), true);
        PathEditing.sendView(serverPlayer, npc);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return editPoint(context);
    }

    public static InteractionResult editPoint(UseOnContext context){
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        NpcEntity npc = selectedNpc(serverPlayer, context.getItemInHand());
        if (npc == null) {
            return InteractionResult.FAIL;
        }
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = context.getLevel().getBlockState(clicked).getCollisionShape(context.getLevel(), clicked).isEmpty()
                ? clicked : clicked.relative(context.getClickedFace());
        BehaviorData behavior = npc.behavior();
        if (player.isShiftKeyDown()) {
            int nearest = nearestWaypoint(behavior, pos);
            if (nearest < 0) {
                player.displayClientMessage(Lang.msg("path.none_near").withStyle(ChatFormatting.YELLOW), true);
            } else {
                behavior.waypoints.remove(nearest);
                npc.pathState().reset();
                player.displayClientMessage(Lang.msg("path.removed", nearest + 1).withStyle(ChatFormatting.YELLOW), true);
            }
        } else if (behavior.waypoints.size() >= BehaviorData.MAX_WAYPOINTS) {
            player.displayClientMessage(Lang.msg("path.full", BehaviorData.MAX_WAYPOINTS).withStyle(ChatFormatting.RED), true);
        } else {
            behavior.waypoints.add(new BehaviorData.Waypoint(pos.immutable(), 0));
            boolean switched = false;
            if (behavior.movement != BehaviorData.Movement.PATH) {
                behavior.movement = BehaviorData.Movement.PATH;
                npc.pathState().reset();
                switched = true;
            }
            // A path walked "once" starts again when it gets new points.
            npc.pathState().finished = false;
            player.displayClientMessage(Lang.msg(switched ? "path.added_switched" : "path.added", behavior.waypoints.size(),
                    pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.GREEN), true);
        }
        PathEditing.sendView(serverPlayer, npc);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer) || !player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        NpcEntity npc = selectedNpc(serverPlayer, stack);
        if (npc != null) {
            List<BehaviorData.Waypoint> waypoints = npc.behavior().waypoints;
            if (!waypoints.isEmpty()) {
                waypoints.remove(waypoints.size() - 1);
                npc.pathState().reset();
                player.displayClientMessage(Lang.msg("path.undone", waypoints.size()).withStyle(ChatFormatting.YELLOW), true);
                PathEditing.sendView(serverPlayer, npc);
            }
        }
        return InteractionResultHolder.consume(stack);
    }

    @Nullable
    private static NpcEntity selectedNpc(ServerPlayer player, ItemStack stack) {
        if (!NpcPermissions.canEdit(player)) {
            NpcEditing.denyPermission(player);
            return null;
        }
        UUID id = selected(stack);
        if (id == null) {
            player.displayClientMessage(Lang.msg("path.no_selection").withStyle(ChatFormatting.RED), true);
            return null;
        }
        NpcEntity npc = NpcEditing.find(player.server, -1, id);
        if (npc == null) {
            player.displayClientMessage(Lang.msg("editor.npc_gone").withStyle(ChatFormatting.RED), true);
            return null;
        }
        if (npc.level() != player.level()) {
            player.displayClientMessage(Lang.msg("editor.other_dimension").withStyle(ChatFormatting.RED), true);
            return null;
        }
        return npc;
    }

    private static int nearestWaypoint(BehaviorData behavior, BlockPos pos) {
        int best = -1;
        double bestDistance = 3.5 * 3.5;
        for (int i = 0; i < behavior.waypoints.size(); i++) {
            double distance = behavior.waypoints.get(i).pos.distSqr(pos);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = com.ksorgh.yblknpc.platform.StackData.data(stack);
        if (tag != null && tag.contains(TAG_NAME)) {
            tooltip.add(Lang.msg("path.tooltip.selected", tag.getString(TAG_NAME)).withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("tooltip.yblk_npc.path_tool.select").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.path_tool.add").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.path_tool.remove").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.path_tool.undo").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return selected(stack) != null;
    }
}
