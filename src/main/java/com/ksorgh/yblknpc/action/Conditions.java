package com.ksorgh.yblknpc.action;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.GlobalVariables;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.faction.ReputationTier;
import com.ksorgh.yblknpc.trade.TradeService;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry of condition types and evaluation of condition lists (all must pass). */
public final class Conditions {
    private static final Map<String, ConditionType> TYPES = new LinkedHashMap<>();

    static {
        register(ConditionType.of("has_item", List.of(Param.of("Item", Param.Kind.ITEM), Param.bool("MatchNbt", false)), (cfg, ctx) -> {
            ServerPlayer player = ctx.player();
            ItemStack item = NbtUtil.getItem(cfg, "Item");
            return player != null && !item.isEmpty()
                    && TradeService.count(player.getInventory(), item, cfg.getBoolean("MatchNbt")) >= item.getCount();
        }));
        register(ConditionType.of("reputation", List.of(Param.of("Faction", Param.Kind.FACTION), Param.of("Compare", Param.Kind.COMPARE),
                Param.integer("Value", 0)), (cfg, ctx) -> ctx.player() != null
                && Compare.byId(cfg.getString("Compare")).test(Reputation.get(ctx.player(), cfg.getString("Faction")), cfg.getDouble("Value"))));
        register(ConditionType.of("reputation_tier", List.of(Param.of("Faction", Param.Kind.FACTION), Param.of("Compare", Param.Kind.COMPARE),
                Param.of("Tier", Param.Kind.TIER)), (cfg, ctx) -> ctx.player() != null
                && Compare.byId(cfg.getString("Compare")).test(Reputation.tier(ctx.player(), cfg.getString("Faction")).ordinal(),
                ReputationTier.byName(cfg.getString("Tier"), ReputationTier.NEUTRAL).ordinal())));
        register(ConditionType.of("time", List.of(Param.integer("From", 6), Param.integer("To", 18)), (cfg, ctx) -> {
            // Hours of the in-game clock; tick 0 is 6:00 in the morning.
            int hour = (int) ((ctx.level().getDayTime() / 1000L + 6L) % 24L);
            int from = cfg.getInt("From");
            int to = cfg.getInt("To");
            return from <= to ? hour >= from && hour < to : hour >= from || hour < to;
        }));
        register(ConditionType.of("player_flag", List.of(Param.text("Flag", "")), (cfg, ctx) ->
                ctx.player() != null && PlayerNpcData.get(ctx.player()).hasFlag(cfg.getString("Flag"))));
        register(ConditionType.of("player_var", List.of(Param.text("Name", ""), Param.of("Compare", Param.Kind.COMPARE), Param.number("Value", 0)),
                (cfg, ctx) -> ctx.player() != null && Compare.byId(cfg.getString("Compare"))
                        .test(PlayerNpcData.get(ctx.player()).variable(cfg.getString("Name")), cfg.getDouble("Value"))));
        register(ConditionType.of("global_var", List.of(Param.text("Name", ""), Param.of("Compare", Param.Kind.COMPARE), Param.number("Value", 0)),
                (cfg, ctx) -> Compare.byId(cfg.getString("Compare"))
                        .test(GlobalVariables.get(ctx.level().getServer()).get(cfg.getString("Name")), cfg.getDouble("Value"))));
        register(ConditionType.of("money", List.of(Param.of("Compare", Param.Kind.COMPARE), Param.integer("Value", 0)), (cfg, ctx) ->
                ctx.player() != null && Compare.byId(cfg.getString("Compare")).test(Currency.balance(ctx.player()), cfg.getDouble("Value"))));
        register(ConditionType.of("random", List.of(Param.number("Chance", 50)), (cfg, ctx) ->
                ctx.level().getRandom().nextDouble() * 100.0 < cfg.getDouble("Chance")));
        register(ConditionType.of("dialog_read", List.of(Param.of("Dialog", Param.Kind.DIALOG)), (cfg, ctx) ->
                ctx.player() != null && PlayerNpcData.get(ctx.player()).hasRead(cfg.getString("Dialog"))));
        register(ConditionType.of("npc_health", List.of(Param.of("Compare", Param.Kind.COMPARE), Param.number("Value", 50)), (cfg, ctx) ->
                ctx.npc() != null && Compare.byId(cfg.getString("Compare"))
                        .test(ctx.npc().getHealth() / ctx.npc().getMaxHealth() * 100.0, cfg.getDouble("Value"))));
    }

    private Conditions() {
    }

    public static void register(ConditionType type) {
        TYPES.put(type.id(), type);
    }

    @Nullable
    public static ConditionType get(String id) {
        return TYPES.get(id);
    }

    public static Collection<ConditionType> all() {
        return TYPES.values();
    }

    /** True if every condition passes; unknown condition types fail, so a typo never unlocks anything. */
    public static boolean testAll(List<CompoundTag> conditions, ActionContext context) {
        for (CompoundTag condition : conditions) {
            if (!test(condition, context)) {
                return false;
            }
        }
        return true;
    }

    public static boolean test(CompoundTag condition, ActionContext context) {
        ConditionType type = TYPES.get(condition.getString("Type"));
        if (type == null) {
            return false;
        }
        boolean result;
        try {
            result = type.test(condition, context);
        } catch (RuntimeException e) {
            result = false;
        }
        return result != condition.getBoolean("Invert");
    }

    /** A new condition of the type with every parameter at its default. */
    public static CompoundTag create(ConditionType type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type.id());
        Actions.writeDefaults(tag, type.params());
        return tag;
    }
}
