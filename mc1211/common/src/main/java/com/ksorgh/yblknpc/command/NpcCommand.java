package com.ksorgh.yblknpc.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.NpcExport;
import com.ksorgh.yblknpc.dialog.DialogManager;
import com.ksorgh.yblknpc.entity.NpcAdmin;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.quest.Quest;
import com.ksorgh.yblknpc.quest.QuestManager;
import com.ksorgh.yblknpc.script.ScriptLibrary;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.util.Lang;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.io.IOException;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** {@code /npc}: administration of NPCs, templates and JSON exports. */
public final class NpcCommand {
    private static final DynamicCommandExceptionType NOT_NPC =
            new DynamicCommandExceptionType(name -> Lang.cmd("not_npc", name));
    private static final DynamicCommandExceptionType NO_TEMPLATE =
            new DynamicCommandExceptionType(name -> Lang.cmd("template.unknown", name));
    private static final DynamicCommandExceptionType BAD_FILE =
            new DynamicCommandExceptionType(name -> Lang.cmd("export.bad_file", name));

    private static final SuggestionProvider<CommandSourceStack> TEMPLATES = (ctx, builder) -> SharedSuggestionProvider.suggest(
            NpcTemplates.get(ctx.getSource().getServer()).all().stream().map(template -> template.id), builder);
    private static final SuggestionProvider<CommandSourceStack> EXPORTS = (ctx, builder) -> SharedSuggestionProvider.suggest(
            NpcExport.names(ctx.getSource().getServer()), builder);

    private NpcCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("npc")
                .requires(source -> source.hasPermission(ServerConfig.EDIT_PERMISSION_LEVEL.get()));
        root.then(Commands.literal("edit")
                .then(Commands.argument("npc", EntityArgument.entity()).executes(NpcCommand::edit)));
        root.then(Commands.literal("spawn").then(Commands.argument("template", StringArgumentType.word()).suggests(TEMPLATES)
                .executes(ctx -> spawn(ctx, ctx.getSource().getPosition()))
                .then(Commands.argument("pos", Vec3Argument.vec3()).executes(ctx -> spawn(ctx, Vec3Argument.getVec3(ctx, "pos"))))));
        root.then(Commands.literal("clone").then(Commands.argument("npc", EntityArgument.entity())
                .executes(ctx -> cloneNpc(ctx, null))
                .then(Commands.argument("pos", Vec3Argument.vec3()).executes(ctx -> cloneNpc(ctx, Vec3Argument.getVec3(ctx, "pos"))))));
        root.then(Commands.literal("delete").then(Commands.argument("npcs", EntityArgument.entities()).executes(NpcCommand::delete)));
        root.then(Commands.literal("list").executes(ctx -> list(ctx, -1))
                .then(Commands.argument("radius", IntegerArgumentType.integer(1)).executes(ctx -> list(ctx, IntegerArgumentType.getInteger(ctx, "radius")))));
        root.then(Commands.literal("reload").executes(ctx -> {
            DialogManager.reload(ctx.getSource().getServer());
            ctx.getSource().sendSuccess(() -> Lang.cmd("reloaded", DialogManager.all(ctx.getSource().getServer()).size()), true);
            return 1;
        }));
        root.then(Commands.literal("admin").executes(ctx -> {
            NpcAdmin.sendList(ctx.getSource().getPlayerOrException());
            return 1;
        }));
        root.then(Commands.literal("export")
                .then(Commands.literal("npc").then(Commands.argument("npc", EntityArgument.entity())
                        .then(Commands.argument("name", StringArgumentType.word()).executes(NpcCommand::exportNpc))))
                .then(Commands.literal("template").then(Commands.argument("template", StringArgumentType.word()).suggests(TEMPLATES)
                        .then(Commands.argument("name", StringArgumentType.word()).executes(NpcCommand::exportTemplate))))
                .then(Commands.literal("quests").then(Commands.argument("name", StringArgumentType.word()).executes(NpcCommand::exportQuests)))
                .then(Commands.literal("scripts").then(Commands.argument("name", StringArgumentType.word()).executes(NpcCommand::exportScripts))));
        root.then(Commands.literal("import")
                .then(Commands.literal("npc").then(Commands.argument("name", StringArgumentType.word()).suggests(EXPORTS)
                        .executes(ctx -> importNpc(ctx, ctx.getSource().getPosition()))
                        .then(Commands.argument("pos", Vec3Argument.vec3()).executes(ctx -> importNpc(ctx, Vec3Argument.getVec3(ctx, "pos"))))))
                .then(Commands.literal("template").then(Commands.argument("name", StringArgumentType.word()).suggests(EXPORTS)
                        .executes(NpcCommand::importTemplate)))
                .then(Commands.literal("quests").then(Commands.argument("name", StringArgumentType.word()).suggests(EXPORTS)
                        .executes(NpcCommand::importQuests)))
                .then(Commands.literal("scripts").then(Commands.argument("name", StringArgumentType.word()).suggests(EXPORTS)
                        .executes(NpcCommand::importScripts))));
        root.then(Commands.literal("import").then(Commands.argument("name",StringArgumentType.word()).suggests(EXPORTS).executes(ctx->com.ksorgh.yblknpc.data.NpcTransfer.importFile(ctx.getSource(),fileName(ctx),false))));
        root.then(Commands.literal("export").then(Commands.literal("factions").then(Commands.argument("name",StringArgumentType.word()).executes(ctx->written(ctx,fileName(ctx),"factions",com.ksorgh.yblknpc.faction.FactionManager.get(ctx.getSource().getServer()).save(new CompoundTag()))))));
        root.then(Commands.literal("files").executes(ctx->{com.ksorgh.yblknpc.network.NbtTransfer.sendToPlayer(ctx.getSource().getPlayerOrException(),com.ksorgh.yblknpc.data.NpcTransfer.LIST,new CompoundTag());return 1;}));
        var registered=dispatcher.register(root);
        dispatcher.register(Commands.literal("yblknpc").requires(source->source.hasPermission(ServerConfig.EDIT_PERMISSION_LEVEL.get())).redirect(registered));
    }

    static NpcEntity npcArgument(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        Entity entity = EntityArgument.getEntity(ctx, name);
        if (entity instanceof NpcEntity npc) {
            return npc;
        }
        throw NOT_NPC.create(entity.getDisplayName());
    }

    private static int edit(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        NpcEditing.open(player, npcArgument(ctx, "npc"));
        return 1;
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx, Vec3 pos) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "template");
        NpcTemplates.Template template = NpcTemplates.get(ctx.getSource().getServer()).template(id);
        if (template == null) {
            throw NO_TEMPLATE.create(id);
        }
        NpcEntity npc = NpcTemplates.spawn(ctx.getSource().getLevel(), template, pos, ctx.getSource().getRotation().y);
        return spawned(ctx, npc);
    }

    private static int cloneNpc(CommandContext<CommandSourceStack> ctx, @Nullable Vec3 pos) throws CommandSyntaxException {
        NpcEntity original = npcArgument(ctx, "npc");
        Vec3 target = pos != null ? pos : original.position().add(1.0, 0.0, 0.0);
        NpcEntity npc = NpcTemplates.spawn(ctx.getSource().getLevel(), NpcTemplates.capture(original), original.blockPosition(), target,
                original.getYRot());
        return spawned(ctx, npc);
    }

    private static int spawned(CommandContext<CommandSourceStack> ctx, @Nullable NpcEntity npc) {
        if (npc == null) {
            ctx.getSource().sendFailure(Lang.msg("spawn_failed"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Lang.msg("npc_created", npc.getDisplayName()), true);
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<? extends Entity> entities = EntityArgument.getEntities(ctx, "npcs");
        int removed = 0;
        for (Entity entity : entities) {
            if (entity instanceof NpcEntity npc) {
                npc.discard();
                removed++;
            }
        }
        int count = removed;
        ctx.getSource().sendSuccess(() -> Lang.cmd("deleted", count), true);
        return removed;
    }

    private static int list(CommandContext<CommandSourceStack> ctx, int radius) {
        Vec3 from = ctx.getSource().getPosition();
        List<NpcEntity> npcs = NpcAdmin.loaded(ctx.getSource().getServer()).stream()
                .filter(npc -> radius < 0 || npc.level() == ctx.getSource().getLevel() && npc.position().distanceTo(from) <= radius)
                .sorted(Comparator.comparingDouble(npc -> npc.level() == ctx.getSource().getLevel() ? npc.position().distanceTo(from) : 1e9))
                .toList();
        ctx.getSource().sendSuccess(() -> Lang.cmd("list.header", npcs.size()), false);
        for (NpcEntity npc : npcs.subList(0, Math.min(50, npcs.size()))) {
            String dimension = npc.level().dimension().location().toString();
            String tp = "/execute in " + dimension + " run tp @s " + npc.getBlockX() + " " + npc.getBlockY() + " " + npc.getBlockZ();
            Component line = Component.literal(" • ").append(npc.getDisplayName()).append(Component.literal(
                    "  " + npc.getBlockX() + " " + npc.getBlockY() + " " + npc.getBlockZ() + "  " + dimension).withStyle(ChatFormatting.GRAY))
                    .withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, tp))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Lang.cmd("list.teleport"))));
            ctx.getSource().sendSuccess(() -> line, false);
        }
        return npcs.size();
    }

    // ---- export / import ---------------------------------------------------------------------------------------

    private static String fileName(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "name");
        if (!NpcExport.isValidName(name)) {
            throw BAD_FILE.create(name);
        }
        return name;
    }

    private static int written(CommandContext<CommandSourceStack> ctx, String name, String type, CompoundTag content) {
        try {
            var file = NpcExport.write(ctx.getSource().getServer(), name, type, content);
            ctx.getSource().sendSuccess(() -> Lang.cmd("export.done", file.getFileName().toString()), true);
            return 1;
        } catch (IOException e) {
            ctx.getSource().sendFailure(Lang.cmd("export.failed", e.getMessage()));
            return 0;
        }
    }

    private static int exportNpc(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        NpcEntity npc = npcArgument(ctx, "npc");
        CompoundTag content = new CompoundTag();
        content.putString("Name", npc.getName().getString());
        NbtUtil.putPos(content, "Origin", npc.blockPosition());
        content.put("Data", NpcTemplates.capture(npc));
        return written(ctx, fileName(ctx), "npc", content);
    }

    private static int exportTemplate(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String id = StringArgumentType.getString(ctx, "template");
        NpcTemplates.Template template = NpcTemplates.get(ctx.getSource().getServer()).template(id);
        if (template == null) {
            throw NO_TEMPLATE.create(id);
        }
        CompoundTag content = new CompoundTag();
        content.putString("Name", template.name);
        content.putString("Tab", template.tab);
        NbtUtil.putPos(content, "Origin", template.origin);
        content.put("Data", template.data.copy());
        return written(ctx, fileName(ctx), "template", content);
    }

    private static int exportQuests(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ListTag list = new ListTag();
        QuestManager.get(ctx.getSource().getServer()).all().forEach(quest -> list.add(quest.save()));
        CompoundTag content = new CompoundTag();
        content.put("Quests", list);
        return written(ctx, fileName(ctx), "quests", content);
    }

    private static int exportScripts(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ListTag list = new ListTag();
        ScriptLibrary.get(ctx.getSource().getServer()).all().forEach(script -> list.add(script.save()));
        CompoundTag content = new CompoundTag();
        content.put("Scripts", list);
        return written(ctx, fileName(ctx), "scripts", content);
    }

    /** Reads an export of the expected type(s); fails with a message otherwise. */
    @Nullable
    private static CompoundTag readFile(CommandContext<CommandSourceStack> ctx, String... types) throws CommandSyntaxException {
        String name = fileName(ctx);
        MinecraftServer server = ctx.getSource().getServer();
        CompoundTag content;
        try {
            content = NpcExport.read(server, name);
        } catch (IOException | RuntimeException e) {
            ctx.getSource().sendFailure(Lang.cmd("export.read_failed", name + ".json"));
            return null;
        }
        if (!List.of(types).contains(content.getString("Type"))) {
            ctx.getSource().sendFailure(Lang.cmd("export.wrong_type", name + ".json", content.getString("Type")));
            return null;
        }
        if (!NpcPermissions.canUseCommands(ctx.getSource(), content)) {
            ctx.getSource().sendFailure(Lang.msg("no_command_permission"));
            return null;
        }
        com.ksorgh.yblknpc.data.NpcTransfer.install(server,content);
        for(var warning:com.ksorgh.yblknpc.data.NpcTransfer.warnings(content))ctx.getSource().sendSuccess(()->Lang.gui("exports.missing",warning),false);
        return content;
    }

    private static BlockPos origin(CompoundTag content) {
        BlockPos origin = NbtUtil.getPos(content, "Origin");
        return origin != null ? origin : BlockPos.ZERO;
    }

    private static int importNpc(CommandContext<CommandSourceStack> ctx, Vec3 pos) throws CommandSyntaxException {
        CompoundTag content = readFile(ctx, "npc", "template");
        if (content == null) {
            return 0;
        }
        NpcEntity npc = NpcTemplates.spawn(ctx.getSource().getLevel(), content.getCompound("Data"), origin(content), pos,
                ctx.getSource().getRotation().y);
        return spawned(ctx, npc);
    }

    private static int importTemplate(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CompoundTag content = readFile(ctx, "npc", "template");
        if (content == null) {
            return 0;
        }
        NpcTemplates.Template template = NpcTemplates.get(ctx.getSource().getServer())
                .add(NbtUtil.getString(content, "Name", "npc", 64), NbtUtil.getString(content, "Tab", "", 32), origin(content),
                        content.getCompound("Data"));
        if (template == null) {
            ctx.getSource().sendFailure(Lang.cmd("template.full"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Lang.msg("template.saved", template.name), true);
        return 1;
    }

    private static int importQuests(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CompoundTag content = readFile(ctx, "quests");
        if (content == null) {
            return 0;
        }
        QuestManager manager = QuestManager.get(ctx.getSource().getServer());
        int count = 0;
        for (CompoundTag entry : NbtUtil.getCompounds(content, "Quests", QuestManager.MAX_QUESTS)) {
            Quest quest = Quest.load(entry);
            if (Quest.isValidId(quest.id)) {
                manager.put(quest);
                count++;
            }
        }
        int imported = count;
        ctx.getSource().sendSuccess(() -> Lang.cmd("import.done", imported), true);
        return count;
    }

    private static int importScripts(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CompoundTag content = readFile(ctx, "scripts");
        if (content == null) {
            return 0;
        }
        ScriptLibrary library = ScriptLibrary.get(ctx.getSource().getServer());
        int count = 0;
        for (CompoundTag entry : NbtUtil.getCompounds(content, "Scripts", ScriptLibrary.MAX_SCRIPTS)) {
            ScriptLibrary.Entry script = ScriptLibrary.Entry.load(entry);
            if (ScriptLibrary.isValidId(script.id)) {
                library.put(script);
                count++;
            }
        }
        int imported = count;
        ctx.getSource().sendSuccess(() -> Lang.cmd("import.done", imported), true);
        return count;
    }
}
