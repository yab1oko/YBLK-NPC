package com.ksorgh.yblknpc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.util.Lang;

import java.util.List;

/** The mod's coin: right-click puts the stack into the wallet (sneak: one coin). {@code /wallet withdraw} gives coins back. */
public class CoinItem extends Item {
    public CoinItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (!Currency.matches(stack)) {
                // Another item is this world's currency; the coin is just a coin here.
                player.displayClientMessage(Lang.msg("wallet.not_currency", Currency.stack(1).getHoverName()).withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.pass(stack);
            }
            long amount = Currency.depositStack(serverPlayer, stack, player.isShiftKeyDown() ? 1 : stack.getCount());
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7F, 1.6F);
            player.displayClientMessage(Lang.msg("wallet.deposited", Currency.format(amount),
                    Currency.format(PlayerNpcData.get(serverPlayer).money())).withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.yblk_npc.coin.deposit").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.coin.withdraw").withStyle(ChatFormatting.DARK_GRAY));
    }
}
