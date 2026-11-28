package com.ksorgh.yblknpc.client;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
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
@Mod.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class ClientCommands {
    private ClientCommands() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("yblk_npc")
                .then(Commands.literal("settings").executes(ctx -> open(() -> new SettingsScreen(null))))
                .then(Commands.literal("dialogs").executes(ctx -> open(() -> new DialogEditorScreen(null, null))))
                .then(Commands.literal("scripts").executes(ctx -> open(() -> new ScriptLibraryScreen(null))))
                .then(Commands.literal("quests").executes(ctx -> open(() -> new QuestEditorScreen(null, null))))
                .then(Commands.literal("templates").executes(ctx -> open(() -> new TemplateBrowserScreen(null))))
                .then(Commands.literal("currency").executes(ctx -> open(() -> new CurrencyScreen(null))))
                .then(Commands.literal("journal").executes(ctx -> open(JournalScreen::new)))
                .then(Commands.literal("spawning").executes(ctx -> {
                    NbtTransfer.sendToServer(SpawnRules.CHANNEL_GET, new CompoundTag());
                    return 1;
                }))
                .then(Commands.literal("reloadskins").executes(ctx -> {
                    NpcSkins.reload();
                    ctx.getSource().sendSystemMessage(Lang.msg("skins_reloaded"));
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
