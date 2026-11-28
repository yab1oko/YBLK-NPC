package com.ksorgh.yblknpc.trade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.TradeData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModMenus;

/**
 * The trading menu: a list of offers bought with buttons, next to the player's inventory. Costs are taken
 * straight from the inventory, so there are no payment slots to fill. Button id = offer index * 2 (+1 for "all").
 */
public class NpcTradeMenu extends AbstractContainerMenu {
    public static final int WIDTH = 300;
    public static final int PLAYER_X = 8 + (WIDTH - 16 - 162) / 2;
    public static final int PLAYER_Y = 150;
    public static final int HEIGHT = PLAYER_Y + 76 + 8;

    private final int entityId;
    @Nullable
    private final NpcEntity npc;
    private final TradeData offers = new TradeData();
    private CompoundTag offersTag = new CompoundTag();
    private int version;

    public static NpcTradeMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        CompoundTag offers = buf.readNbt();
        NpcTradeMenu menu = new NpcTradeMenu(id, inventory, entityId, null);
        menu.setOffers(offers != null ? offers : new CompoundTag());
        return menu;
    }

    public NpcTradeMenu(int id, Inventory inventory, NpcEntity npc) {
        this(id, inventory, npc.getId(), npc);
    }

    private NpcTradeMenu(int id, Inventory inventory, int entityId, @Nullable NpcEntity npc) {
        super(ModMenus.NPC_TRADE.get(), id);
        this.entityId = entityId;
        this.npc = npc;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, PLAYER_X + col * 18, PLAYER_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, PLAYER_X + col * 18, PLAYER_Y + 58));
        }
    }

    public int entityId() {
        return entityId;
    }

    /** Client copy of the offers, refreshed after every purchase. */
    public TradeData offers() {
        return offers;
    }

    public CompoundTag offersTag() {
        return offersTag;
    }

    public int version() {
        return version;
    }

    public void setOffers(CompoundTag tag) {
        offersTag = tag;
        offers.load(tag);
        var entries = tag.getList("Offers", 10);
        for (int i = 0; i < offers.offers.size() && i < entries.size(); i++) {
            var entry = entries.getCompound(i);
            var offer = offers.offers.get(i);
            // A marked-up barter cost can exceed the signed byte in vanilla ItemStack NBT.
            if (!offer.costA.isEmpty() && entry.contains("QuotedA")) offer.costA.setCount(entry.getInt("QuotedA"));
            if (!offer.costB.isEmpty() && entry.contains("QuotedB")) offer.costB.setCount(entry.getInt("QuotedB"));
        }
        version++;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (npc != null && player instanceof ServerPlayer serverPlayer) {
            TradeService.buy(serverPlayer, npc, id >> 1, (id & 1) == 1);
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return npc == null || npc.isAlive() && npc.distanceToSqr(player) < TradeService.MAX_DISTANCE * TradeService.MAX_DISTANCE;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }
}
