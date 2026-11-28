package com.ksorgh.yblknpc.role;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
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
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.ai.combat.NpcTargeting;
import com.ksorgh.yblknpc.api.role.RoleSettings;
import com.ksorgh.yblknpc.api.role.RoleType;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.data.RoleData;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.ServerSounds;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What NPC roles do: banks, hireable followers, transporters, healers and bards. Guards work through their AI goal.
 * Addon roles bring their own reactions, which run here after the built-in ones.
 */
public final class RoleService {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String CHANNEL_FOLLOWER = "role_follower";
    public static final String CHANNEL_FOLLOWER_ACTION = "role_follower_action";
    public static final String CHANNEL_TRANSPORT = "role_transport";
    public static final String CHANNEL_TRAVEL = "role_travel";

    private RoleService() {
    }

    public static void init() {
        NpcSquads.init();
        NbtTransfer.registerServer("recruit_buy", Recruiter::buy);
        NbtTransfer.registerServer(CHANNEL_FOLLOWER_ACTION, RoleService::followerAction);
        NbtTransfer.registerServer(CHANNEL_TRAVEL, RoleService::travel);
        ResourceGiver.init();
    }

    /** True if the role took over the interaction. */
    public static boolean interact(ServerPlayer player, NpcEntity npc) {
        RoleData role = npc.role();
        RoleType<?> type = role.type;
        if (type == RoleTypes.RECRUITER) { Recruiter.open(player, npc); return true; }
        if (type == RoleTypes.BANK) {
            // Sneak-clicking a banker with currency in hand puts it into the wallet.
            if (player.isShiftKeyDown() && Currency.matches(player.getMainHandItem())) {
                long amount = Currency.depositStack(player, player.getMainHandItem(), player.getMainHandItem().getCount());
                player.displayClientMessage(Lang.msg("wallet.deposited", Currency.format(amount),
                        Currency.format(PlayerNpcData.get(player).money())).withStyle(ChatFormatting.GOLD), true);
                player.playNotifySound(SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7F, 1.6F);
            } else {
                openBank(player, npc, role);
            }
            return true;
        }
        if (type == RoleTypes.FOLLOWER) {
            sendFollower(player, npc);
            return true;
        }
        if (type == RoleTypes.TRANSPORTER) {
            if (role.destinations.isEmpty()) {
                return false;
            }
            sendTransport(player, npc);
            return true;
        }
        if (type == RoleTypes.RESOURCE_GIVER) {
            return ResourceGiver.interact(player, npc);
        }
        return !type.isBuiltin() && !type.isUnknown() && interactAddon(player, npc, type);
    }

    private static <S extends RoleSettings> boolean interactAddon(ServerPlayer player, NpcEntity npc, RoleType<S> type) {
        try {
            return type.interact(player, npc, npc.role().settings(type));
        } catch (RuntimeException e) {
            LOGGER.error("Role {} failed to handle a click on NPC {}", type.id(), npc.getStringUUID(), e);
            return false;
        }
    }

    private static <S extends RoleSettings> void tickAddon(NpcEntity npc, RoleType<S> type) {
        try {
            type.tick(npc, npc.role().settings(type));
        } catch (RuntimeException e) {
            LOGGER.error("Role {} failed to tick NPC {}", type.id(), npc.getStringUUID(), e);
        }
    }

    /** Runs once a second for every NPC. */
    public static void tick(NpcEntity npc) {
        NpcSquads.tick(npc);
        HireState hire = npc.hire();
        if (hire != null && (npc.role().type != RoleTypes.FOLLOWER || hire.expired())) {
            ServerPlayer owner = npc.getServer() != null ? npc.getServer().getPlayerList().getPlayer(hire.owner) : null;
            if (owner != null) {
                owner.sendSystemMessage(Lang.msg("role.follower.contract_ended", npc.getName()).withStyle(ChatFormatting.YELLOW));
            }
            npc.setHire(null);
        }
        RoleData role = npc.role();
        if (role.type == RoleTypes.HEALER) {
            heal(npc, role);
        } else if (role.type == RoleTypes.BARD) {
            playMusic(npc, role);
        } else if (role.type == RoleTypes.RESOURCE_GIVER) {
            ResourceGiver.tick(npc);
        } else if (!role.type.isBuiltin() && !role.type.isUnknown()) {
            tickAddon(npc, role.type);
        }
    }

    @Nullable
    private static NpcEntity near(ServerPlayer player, int entityId) {
        Entity entity = player.serverLevel().getEntity(entityId);
        return entity instanceof NpcEntity npc && npc.isAlive() && npc.distanceToSqr(player) < 100.0 ? npc : null;
    }

    static boolean hostile(NpcEntity npc, ServerPlayer player) {
        Faction faction = FactionManager.get(player.server).getOrNeutral(npc.factionId());
        return faction.isHostileTo(Reputation.tier(player, faction.id()));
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
                    setItem(slot, ItemStack.of(entry));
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
                    CompoundTag entry = stack.save(new CompoundTag());
                    entry.putInt("Slot", slot);
                    list.add(entry);
                }
            }
            data.setBank(bankId, list);
        }
    }

    // ---- follower ----------------------------------------------------------------------------------------------

    public static void sendFollower(ServerPlayer player, NpcEntity npc) {
        RoleData role = npc.role();
        HireState hire = npc.hire();
        CompoundTag tag = new CompoundTag();
        tag.putInt("Npc", npc.getId());
        tag.putString("Name", npc.getName().getString());
        tag.putString("State", hire == null ? "free" : hire.owner.equals(player.getUUID()) ? "mine" : "taken");
        if (hire != null) {
            tag.putString("Owner", hire.ownerName);
            tag.putString("Order", hire.order.name().toLowerCase(Locale.ROOT));
            tag.putLong("Remaining", hire.until > 0 ? Math.max(0, (hire.until - System.currentTimeMillis()) / 1000L) : -1L);
        }
        NbtUtil.putItem(tag, "HireItem", role.hireItem);
        tag.putLong("HirePrice", role.hirePrice);
        tag.putInt("HireMinutes", role.hireMinutes);
        NpcSquads.fillMenu(player,npc,tag);
        NbtTransfer.sendToPlayer(player, CHANNEL_FOLLOWER, tag);
    }

    private static void followerAction(ServerPlayer player, CompoundTag tag) {
        NpcEntity npc = NpcSquads.resolve(player,tag.getInt("Npc"));if(npc==null)npc=near(player,tag.getInt("Npc"));
        if (npc == null || npc.role().type != RoleTypes.FOLLOWER) {
            return;
        }
        RoleData role = npc.role();
        HireState hire = npc.hire();
        boolean mine = hire != null && hire.owner.equals(player.getUUID());
        switch (tag.getString("Action")) {
            case "hire" -> {
                if (hire != null) {
                    return;
                }
                if (hostile(npc, player)) {
                    player.displayClientMessage(Lang.msg("role.follower.refuses", npc.getName()).withStyle(ChatFormatting.RED), true);
                    return;
                }
                hire(player,npc);
            }
            case "extend" -> {
                if (mine && hire.until > 0 && role.hireMinutes > 0 && pay(player, role.hireItem, role.hirePrice)) {
                    hire.until = Math.max(hire.until, System.currentTimeMillis()) + role.hireMinutes * 60_000L;
                    npc.setHire(hire);
                }
            }
            case "follow", "stay", "guard", "home", "attack", "leader" -> NpcSquads.command(player,npc,tag.getString("Action"),tag.getBoolean("Squad"),tag);
            case "dismiss" -> {
                if (mine) {
                    npc.setHire(null);
                    player.sendSystemMessage(Lang.msg("role.follower.dismissed", npc.getName()));
                }
            }
            default -> {
                return;
            }
        }
        sendFollower(player, npc);
    }

    public static boolean hire(ServerPlayer player,NpcEntity npc){
        var role=npc.role();if(role.type!=RoleTypes.FOLLOWER||npc.hire()!=null||hostile(npc,player)||player.level()!=npc.level()||player.distanceToSqr(npc)>64||NpcSquads.owned(player).size()>=64||!pay(player,role.hireItem,role.hirePrice))return false;
        var state=new HireState(player.getUUID(),player.getGameProfile().getName(),npc.behavior().home==null?npc.blockPosition():npc.behavior().home);state.until=role.hireMinutes>0?System.currentTimeMillis()+role.hireMinutes*60_000L:0;npc.setHire(state);NpcSquads.join(player,npc);player.sendSystemMessage(Lang.msg("role.follower.hired",npc.getName()).withStyle(ChatFormatting.GREEN));return true;
    }

    /** Takes the item cost and the price (in the currency) from the player if both are there; tells them otherwise. */
    private static boolean pay(ServerPlayer player, ItemStack item, long price) {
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

    private static void sendTransport(ServerPlayer player, NpcEntity npc) {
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
        NbtTransfer.sendToPlayer(player, CHANNEL_TRANSPORT, tag);
    }

    private static void travel(ServerPlayer player, CompoundTag tag) {
        NpcEntity npc = near(player, tag.getInt("Npc"));
        int index = tag.getInt("Index");
        if (npc == null || npc.role().type != RoleTypes.TRANSPORTER || index < 0 || index >= npc.role().destinations.size()) {
            return;
        }
        if (hostile(npc, player)) {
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

    private static void heal(NpcEntity npc, RoleData role) {
        if ((npc.tickCount / 20) % role.healInterval != 0 || !(npc.level() instanceof ServerLevel level)) {
            return;
        }
        AABB area = npc.getBoundingBox().inflate(role.healRadius);
        List<LivingEntity> patients = new ArrayList<>();
        if (role.healPlayers) {
            for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, area, player -> !player.isSpectator())) {
                if (!hostile(npc, player)) {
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
                    if (effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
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

    // ---- bard --------------------------------------------------------------------------------------------------

    private static void playMusic(NpcEntity npc, RoleData role) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        RoleRuntime runtime = npc.roleRuntime();
        boolean listeners = !level.getEntitiesOfClass(ServerPlayer.class, npc.getBoundingBox().inflate(role.bardRadius),
                player -> !player.isSpectator() && player.distanceToSqr(npc) <= role.bardRadius * role.bardRadius).isEmpty();
        if (!listeners) {
            runtime.songStarted = -1;
            return;
        }
        if (role.song.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (runtime.songStarted < 0 || now - runtime.songStarted >= role.songLength * 20L) {
            ServerSounds.play(npc, role.song, SoundSource.RECORDS, role.bardRadius / 16.0F, 1.0F, songKey(npc));
            runtime.songStarted = now;
            runtime.song = role.song;
        }
        if (role.notes && npc.tickCount % 40 == 0) {
            level.sendParticles(ParticleTypes.NOTE, npc.getX(), npc.getY() + npc.getBbHeight() + 0.5, npc.getZ(), 0,
                    npc.getRandom().nextInt(25) / 24.0, 0.0, 0.0, 1.0);
        }
    }

    /** Stops the bard's song for everyone who may hear it (the NPC is gone or no longer a bard). */
    public static void stopMusic(NpcEntity npc) {
        RoleRuntime runtime = npc.roleRuntime();
        if (runtime.song == null || npc.level().isClientSide) {
            return;
        }
        double range = Math.max(npc.role().bardRadius, 24.0) * 1.5;
        if (FileKind.isFileId(runtime.song)) {
            ServerSounds.stop(npc, songKey(npc), range);
        } else {
            ResourceLocation id = ResourceLocation.tryParse(runtime.song);
            for (Player player : npc.level().players()) {
                if (id != null && player instanceof ServerPlayer serverPlayer && player.distanceToSqr(npc) <= range * range) {
                    serverPlayer.connection.send(new ClientboundStopSoundPacket(id, SoundSource.RECORDS));
                }
            }
        }
        runtime.song = null;
        runtime.songStarted = -1;
    }

    private static String songKey(NpcEntity npc) {
        return "bard:" + npc.getId();
    }

    /** The NPC guards an area: by role, or as a follower ordered to. */
    public static boolean guards(NpcEntity npc) {
        HireState hire = npc.hire();
        return npc.role().type == RoleTypes.GUARD || hire != null && hire.order == HireState.Order.GUARD;
    }
}
