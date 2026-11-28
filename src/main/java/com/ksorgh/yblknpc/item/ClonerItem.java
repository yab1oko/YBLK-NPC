package com.ksorgh.yblknpc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.util.List;

/**
 * Right-click an NPC to save it as a template, sneak-right-click to copy it on the spot, right-click a block to
 * place an NPC from a template there.
 */
public class ClonerItem extends Item implements NpcTool {
    public ClonerItem(Properties properties) {
        super(properties);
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
        if (player.isShiftKeyDown()) {
            Vec3 pos = npc.position().add(npc.getLookAngle().yRot(Mth.HALF_PI).normalize());
            NpcEntity copy = NpcTemplates.spawn(serverPlayer.serverLevel(), NpcTemplates.capture(npc), npc.blockPosition(), pos, npc.getYRot());
            player.displayClientMessage(copy != null ? Lang.msg("template.cloned", npc.getDisplayName()).withStyle(ChatFormatting.GREEN)
                    : Lang.msg("spawn_failed").withStyle(ChatFormatting.RED), true);
        } else {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Npc", npc.getId());
            tag.putString("Name", npc.getName().getString());
            NbtTransfer.sendToPlayer(serverPlayer, NpcTemplates.CHANNEL_CLONER_SAVE, tag);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if (!NpcPermissions.canEdit(player)) {
            NpcEditing.denyPermission(serverPlayer);
            return InteractionResult.FAIL;
        }
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        CompoundTag tag = new CompoundTag();
        tag.putDouble("X", pos.getX() + 0.5);
        tag.putDouble("Y", pos.getY());
        tag.putDouble("Z", pos.getZ() + 0.5);
        tag.putFloat("Yaw", Mth.wrapDegrees(player.getYRot() + 180.0F));
        tag.put("Templates", NpcTemplates.indexList(level.getServer()));
        NbtTransfer.sendToPlayer(serverPlayer, NpcTemplates.CHANNEL_CLONER_OPEN, tag);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.yblk_npc.cloner.save").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.cloner.copy").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.cloner.place").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.npc_wand.permission").withStyle(ChatFormatting.DARK_GRAY));
    }
}
