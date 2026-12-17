package com.ksorgh.yblknpc.command;

import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.mail.MailManager;

@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class ModCommands {
    private ModCommands() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        NpcCommand.register(event.getDispatcher());
        FactionCommand.register(event.getDispatcher());
        ReputationCommand.register(event.getDispatcher());
        MoneyCommand.register(event.getDispatcher());
        QuestCommand.register(event.getDispatcher());
        event.getDispatcher().register(Commands.literal("npcmail").executes(ctx -> {
            MailManager.sendBox(ctx.getSource().getPlayerOrException());
            return 1;
        }));
    }
}
