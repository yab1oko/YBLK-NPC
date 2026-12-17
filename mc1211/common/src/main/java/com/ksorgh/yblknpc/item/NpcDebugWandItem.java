package com.ksorgh.yblknpc.item;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.debug.NpcDebug;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

/**
 * NPC Debug Wand (operators only): right-click opens the management screen with every loaded NPC; while held, the
 * overlay shows NPC paths, aggro radii and faction colours.
 */
public class NpcDebugWandItem extends Item implements NpcTool {
    public NpcDebugWandItem(Properties properties) {
        super(properties);
    }

    public static boolean isHolding(Player player) {
        return player.getMainHandItem().getItem() instanceof NpcDebugWandItem || player.getOffhandItem().getItem() instanceof NpcDebugWandItem;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (!NpcDebug.allowed(serverPlayer)) {
                serverPlayer.displayClientMessage(Lang.msg("debug.operators_only").withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(stack);
            }
            if(player.isShiftKeyDown()&&PathToolItem.selected(stack)!=null){com.ksorgh.yblknpc.platform.StackData.update(stack,tag->{tag.remove("Npc");tag.remove("NpcName");});serverPlayer.displayClientMessage(Lang.gui("debug.route.cleared"),true);return InteractionResultHolder.consume(stack);}
            NpcDebug.sendList(serverPlayer, true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Clicking an NPC opens the screen too, instead of talking to it. */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if(player.isShiftKeyDown()&&target instanceof com.ksorgh.yblknpc.entity.NpcEntity npc){
            if(player instanceof ServerPlayer serverPlayer&&NpcDebug.allowed(serverPlayer)){PathToolItem.select(player.getItemInHand(hand),npc);com.ksorgh.yblknpc.entity.PathEditing.sendView(serverPlayer,npc);serverPlayer.displayClientMessage(Lang.gui("debug.route.selected",npc.getName()),true);}
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        use(player.level(), player, hand);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context){return PathToolItem.selected(context.getItemInHand())!=null?PathToolItem.editPoint(context):InteractionResult.PASS;}

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext level, List<Component> lines, TooltipFlag flag) {
        lines.add(Lang.gui("debug.item.tooltip").withStyle(ChatFormatting.GRAY));
        lines.add(Lang.gui("debug.item.overlay").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Lang.gui("debug.item.operators").withStyle(ChatFormatting.DARK_RED));
        lines.add(Lang.gui("debug.route.tooltip").withStyle(ChatFormatting.AQUA));
    }
}
