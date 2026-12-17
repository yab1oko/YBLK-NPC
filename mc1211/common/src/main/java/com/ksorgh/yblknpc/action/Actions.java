package com.ksorgh.yblknpc.action;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.FactionData;
import com.ksorgh.yblknpc.data.GlobalVariables;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.NpcSpeech;
import com.ksorgh.yblknpc.entity.ServerSounds;
import net.minecraft.world.entity.Entity;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.trade.TradeService;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of action types and execution of action lists. Systems that own a feature (dialogs, quests, scripts,
 * mail) register their own actions, so this class only holds the general ones.
 */
public final class Actions {
    private static final Map<String, ActionType> TYPES = new LinkedHashMap<>();

    static {
        register(ActionType.of("say", List.of(Param.text("Text", "")), (cfg, ctx) -> {
            if (ctx.npc() != null) {
                NpcSpeech.say(ctx.npc(), Component.literal(Placeholders.apply(cfg.getString("Text"), ctx)));
            }
        }));
        register(ActionType.of(com.ksorgh.yblknpc.script.MotionClip.ACTION, List.of(),
                com.ksorgh.yblknpc.script.MotionClip::play));
        register(ActionType.of("message", List.of(Param.text("Text", "")), (cfg, ctx) -> {
            if (ctx.player() != null) {
                ctx.player().sendSystemMessage(Component.literal(Placeholders.apply(cfg.getString("Text"), ctx)));
            }
        }));
        register(ActionType.of("give_item", List.of(Param.of("Item", Param.Kind.ITEM)), (cfg, ctx) -> {
            ServerPlayer player = ctx.player();
            ItemStack item = NbtUtil.getItem(cfg, "Item");
            if (player != null && !item.isEmpty() && !player.getInventory().add(item.copy())) {
                player.drop(item.copy(), false);
            }
        }));
        register(ActionType.of("take_item", List.of(Param.of("Item", Param.Kind.ITEM), Param.bool("MatchNbt", false)), (cfg, ctx) -> {
            ServerPlayer player = ctx.player();
            ItemStack item = NbtUtil.getItem(cfg, "Item");
            if (player != null && !item.isEmpty()) {
                takeItems(player, item, cfg.getBoolean("MatchNbt"));
            }
        }));
        register(ActionType.of("command", List.of(Param.text("Command", "")), (cfg, ctx) -> runCommand(cfg.getString("Command"), ctx)));
        register(ActionType.of("reputation", List.of(Param.of("Faction", Param.Kind.FACTION), Param.integer("Amount", 10)), (cfg, ctx) -> {
            if (ctx.player() != null) {
                Reputation.add(ctx.player(), cfg.getString("Faction"), cfg.getInt("Amount"));
            }
        }));
        register(ActionType.of("teleport", List.of(Param.number("X", 0), Param.number("Y", 64), Param.number("Z", 0),
                Param.of("Dimension", Param.Kind.DIMENSION)), (cfg, ctx) -> {
            ServerPlayer player = ctx.player();
            if (player == null) {
                return;
            }
            ServerLevel target = level(player.server, cfg.getString("Dimension"), player.serverLevel());
            player.teleportTo(target, cfg.getDouble("X"), cfg.getDouble("Y"), cfg.getDouble("Z"), player.getYRot(), player.getXRot());
        }));
        register(ActionType.of("start_path", List.of(), (cfg, ctx) -> {
            NpcEntity npc = ctx.npc();
            if (npc != null && !npc.behavior().waypoints.isEmpty()) {
                BehaviorData behavior = npc.behavior().copy();
                behavior.movement = BehaviorData.Movement.PATH;
                npc.setBehavior(behavior);
            }
        }));
        register(ActionType.of("set_faction", List.of(Param.of("Faction", Param.Kind.FACTION)), (cfg, ctx) -> {
            NpcEntity npc = ctx.npc();
            String faction = cfg.getString("Faction");
            if (npc != null && FactionManager.get(ctx.level().getServer()).get(faction) != null) {
                FactionData data = npc.factionData().copy();
                data.faction = faction;
                npc.setFactionData(data);
            }
        }));
        register(ActionType.of("set_flag", List.of(Param.text("Flag", ""), Param.bool("Value", true)), (cfg, ctx) -> {
            if (ctx.player() != null && !cfg.getString("Flag").isBlank()) {
                PlayerNpcData.get(ctx.player()).setFlag(cfg.getString("Flag"), cfg.getBoolean("Value"));
            }
        }));
        register(ActionType.of("player_var", List.of(Param.text("Name", ""), Param.of("Operation", Param.Kind.OPERATION),
                Param.number("Value", 1)), (cfg, ctx) -> {
            if (ctx.player() != null && !cfg.getString("Name").isBlank()) {
                PlayerNpcData data = PlayerNpcData.get(ctx.player());
                String name = cfg.getString("Name");
                data.setVariable(name, VarOp.byId(cfg.getString("Operation")).apply(data.variable(name), cfg.getDouble("Value")));
            }
        }));
        register(ActionType.of("global_var", List.of(Param.text("Name", ""), Param.of("Operation", Param.Kind.OPERATION),
                Param.number("Value", 1)), (cfg, ctx) -> {
            String name = cfg.getString("Name");
            if (!name.isBlank()) {
                GlobalVariables globals = GlobalVariables.get(ctx.level().getServer());
                globals.set(name, VarOp.byId(cfg.getString("Operation")).apply(globals.get(name), cfg.getDouble("Value")));
            }
        }));
        register(ActionType.of("give_xp", List.of(Param.integer("Amount", 10)), (cfg, ctx) -> {
            if (ctx.player() != null) {
                ctx.player().giveExperiencePoints(cfg.getInt("Amount"));
            }
        }));
        register(ActionType.of("money", List.of(Param.integer("Amount", 10)), (cfg, ctx) -> {
            if (ctx.player() != null) {
                long amount = cfg.getLong("Amount");
                if (amount >= 0) {
                    Currency.give(ctx.player(), amount);
                } else {
                    Currency.take(ctx.player(), -amount);
                }
            }
        }));
        register(ActionType.of("sound", List.of(Param.of("Sound", Param.Kind.SOUND), Param.number("Volume", 1), Param.number("Pitch", 1)), (cfg, ctx) -> {
            Entity at = ctx.npc() != null ? ctx.npc() : ctx.player();
            if (at != null) {
                ServerSounds.play(at, cfg.getString("Sound"), SoundSource.NEUTRAL, (float) cfg.getDouble("Volume"), (float) cfg.getDouble("Pitch"));
            }
        }));
        register(ActionType.of("open_trade", List.of(), (cfg, ctx) -> {
            if (ctx.player() != null && ctx.npc() != null) {
                ctx.closeDialog();
                TradeService.open(ctx.player(), ctx.npc());
            }
        }));
        register(ActionType.of("close_dialog", List.of(), (cfg, ctx) -> ctx.closeDialog()));
        register(ActionType.of("cancel", List.of(), (cfg, ctx) -> ctx.cancel()));
    }

    private Actions() {
    }

    public static void register(ActionType type) {
        TYPES.put(type.id(), type);
    }

    @Nullable
    public static ActionType get(String id) {
        return TYPES.get(id);
    }

    public static Collection<ActionType> all() {
        return TYPES.values();
    }

    public static void runAll(List<CompoundTag> actions, ActionContext context) {
        for (CompoundTag action : actions) {
            run(action, context);
        }
    }

    public static void run(CompoundTag action, ActionContext context) {
        ActionType type = TYPES.get(action.getString("Type"));
        if (type != null) {
            type.run(action, context);
        }
    }

    public static CompoundTag create(ActionType type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type.id());
        writeDefaults(tag, type.params());
        return tag;
    }

    static void writeDefaults(CompoundTag tag, List<Param> params) {
        for (Param param : params) {
            Object value = param.defaultValue();
            if (value instanceof Boolean b) {
                tag.putBoolean(param.key(), b);
            } else if (value instanceof Integer i) {
                tag.putInt(param.key(), i);
            } else if (value instanceof Double d) {
                tag.putDouble(param.key(), d);
            } else {
                tag.putString(param.key(), String.valueOf(value));
            }
        }
    }

    /** Runs a command with operator rights as the NPC (or the server); {player} is replaced. */
    /** Runs a command for an action (placeholders filled in) with the configured permission level, from the NPC. */
    public static void runCommand(String command, ActionContext context) {
        String resolved = Placeholders.apply(command, context).trim();
        if (resolved.isEmpty()) {
            return;
        }
        if (resolved.startsWith("/")) {
            resolved = resolved.substring(1);
        }
        MinecraftServer server = context.level().getServer();
        int level = ServerConfig.COMMAND_PERMISSION_LEVEL.get();
        CommandSourceStack source = (context.npc() != null ? context.npc().createCommandSourceStack() : server.createCommandSourceStack())
                .withPermission(level).withSuppressedOutput();
        server.getCommands().performPrefixedCommand(source, resolved);
    }

    private static ServerLevel level(MinecraftServer server, String dimension, ServerLevel fallback) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        if (id == null) {
            return fallback;
        }
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        return level != null ? level : fallback;
    }

    private static void takeItems(ServerPlayer player, ItemStack item, boolean matchNbt) {
        int remaining = item.getCount();
        for (List<ItemStack> list : List.of(player.getInventory().items, player.getInventory().offhand)) {
            for (ItemStack stack : list) {
                if (remaining <= 0) {
                    return;
                }
                boolean same = matchNbt ? ItemStack.isSameItemSameComponents(stack, item) : stack.is(item.getItem());
                if (same) {
                    int take = Math.min(remaining, stack.getCount());
                    stack.shrink(take);
                    remaining -= take;
                }
            }
        }
    }
}
