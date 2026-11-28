package com.ksorgh.yblknpc.inventory;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.LivingEntity;
import java.util.List;
import java.util.function.Supplier;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModMenus;

/**
 * Edits an NPC's equipment and inventory. Layout: armor column on the left, both hands next to it, the NPC's
 * inventory grid on the right and the player's inventory below.
 */
public class NpcInventoryMenu extends AbstractContainerMenu {
    public static final int GRID_X = 58;
    public static final int TOP = 20;
    public static final int WIDTH = GRID_X + 9 * 18 + 8;

    private final Container equipment;
    private final Container inventory;
    private final int size;
    private final int entityId;
    @Nullable
    private final NpcEntity npc;
    private final int playerInventoryY;
    private final int npcSlots;
    private final int gridEnd;
    private final List<CurioSlots.Group> curios;
    private final int curioColumns;

    public static NpcInventoryMenu fromNetwork(int id, Inventory playerInventory, FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        int size = buf.readVarInt();
        List<CurioSlots.Group> curios = CurioSlots.read(buf);
        return new NpcInventoryMenu(id, playerInventory, new SimpleContainer(NpcEquipmentContainer.SLOTS.length),
                new SimpleContainer(NpcInventory.MAX_SIZE), size, entityId, null, curios,
                new SimpleContainer(Math.max(1, CurioSlots.total(curios))));
    }

    public NpcInventoryMenu(int id, Inventory playerInventory, Container equipment, Container inventory, int size,
                            int entityId, @Nullable NpcEntity npc) {
        this(id, playerInventory, equipment, inventory, size, entityId, npc, List.of(), new SimpleContainer(1));
    }

    /** With Curios slots ({@code curios} groups backed by {@code curioContainer}) in columns right of the grid. */
    public NpcInventoryMenu(int id, Inventory playerInventory, Container equipment, Container inventory, int size,
                            int entityId, @Nullable NpcEntity npc, List<CurioSlots.Group> curios, Container curioContainer) {
        super(ModMenus.NPC_INVENTORY.get(), id);
        this.equipment = equipment;
        this.inventory = inventory;
        this.size = Math.max(9, Math.min(NpcInventory.MAX_SIZE, size));
        this.entityId = entityId;
        this.npc = npc;
        Player player = playerInventory.player;

        ResourceLocation[] armorIcons = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
                InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS};
        for (int i = 0; i < 4; i++) {
            EquipmentSlot slotType = NpcEquipmentContainer.SLOTS[i];
            ResourceLocation icon = armorIcons[i];
            addSlot(new Slot(equipment, i, 8, TOP + i * 18) {
                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    // Anything may be worn on the head, as with commands; the rest must fit the slot.
                    return slotType == EquipmentSlot.HEAD || stack.canEquip(slotType, player)
                            || Mob.getEquipmentSlotForItem(stack) == slotType;
                }

                @Override
                public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                    return Pair.of(InventoryMenu.BLOCK_ATLAS, icon);
                }
            });
        }
        addSlot(new Slot(equipment, 4, 30, TOP + 36));
        addSlot(new Slot(equipment, 5, 30, TOP + 54) {
            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD);
            }
        });

        int rows = this.size / 9;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, row * 9 + col, GRID_X + col * 18, TOP + row * 18));
            }
        }
        gridEnd = 6 + this.size;

        this.curios = curios;
        int columnRows = Math.max(4, rows);
        int curioIndex = 0;
        Supplier<LivingEntity> wearer = () -> npc != null ? npc
                : player.level().getEntity(entityId) instanceof LivingEntity living ? living : null;
        for (CurioSlots.Group group : curios) {
            for (int i = 0; i < group.count(); i++) {
                int column = curioIndex / columnRows;
                int row = curioIndex % columnRows;
                addSlot(new CurioSlots.CurioSlot(curioContainer, curioIndex, WIDTH + 2 + column * 18, TOP + row * 18, group, i,
                        wearer));
                curioIndex++;
            }
        }
        curioColumns = (curioIndex + columnRows - 1) / columnRows;
        npcSlots = gridEnd + curioIndex;

        playerInventoryY = TOP + Math.max(rows * 18, 72) + 16;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, GRID_X + col * 18, playerInventoryY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, GRID_X + col * 18, playerInventoryY + 58));
        }
    }

    public int entityId() {
        return entityId;
    }

    public int npcSize() {
        return size;
    }

    /** Width of the menu, wider when there are Curios columns. */
    public int width() {
        return WIDTH + (curioColumns > 0 ? curioColumns * 18 + 8 : 0);
    }

    public boolean hasCurios() {
        return curioColumns > 0;
    }

    public int playerInventoryY() {
        return playerInventoryY;
    }

    public int imageHeight() {
        return playerInventoryY + 76 + 8;
    }

    @Override
    public boolean stillValid(Player player) {
        if (npc == null) {
            return true;
        }
        return npc.isAlive() && npc.level() == player.level() && npc.distanceToSqr(player) < 96 * 96;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < npcSlots) {
            if (!moveItemStackTo(stack, npcSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            EquipmentSlot target = Mob.getEquipmentSlotForItem(stack);
            if (target.getType() == EquipmentSlot.Type.ARMOR) {
                int armorIndex = 3 - target.getIndex();
                moved = !slots.get(armorIndex).hasItem() && moveItemStackTo(stack, armorIndex, armorIndex + 1, false);
            }
            // Curio slots first, for items that fit one, then the inventory grid.
            if (!moved && npcSlots > gridEnd) {
                moved = moveItemStackTo(stack, gridEnd, npcSlots, false) && stack.isEmpty();
            }
            if (!moved && !moveItemStackTo(stack, 6, gridEnd, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }
}
