package com.ksorgh.yblknpc.role;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.data.RoleData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;

import java.util.ArrayList;
import java.util.List;

/** Banking, transport fares and area healing shared by both loaders. */
public final class NpcServices {
    private NpcServices() {}

    public static void bank(ServerPlayer player, NpcEntity npc) {
        RoleData role = npc.role();
        // Sneak-clicking a banker with currency in hand puts it into the wallet.
        if (player.isShiftKeyDown() && Currency.matches(player.getMainHandItem())) {
            long amount = Currency.depositStack(player, player.getMainHandItem(), player.getMainHandItem().getCount());
            player.displayClientMessage(Lang.msg("wallet.deposited", Currency.format(amount),
                    Currency.format(PlayerNpcData.get(player).money())).withStyle(ChatFormatting.GOLD), true);
            player.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7F, 1.6F);
        } else {
            openBank(player, npc, role);
        }
    }

    // ---- bank --------------------------------------------------------------------------------------------------

    private static void openBank(ServerPlayer player, NpcEntity npc, RoleData role) {
        int rows = Mth.clamp(role.bankRows, 1, 6);
        BankContainer container = new BankContainer(npc, PlayerNpcData.get(player), role.bankId, rows);
        MenuType<ChestMenu> type = switch (rows) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChestMenu(type, id, inventory, container, rows),
                Lang.gui("role.bank.title", npc.getName())));
    }

    /** A view of one bank of one player; slots beyond its size (from a bigger bank earlier) are kept untouched. */
    private static final class BankContainer extends SimpleContainer {
        private final NpcEntity npc;
        private final PlayerNpcData data;
        private final String bankId;

        BankContainer(NpcEntity npc, PlayerNpcData data, String bankId, int rows) {
            super(rows * 9);
            this.npc = npc;
            this.data = data;
            this.bankId = bankId;
            ListTag stored = data.bank(bankId);
            for (int i = 0; i < stored.size(); i++) {
                CompoundTag entry = stored.getCompound(i);
                int slot = entry.getInt("Slot");
                if (slot >= 0 && slot < getContainerSize()) {
                    setItem(slot, com.ksorgh.yblknpc.platform.StackData.load(entry));
                }
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return npc.isAlive() && player.distanceToSqr(npc) < 64.0;
        }

        @Override
        public void stopOpen(Player player) {
            super.stopOpen(player);
            ListTag list = new ListTag();
            ListTag stored = data.bank(bankId);
            for (int i = 0; i < stored.size(); i++) {
                if (stored.getCompound(i).getInt("Slot") >= getContainerSize()) {
                    list.add(stored.getCompound(i));
                }
            }
            for (int slot = 0; slot < getContainerSize(); slot++) {
                ItemStack stack = getItem(slot);
                if (!stack.isEmpty()) {
                    CompoundTag entry = com.ksorgh.yblknpc.platform.StackData.save(stack);
                    entry.putInt("Slot", slot);
                    list.add(entry);
                }
            }
            data.setBank(bankId, list);
        }
    }

    static boolean pay(ServerPlayer player, ItemStack item, long price) {
        boolean hasItems = item.isEmpty() || countItems(player, item) >= item.getCount();
        long currencyInItem = !item.isEmpty() && Currency.matches(item) ? item.getCount() : 0;
        if (!hasItems || !Currency.canPay(player, price + currencyInItem)) {
            player.displayClientMessage(Lang.msg("role.cannot_afford").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!item.isEmpty()) {
            int remaining = item.getCount();
            for (List<ItemStack> list : List.of(player.getInventory().items, player.getInventory().offhand)) {
                for (ItemStack stack : list) {
                    if (remaining > 0 && ItemStack.isSameItem(stack, item)) {
                        int taken = Math.min(remaining, stack.getCount());
                        stack.shrink(taken);
                        remaining -= taken;
                    }
                }
            }
            player.getInventory().setChanged();
        }
        if (price > 0) {
            Currency.pay(player, price);
        }
        return true;
    }

    private static int countItems(ServerPlayer player, ItemStack item) {
        int count = 0;
        for (List<ItemStack> list : List.of(player.getInventory().items, player.getInventory().offhand)) {
            for (ItemStack stack : list) {
                if (ItemStack.isSameItem(stack, item)) {
                    count += stack.getCount();
                }
            }
        }
        return count;
    }

    // ---- transporter -------------------------------------------------------------------------------------------

    public static void sendTransport(ServerPlayer player, NpcEntity npc) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Npc", npc.getId());
        tag.putString("Name", npc.getName().getString());
        ListTag list = new ListTag();
        for (RoleData.Destination destination : npc.role().destinations) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Name", destination.name);
            entry.putLong("Price", destination.price);
            entry.putString("Dimension", destination.dimension);
            list.add(entry);
        }
        tag.put("Destinations", list);
        NbtTransfer.sendToPlayer(player, "role_transport", tag);
    }

    public static void travel(ServerPlayer player, CompoundTag tag) {
        Entity entity = player.serverLevel().getEntity(tag.getInt("Npc"));
        NpcEntity npc = entity instanceof NpcEntity candidate && candidate.isAlive() && candidate.distanceToSqr(player) < 100 ? candidate : null;
        int index = tag.getInt("Index");
        if (npc == null || npc.role().type != RoleTypes.TRANSPORTER || index < 0 || index >= npc.role().destinations.size()) {
            return;
        }
        if (Reputation.hostile(npc, player)) {
            player.displayClientMessage(Lang.msg("role.transporter.refuses", npc.getName()).withStyle(ChatFormatting.RED), true);
            return;
        }
        RoleData.Destination destination = npc.role().destinations.get(index);
        ResourceLocation dimension = ResourceLocation.tryParse(destination.dimension);
        ServerLevel level = dimension != null ? player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension)) : null;
        if (level == null) {
            player.displayClientMessage(Lang.msg("role.transporter.unknown_place").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (!pay(player, ItemStack.EMPTY, destination.price)) {
            return;
        }
        player.teleportTo(level, destination.x, destination.y, destination.z, destination.yaw, player.getXRot());
        level.playSound(null, destination.x, destination.y, destination.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.0F);
        player.sendSystemMessage(Lang.msg("role.transporter.arrived", destination.name.isBlank() ? Lang.gui("role.transporter.unnamed")
                : Component.literal(destination.name)));
    }

    // ---- healer ------------------------------------------------------------------------------------------------

    public static void heal(NpcEntity npc, RoleData role) {
        if ((npc.tickCount / 20) % role.healInterval != 0 || !(npc.level() instanceof ServerLevel level)) {
            return;
        }
        AABB area = npc.getBoundingBox().inflate(role.healRadius);
        List<LivingEntity> patients = new ArrayList<>();
        if (role.healPlayers) {
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, area, player -> !player.isSpectator())) {
                if (!Reputation.hostile(npc, player)) {
                    patients.add(player);
                }
            }
        }
        if (role.healAllies) {
            patients.addAll(level.getEntitiesOfClass(NpcEntity.class, area,
                    other -> other == npc || other.factionId().equals(npc.factionId()) || NpcTargeting.isAlly(npc, other)));
        }
        for (LivingEntity patient : patients) {
            if (npc.distanceToSqr(patient) > role.healRadius * role.healRadius) {
                continue;
            }
            boolean helped = false;
            if (patient.getHealth() < patient.getMaxHealth()) {
                patient.heal(role.healAmount);
                helped = true;
            }
            if (role.cureEffects) {
                for (MobEffectInstance effect : List.copyOf(patient.getActiveEffects())) {
                    if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                        patient.removeEffect(effect.getEffect());
                        helped = true;
                    }
                }
            }
            if (helped) {
                level.sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight() + 0.3, patient.getZ(),
                        2, 0.3, 0.2, 0.3, 0.0);
            }
        }
    }

}
