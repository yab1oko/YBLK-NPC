package com.ksorgh.yblknpc.r3qa;

import com.ksorgh.yblknpc.entity.NpcEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Each client independently samples the client entity's position, displayed torso and head. */
@Mod.EventBusSubscriber(modid = "r3routeqa", value = Dist.CLIENT)
public final class StraightClient {
    static BufferedWriter trace;
    static boolean done;
    static int ticks;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        var game = Minecraft.getInstance();
        String role = StraightScene.ROLE;
        try {
            game.options.pauseOnLostFocus = false;
            ticks++;
            if (Files.exists(StraightScene.DIR.resolve("failed"))) {
                done = true;
                game.stop();
                return;
            }
            if (game.level == null || game.player == null) {
                if (ticks % 20 == 0
                        && (game.screen instanceof ConfirmScreen
                                || game.screen instanceof BackupConfirmScreen))
                    game.screen.children().stream()
                            .filter(Button.class::isInstance)
                            .map(Button.class::cast)
                            .filter(
                                    b ->
                                            b.getMessage()
                                                    .getString()
                                                    .toLowerCase(Locale.ROOT)
                                                    .matches(
                                                            ".*(continue|proceed|продолжить|загрузить).*"))
                            .findFirst()
                            .ifPresent(Button::onPress);
                return;
            }
            var npcs = new ArrayList<NpcEntity>();
            for (var entity : game.level.entitiesForRendering())
                if (entity instanceof NpcEntity n
                        && n.getName().getString().startsWith(StraightScene.PREFIX)) npcs.add(n);
            if (trace == null) {
                if (npcs.size() < StraightScene.RUNS.size()) {
                    if (ticks % 60 == 0)
                        StraightScene.say(
                                "client-wait-" + role + ".txt",
                                "tracked "
                                        + npcs.stream().map(n -> n.getName().getString()).toList());
                    return;
                }
                game.setScreen(null);
                trace =
                        Files.newBufferedWriter(
                                StraightScene.DIR.resolve("client-" + role + ".tsv"));
                trace.write(StraightScene.HEADER + "\n");
                StraightScene.say("ready-" + role, "tracked " + npcs.size());
            }
            for (var n : npcs)
                StraightScene.row(
                        trace,
                        game.level.getGameTime(),
                        n,
                        !n.getNavigation().isDone(),
                        -1,
                        0,
                        Double.NaN,
                        0);
            if (ticks % 20 == 0) trace.flush();
            if (Files.exists(StraightScene.DIR.resolve("end"))) {
                trace.close();
                StraightScene.say("done-" + role, "PASS client");
                done = true;
                game.stop();
            }
        } catch (Throwable e) {
            e.printStackTrace();
            StraightScene.say("failed", role + " " + e);
            done = true;
            game.stop();
        }
    }
}
