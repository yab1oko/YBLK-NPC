package com.ksorgh.yblknpc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.faction.Faction;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.faction.Relation;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.util.Lang;

import java.util.Arrays;
import java.util.Map;

/** {@code /npcfaction create|delete|list|relation|color|default}. */
public final class FactionCommand {
    static final SuggestionProvider<CommandSourceStack> FACTIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(FactionManager.get(ctx.getSource().getServer()).ids(), builder);
    private static final SuggestionProvider<CommandSourceStack> RELATIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Relation.values()).map(Relation::getSerializedName), builder);
    private static final DynamicCommandExceptionType UNKNOWN =
            new DynamicCommandExceptionType(id -> Lang.cmd("faction.unknown", id));
    private static final DynamicCommandExceptionType BAD_COLOR =
            new DynamicCommandExceptionType(text -> Lang.cmd("faction.bad_color", text));
    private static final SimpleCommandExceptionType EXISTS = new SimpleCommandExceptionType(Lang.cmd("faction.exists"));
    private static final SimpleCommandExceptionType BUILTIN = new SimpleCommandExceptionType(Lang.cmd("faction.builtin"));

    private FactionCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("npcfaction")
                .requires(source -> source.hasPermission(ServerConfig.EDIT_PERMISSION_LEVEL.get()))
                .then(Commands.literal("list").executes(FactionCommand::list))
                .then(Commands.literal("create")
                        .then(Commands.argument("name", StringArgumentType.string())
                                .executes(ctx -> create(ctx, 0xAAAAAA))
                                .then(Commands.argument("color", StringArgumentType.greedyString())
                                        .executes(ctx -> create(ctx, parseColor(StringArgumentType.getString(ctx, "color")))))))
                .then(Commands.literal("delete")
                        .then(Commands.argument("faction", StringArgumentType.word()).suggests(FACTIONS).executes(FactionCommand::delete)))
                .then(Commands.literal("relation")
                        .then(Commands.argument("faction", StringArgumentType.word()).suggests(FACTIONS)
                                .then(Commands.argument("other", StringArgumentType.word()).suggests(FACTIONS)
                                        .then(Commands.argument("relation", StringArgumentType.word()).suggests(RELATIONS)
                                                .executes(FactionCommand::relation)))))
                .then(Commands.literal("color")
                        .then(Commands.argument("faction", StringArgumentType.word()).suggests(FACTIONS)
                                .then(Commands.argument("color", StringArgumentType.greedyString()).executes(FactionCommand::color))))
                .then(Commands.literal("default")
                        .then(Commands.argument("faction", StringArgumentType.word()).suggests(FACTIONS)
                                .then(Commands.argument("reputation", IntegerArgumentType.integer(Reputation.MIN, Reputation.MAX))
                                        .executes(FactionCommand::setDefault)))));
    }

    static Faction faction(CommandContext<CommandSourceStack> ctx, String argument) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, argument);
        Faction faction = FactionManager.get(ctx.getSource().getServer()).get(id);
        if (faction == null) {
            throw UNKNOWN.create(id);
        }
        return faction;
    }

    static MutableComponent colored(Faction faction) {
        return faction.displayName().copy().withStyle(style -> style.withColor(faction.color));
    }

    private static int parseColor(String raw) throws CommandSyntaxException {
        String text = raw.trim();
        String hex = text.startsWith("#") ? text.substring(1) : text;
        try {
            if (hex.length() == 6) {
                return Integer.parseInt(hex, 16);
            }
        } catch (NumberFormatException ignored) {
            // reported below
        }
        ChatFormatting named = ChatFormatting.getByName(text);
        if (named != null && named.getColor() != null) {
            return named.getColor();
        }
        throw BAD_COLOR.create(text);
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        FactionManager manager = FactionManager.get(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Lang.cmd("faction.list.header", manager.all().size()), false);
        for (Faction faction : manager.all()) {
            MutableComponent line = Component.literal(" • ").append(colored(faction))
                    .append(Component.literal(" [" + faction.id() + "]").withStyle(ChatFormatting.DARK_GRAY));
            for (Map.Entry<String, Relation> entry : faction.relations().entrySet()) {
                Faction other = manager.get(entry.getKey());
                if (other != null) {
                    line.append(Component.literal("  "))
                            .append(entry.getValue().displayName().copy().withStyle(style -> style.withColor(entry.getValue().color())))
                            .append(Component.literal(": ")).append(colored(other));
                }
            }
            ctx.getSource().sendSuccess(() -> line, false);
        }
        return manager.all().size();
    }

    private static int create(CommandContext<CommandSourceStack> ctx, int color) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "name");
        Faction faction = FactionManager.get(ctx.getSource().getServer()).create(name, color);
        if (faction == null) {
            throw EXISTS.create();
        }
        ctx.getSource().sendSuccess(() -> Lang.cmd("faction.created", colored(faction), faction.id()), true);
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Faction faction = faction(ctx, "faction");
        if (!FactionManager.get(ctx.getSource().getServer()).delete(faction.id())) {
            throw BUILTIN.create();
        }
        ctx.getSource().sendSuccess(() -> Lang.cmd("faction.deleted", colored(faction)), true);
        return 1;
    }

    private static int relation(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Faction first = faction(ctx, "faction");
        Faction second = faction(ctx, "other");
        Relation relation = Relation.byName(StringArgumentType.getString(ctx, "relation"));
        FactionManager.get(ctx.getSource().getServer()).setRelation(first.id(), second.id(), relation);
        ctx.getSource().sendSuccess(() -> Lang.cmd("faction.relation_set", colored(first), colored(second),
                relation.displayName().copy().withStyle(style -> style.withColor(relation.color()))), true);
        return 1;
    }

    private static int color(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Faction faction = faction(ctx, "faction");
        faction.color = parseColor(StringArgumentType.getString(ctx, "color"));
        FactionManager.get(ctx.getSource().getServer()).changed();
        ctx.getSource().sendSuccess(() -> Lang.cmd("faction.color_set", colored(faction)), true);
        return 1;
    }

    private static int setDefault(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Faction faction = faction(ctx, "faction");
        faction.defaultReputation = IntegerArgumentType.getInteger(ctx, "reputation");
        FactionManager.get(ctx.getSource().getServer()).changed();
        ctx.getSource().sendSuccess(() -> Lang.cmd("faction.default_set", colored(faction), faction.defaultReputation), true);
        return 1;
    }
}
