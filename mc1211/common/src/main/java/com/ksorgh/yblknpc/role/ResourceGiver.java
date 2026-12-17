package com.ksorgh.yblknpc.role;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.Compare;
import com.ksorgh.yblknpc.action.ConditionType;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.action.Param;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.data.ResourceGiverData;
import com.ksorgh.yblknpc.data.RoleData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.util.Lang;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * The resource giver role: hands out items (with their NBT), experience, money, commands and loot tables - all of
 * them, or one picked by weight - to players who meet its conditions. Each player waits out their own cooldown and
 * everyone a shared one (in real or in game time, or until the next day), and a limited stock is refilled over time.
 * It gives on right-click, through a dialog action ("Give resources") or by itself to players who come near.
 * Everything is decided here on the server.
 */
public final class ResourceGiver {
    private ResourceGiver() {
    }

    public enum Result { GIVEN, NOT_ALLOWED, COOLDOWN, OUT_OF_STOCK, NOTHING }

    public static void init() {
        Actions.register(ActionType.of("give_resources", List.of(), (cfg, ctx) -> {
            if (ctx.player() != null && ctx.npc() != null) {
                give(ctx.player(), ctx.npc(), true);
            }
        }));
        Conditions.register(ConditionType.of("permission", List.of(Param.integer("Level", 2)),
                (cfg, ctx) -> ctx.player() != null && ctx.player().hasPermissions(cfg.getInt("Level"))));
        Conditions.register(ConditionType.of("npc_reputation_tier", List.of(Param.of("Compare", Param.Kind.COMPARE), Param.of("Tier", Param.Kind.TIER)),
                (cfg, ctx) -> ctx.player() != null && ctx.npc() != null && Compare.byId(cfg.getString("Compare"))
                        .test(Reputation.tier(ctx.player(), ctx.npc().factionId()).ordinal(),
                                ReputationTier.byName(cfg.getString("Tier"), ReputationTier.NEUTRAL).ordinal())));
    }

    /** On right-click: true if the giver handled it (it gives, or says why not). */
    public static boolean interact(ServerPlayer player, NpcEntity npc) {
        if (npc.role().giver.delivery != ResourceGiverData.Delivery.INTERACT) {
            return false;
        }
        give(player, npc, true);
        return true;
    }

    /** Once a second: an automatic giver gives to the players around it who may receive. */
    public static void tick(NpcEntity npc) {
        ResourceGiverData data = npc.role().giver;
        if (data.delivery != ResourceGiverData.Delivery.AUTO || !(npc.level() instanceof ServerLevel level)) {
            return;
        }
        double radius = data.radius;
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && player.distanceToSqr(npc) <= radius * radius) {
                give(player, npc, false);
            }
        }
    }

    /** Gives the player what the NPC has for them; with {@code tell} they also hear why they get nothing. */
    public static Result give(ServerPlayer player, NpcEntity npc, boolean tell) {
        RoleData role = npc.role();
        ResourceGiverData data = role.giver;
        if (role.type != RoleTypes.RESOURCE_GIVER || data.entries.isEmpty()) {
            if (tell) {
                say(player, Lang.msg("giver.nothing", npc.getName()), ChatFormatting.GRAY);
            }
            return Result.NOTHING;
        }
        if (!Conditions.testAll(data.conditions, ActionContext.of(npc, player))) {
            if (tell) {
                say(player, Lang.msg("giver.not_allowed", npc.getName()), ChatFormatting.YELLOW);
            }
            return Result.NOT_ALLOWED;
        }
        GiverState state = npc.giverState();
        long now = now(npc, data.clock);
        restock(state, data, now);
        if (data.stock > 0 && state.stockLeft == 0) {
            if (tell) {
                long next = data.restockAmount > 0 ? Math.max(0, state.lastRestock + data.restockInterval * unit(data.clock) - now) : -1;
                say(player, next >= 0 ? Lang.msg("giver.empty_restock", npc.getName(), Lang.duration(seconds(next, data.clock)))
                        : Lang.msg("giver.empty", npc.getName()), ChatFormatting.YELLOW);
            }
            return Result.OUT_OF_STOCK;
        }
        PlayerNpcData playerData = PlayerNpcData.get(player);
        String key = npc.getUUID().toString();
        CompoundTag record = playerData.gifts().getCompound(key);
        long wait = record.contains("Real") ? waitLeft(npc, data, data.playerCooldown, last(record, data.clock), lastDay(record, data.clock)) : 0;
        if (wait > 0) {
            if (tell) {
                say(player, Lang.msg("giver.cooldown", npc.getName(), Lang.duration(seconds(wait, data.clock))), ChatFormatting.YELLOW);
            }
            return Result.COOLDOWN;
        }
        long globalWait = state.lastReal > 0 ? waitLeft(npc, data, data.globalCooldown, data.clock == ResourceGiverData.Clock.REAL
                ? state.lastReal : state.lastGame, data.clock == ResourceGiverData.Clock.REAL ? realDay(state.lastReal) : state.lastDay) : 0;
        if (globalWait > 0) {
            if (tell) {
                say(player, Lang.msg("giver.cooldown_everyone", npc.getName(), Lang.duration(seconds(globalWait, data.clock))), ChatFormatting.YELLOW);
            }
            return Result.COOLDOWN;
        }

        List<ResourceGiverData.Entry> chosen = data.mode == ResourceGiverData.Mode.GIVE_ALL ? data.entries : List.of(pick(npc, data.entries));
        List<Component> given = new ArrayList<>();
        for (ResourceGiverData.Entry entry : chosen) {
            deliver(player, npc, entry, given);
        }
        CompoundTag updated = new CompoundTag();
        updated.putLong("Real", System.currentTimeMillis());
        updated.putLong("Game", npc.level().getGameTime());
        updated.putLong("Day", npc.level().getDayTime() / 24000L);
        playerData.gifts().put(key, updated);
        playerData.markDirty();
        state.lastReal = System.currentTimeMillis();
        state.lastGame = npc.level().getGameTime();
        state.lastDay = npc.level().getDayTime() / 24000L;
        if (data.stock > 0) {
            state.stockLeft = Math.max(0, state.stockLeft - 1);
        }
        MutableComponent list = Component.empty();
        for (int i = 0; i < given.size(); i++) {
            list.append(i == 0 ? Component.empty() : Component.literal(", ")).append(given.get(i));
        }
        player.sendSystemMessage((given.isEmpty() ? Lang.msg("giver.received_plain", npc.getName())
                : Lang.msg("giver.received", npc.getName(), list)).withStyle(ChatFormatting.GREEN));
        player.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 1.1F);
        return Result.GIVEN;
    }

    private static void deliver(ServerPlayer player, NpcEntity npc, ResourceGiverData.Entry entry, List<Component> given) {
        switch (entry.kind) {
            case ITEM -> {
                if (!entry.item.isEmpty()) {
                    ItemStack stack = entry.item.copy();
                    given.add(Component.literal(stack.getCount() + " × ").append(stack.getHoverName()));
                    hand(player, stack);
                }
            }
            case XP -> {
                player.giveExperiencePoints(entry.amount);
                given.add(Lang.gui("giver.xp", entry.amount));
            }
            case CURRENCY -> {
                Currency.give(player, entry.amount);
                given.add(Currency.format(entry.amount));
            }
            case COMMAND -> Actions.runCommand(entry.command, ActionContext.of(npc, player));
            case LOOT_TABLE -> {
                ResourceLocation id = ResourceLocation.tryParse(entry.lootTable);
                if (id == null || !(npc.level() instanceof ServerLevel level)) {
                    return;
                }
                LootTable table = level.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,id));
                if (table == LootTable.EMPTY) {
                    return;
                }
                LootParams params = new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, npc.position())
                        .withParameter(LootContextParams.THIS_ENTITY, player)
                        .withLuck(player.getLuck())
                        .create(LootContextParamSets.GIFT);
                for (int i = 0; i < entry.amount; i++) {
                    for (ItemStack stack : table.getRandomItems(params)) {
                        given.add(Component.literal(stack.getCount() + " × ").append(stack.getHoverName()));
                        hand(player, stack);
                    }
                }
            }
        }
    }

    /** Into the inventory, or dropped at the player's feet when it is full. */
    private static void hand(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static ResourceGiverData.Entry pick(NpcEntity npc, List<ResourceGiverData.Entry> entries) {
        int total = entries.stream().mapToInt(entry -> Math.max(1, entry.weight)).sum();
        int roll = npc.getRandom().nextInt(Math.max(1, total));
        for (ResourceGiverData.Entry entry : entries) {
            roll -= Math.max(1, entry.weight);
            if (roll < 0) {
                return entry;
            }
        }
        return entries.get(entries.size() - 1);
    }

    // ---- time ----------------------------------------------------------------------------------------------------

    /** Now in the giver's clock: real milliseconds or game ticks. */
    private static long now(NpcEntity npc, ResourceGiverData.Clock clock) {
        return clock == ResourceGiverData.Clock.REAL ? System.currentTimeMillis() : npc.level().getGameTime();
    }

    /** One second in the giver's clock. */
    private static long unit(ResourceGiverData.Clock clock) {
        return clock == ResourceGiverData.Clock.REAL ? 1000L : 20L;
    }

    private static long seconds(long amount, ResourceGiverData.Clock clock) {
        return (amount + unit(clock) - 1) / unit(clock);
    }

    private static long last(CompoundTag record, ResourceGiverData.Clock clock) {
        return clock == ResourceGiverData.Clock.REAL ? record.getLong("Real") : record.getLong("Game");
    }

    /** The day of the last gift: the real date, or the game day. */
    private static long lastDay(CompoundTag record, ResourceGiverData.Clock clock) {
        return clock == ResourceGiverData.Clock.REAL ? realDay(record.getLong("Real")) : record.getLong("Day");
    }

    private static long realDay(long millis) {
        return LocalDate.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).toEpochDay();
    }

    /**
     * How long (in the giver's clock) until the next gift after one at {@code last}: the cooldown, or with the daily
     * reset the start of the next day (real midnight, or the next game morning).
     */
    private static long waitLeft(NpcEntity npc, ResourceGiverData data, int cooldownSeconds, long last, long lastDay) {
        if (data.dailyReset) {
            if (data.clock == ResourceGiverData.Clock.REAL) {
                LocalDate today = LocalDate.now();
                if (today.toEpochDay() != lastDay) {
                    return 0;
                }
                long midnight = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
                return Math.max(1, midnight - System.currentTimeMillis());
            }
            long dayTime = npc.level().getDayTime();
            if (dayTime / 24000L != lastDay) {
                return 0;
            }
            return Math.max(1, (dayTime / 24000L + 1) * 24000L - dayTime);
        }
        if (cooldownSeconds <= 0) {
            return 0;
        }
        return Math.max(0, last + cooldownSeconds * unit(data.clock) - now(npc, data.clock));
    }

    /** Puts stock back for every restock interval that passed; a full stock starts counting when it is first used. */
    private static void restock(GiverState state, ResourceGiverData data, long now) {
        if (data.stock <= 0) {
            return;
        }
        if (state.stockLeft < 0 || state.stockLeft > data.stock) {
            state.stockLeft = data.stock;
        }
        if (state.stockLeft >= data.stock) {
            state.lastRestock = now;
            return;
        }
        long interval = data.restockInterval * unit(data.clock);
        if (data.restockAmount <= 0 || interval <= 0 || now < state.lastRestock) {
            if (now < state.lastRestock) {
                state.lastRestock = now;
            }
            return;
        }
        long passed = (now - state.lastRestock) / interval;
        if (passed > 0) {
            state.stockLeft = (int) Math.min(data.stock, state.stockLeft + passed * data.restockAmount);
            state.lastRestock += passed * interval;
        }
    }

    private static void say(ServerPlayer player, Component message, ChatFormatting color) {
        player.displayClientMessage(message.copy().withStyle(color), true);
    }
}
