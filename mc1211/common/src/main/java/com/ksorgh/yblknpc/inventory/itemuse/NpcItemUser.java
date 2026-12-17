package com.ksorgh.yblknpc.inventory.itemuse;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.inventory.NpcInventory;

/**
 * Runs the item use handlers for one NPC and takes care of the bookkeeping: food or a potion from the inventory is
 * taken into the main hand while it is eaten or drunk (the weapon is put away meanwhile, so the NPC never eats with a
 * rifle in its hands) and the weapon comes back afterwards. While eating or drinking the NPC does not attack.
 */
public final class NpcItemUser {
    private final NpcEntity npc;
    /** What the borrowed hand held before (the weapon), given back after eating or drinking. */
    private ItemStack stashed = ItemStack.EMPTY;
    private boolean borrowed;
    private boolean copiedPotion;
    private InteractionHand borrowedHand = InteractionHand.MAIN_HAND;
    private int blockTicks;
    private int potionCooldown;
    private int throwCooldown;
    private int switchCooldown;

    public NpcItemUser(NpcEntity npc) {
        this.npc = npc;
    }

    /** Called every tick on the server. */
    public void tick() {
        if (potionCooldown > 0) {
            potionCooldown--;
        }
        if (throwCooldown > 0) {
            throwCooldown--;
        }
        if (switchCooldown > 0) {
            switchCooldown--;
        }
        if (npc.isUsingItem()) {
            if (npc.getUseItem().getUseAnimation() == UseAnim.BLOCK && --blockTicks <= 0) {
                npc.stopUsingItem();
            }
            return;
        }
        if (borrowed) {
            // Use was interrupted: the meal goes back and the weapon returns to the hand.
            returnBorrowed();
        }
        if (npc.tickCount % 4 != 0) {
            return;
        }
        for (ItemUseHandler handler : ItemUseHandlers.all()) {
            if (handler.tryUse(npc, this)) {
                return;
            }
        }
    }

    /**
     * Starts eating or drinking the item in an inventory slot: the weapon in the main hand is put away and the item
     * is taken into that hand, so the eating animation, sounds and particles are the usual ones.
     */
    public boolean consumeFromInventory(int slot) {
        NpcInventory inventory = npc.inventory();
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty() || borrowed) {
            return false;
        }
        boolean potion = stack.getItem() instanceof net.minecraft.world.item.PotionItem;
        if (potion && !potionAttackReady()) return false;
        copiedPotion = potion && npc.inventorySettings().unlimitedPotions;
        ItemStack single = copiedPotion ? stack.copyWithCount(1) : stack.split(1);
        if (potion) reservePotionAttack();
        inventory.setChanged();
        stashed = npc.getMainHandItem();
        borrowed = true;
        borrowedHand = InteractionHand.MAIN_HAND;
        npc.setItemInHand(InteractionHand.MAIN_HAND, single);
        npc.startUsingItem(InteractionHand.MAIN_HAND);
        return true;
    }

    /** Whether the NPC is eating or drinking right now (it does not attack meanwhile). */
    public boolean isConsuming() {
        return borrowed;
    }

    /** After eating or drinking: the leftover (bowl, bottle) goes to the inventory and the weapon comes back. */
    public void onFinishedUsing(InteractionHand hand) {
        if (borrowed && hand == borrowedHand) {
            returnBorrowed();
        }
    }

    private void returnBorrowed() {
        ItemStack leftover = npc.getItemInHand(borrowedHand);
        npc.setItemInHand(borrowedHand, stashed);
        stashed = ItemStack.EMPTY;
        borrowed = false;
        boolean restoreLeftover = !copiedPotion;
        copiedPotion = false;
        if (restoreLeftover && !leftover.isEmpty()) {
            ItemStack rest = npc.inventory().add(leftover);
            if (!rest.isEmpty()) {
                npc.spawnAtLocation(rest);
            }
        }
    }

    /** Raises the shield in the offhand for a while. */
    public void block(int ticks) {
        blockTicks = ticks;
        npc.startUsingItem(InteractionHand.OFF_HAND);
    }

    public boolean potionAttackReady() {
        return npc.rangedState().ready(npc.level().getGameTime());
    }

    public void reservePotionAttack() {
        npc.rangedState().fired(npc.level().getGameTime(), npc.combat().rangedCooldown);
    }

    public boolean potionReady() {
        return potionCooldown <= 0;
    }

    public void potionUsed(int cooldown) {
        potionCooldown = cooldown;
    }

    public boolean throwReady() {
        return throwCooldown <= 0;
    }

    public void thrown(int cooldown) {
        throwCooldown = cooldown;
    }

    public boolean switchReady() {
        return switchCooldown <= 0;
    }

    public void switched() {
        switchCooldown = 30;
    }

    /** Swaps an inventory slot with a hand; returns true if something moved. */
    public boolean swapIntoHand(int slot, InteractionHand hand) {
        NpcInventory inventory = npc.inventory();
        ItemStack fromInventory = inventory.getItem(slot);
        ItemStack inHand = npc.getItemInHand(hand);
        inventory.setItem(slot, inHand);
        npc.setItemInHand(hand, fromInventory);
        return !fromInventory.isEmpty() || !inHand.isEmpty();
    }

    /** The item the borrowed hand held, so the weapon is not lost if the world is saved mid-meal. */
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("CopiedPotion", copiedPotion);
        tag.putBoolean("Borrowed", borrowed);
        if (borrowed) {
            tag.putString("Hand", borrowedHand == InteractionHand.MAIN_HAND ? "main" : "off");
            if (!stashed.isEmpty()) {
                tag.put("Stashed", com.ksorgh.yblknpc.platform.StackData.save(stashed));
            }
        }
        return tag;
    }

    public void load(CompoundTag tag) {
        copiedPotion = tag.getBoolean("CopiedPotion");
        borrowed = tag.getBoolean("Borrowed");
        if (!borrowed) {
            stashed = ItemStack.EMPTY;
        } else if (tag.contains("StashedOffhand") || !tag.contains("Hand")) {
            // Saved by version 1.0, which ate from the offhand.
            borrowedHand = InteractionHand.OFF_HAND;
            stashed = com.ksorgh.yblknpc.platform.StackData.load(tag.getCompound("StashedOffhand"));
        } else {
            borrowedHand = tag.getString("Hand").equals("off") ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            stashed = com.ksorgh.yblknpc.platform.StackData.load(tag.getCompound("Stashed"));
        }
    }
}
