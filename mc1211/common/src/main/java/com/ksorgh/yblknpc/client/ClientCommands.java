package com.ksorgh.yblknpc.client;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.screen.CurrencyScreen;
import com.ksorgh.yblknpc.client.gui.screen.DialogEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.JournalScreen;
import com.ksorgh.yblknpc.client.gui.screen.QuestEditorScreen;
import com.ksorgh.yblknpc.client.gui.screen.ScriptLibraryScreen;
import com.ksorgh.yblknpc.client.gui.screen.TemplateBrowserScreen;
import com.ksorgh.yblknpc.client.gui.screen.SettingsScreen;
import com.ksorgh.yblknpc.client.skin.NpcSkins;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.spawn.SpawnRules;
import com.ksorgh.yblknpc.util.Lang;

import java.util.function.Supplier;

/** Client-side {@code /yblk_npc} command: opens client screens without a server round trip. */
public final class ClientCommands {
    private ClientCommands() {
    }

    public static <T> void register(CommandDispatcher<T> dispatcher) {
        dispatcher.register(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("yblk_npc")
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("settings").executes(ctx -> open(() -> new SettingsScreen(null))))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("dialogs").executes(ctx -> open(() -> new DialogEditorScreen(null, null))))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("scripts").executes(ctx -> open(() -> new ScriptLibraryScreen(null))))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("quests").executes(ctx -> open(() -> new QuestEditorScreen(null, null))))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("templates").executes(ctx -> open(() -> new TemplateBrowserScreen(null))))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("currency").executes(ctx -> open(() -> new CurrencyScreen(null))))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("journal").executes(ctx -> open(JournalScreen::new)))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("spawning").executes(ctx -> {
                    NbtTransfer.sendToServer(SpawnRules.CHANNEL_GET, new CompoundTag());
                    return 1;
                }))
                .then(com.mojang.brigadier.builder.LiteralArgumentBuilder.<T>literal("reloadskins").executes(ctx -> {
                    NpcSkins.reload();
                    Minecraft.getInstance().player.sendSystemMessage(Lang.msg("skins_reloaded"));
                    return 1;
                })));
    }

    /** The chat screen closes right after a command runs, so the new screen is opened on the next frame. */
    public static int open(Supplier<Screen> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.tell(() -> minecraft.setScreen(screen.get()));
        return 1;
    }
}
