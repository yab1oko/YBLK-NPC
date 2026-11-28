package com.ksorgh.yblknpc.navqa;

import com.ksorgh.yblknpc.entity.NpcEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.*;
import java.util.*;

/** Records the positions interpolated by each independent production client. */
@Mod.EventBusSubscriber(modid = "navqa102", value = Dist.CLIENT)
public final class NavClient {
    private static boolean ready, done;
    private static int ticks;
    private static int validNavigation;
    private static boolean tookScreenshot, defaultOffWitness;
    private static double startX, startZ;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        var mc = Minecraft.getInstance();
        try {
            ticks++;
            mc.options.pauseOnLostFocus = false;
            if (mc.level == null || mc.player == null) {
                if (ticks % 30 == 0
                        && (mc.screen instanceof ConfirmScreen
                                || mc.screen instanceof BackupConfirmScreen))
                    mc.screen.children().stream()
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
                if (ticks % 100 == 0)
                    System.out.println(
                            "NavQA client waiting "
                                    + (mc.screen == null
                                            ? "null"
                                            : mc.screen.getClass().getName()));
                return;
            }
            var actors = new ArrayList<NpcEntity>();
            for (var entity : mc.level.entitiesForRendering())
                if (entity instanceof NpcEntity n && n.getName().getString().startsWith("NavQA/"))
                    actors.add(n);
            if (!ready
                    && Files.exists(NavScene.dir.resolve("ready-server"))
                    && actors.size() >= 3) {
                ready = true;
                mc.setScreen(null);
                startX = mc.player.getX();
                startZ = mc.player.getZ();
                NavScene.append("ready-" + NavScene.role, "tracked " + actors.size());
                NavScene.append(
                        "client-" + NavScene.role + ".tsv",
                        "tick\tactor\tx\tz\tbody\thead\tlimb\tclientHasPath");
            }
            if (!ready) return;
            if (NavScene.role.equals("editor")
                    && Files.exists(NavScene.dir.resolve("drive-player"))) {
                boolean sneaking = !Files.exists(NavScene.dir.resolve("stop-player"));
                boolean moving =
                        sneaking
                                || Files.exists(NavScene.dir.resolve("walk-player"))
                                        && !Files.exists(NavScene.dir.resolve("end-walk"));
                if (moving) {
                    mc.player.setYRot(-90);
                    mc.player.setXRot(0);
                }
                mc.options.keyUp.setDown(moving);
                mc.options.keyShift.setDown(sneaking);
            }
            long time = mc.level.getGameTime();
            StringBuilder rows = new StringBuilder();
            if (!NavScene.baseline && Files.exists(NavScene.dir.resolve("aim"))) {
                var patrol =
                        actors.stream()
                                .filter(n -> n.getName().getString().equals("NavQA/Patrol"))
                                .findFirst()
                                .orElse(null);
                if (patrol != null)
                    mc.player.lookAt(
                            net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                            patrol.getEyePosition());
                int delivered = 0;
                for (var overlay : com.ksorgh.yblknpc.client.debug.ClientDebug.overlay()) {
                    var trace =
                            (net.minecraft.nbt.CompoundTag)
                                    overlay.getClass().getMethod("navigation").invoke(overlay);
                    if (trace.isEmpty()) continue;
                    if (!Boolean.getBoolean("navqa.hud"))
                        throw new AssertionError("Default settings leaked path overlay");
                    delivered++;
                    if (ticks % 10 == 0)
                        NavScene.append(
                                "hud-" + NavScene.role + ".txt",
                                time + " " + overlay.id() + " " + trace);
                }
                if (!defaultOffWitness
                        && !Boolean.getBoolean("navqa.hud")
                        && com.ksorgh.yblknpc.client.debug.ClientDebug.overlay().size() >= 3) {
                    defaultOffWitness = true;
                    NavScene.append(
                            "hud-off-" + NavScene.role + ".txt",
                            "received wand overlay, all optional navigation compounds empty");
                }
                if (delivered > 1)
                    throw new AssertionError(
                            "Unexpected navigation snapshots for " + delivered + " NPCs");
            }
            for (var n : actors) {
                String name = n.getName().getString().substring(6);
                if (name.startsWith("Blocked")) continue;
                rows.append(time)
                        .append('\t')
                        .append(name)
                        .append('\t')
                        .append(n.getX())
                        .append('\t')
                        .append(n.getZ())
                        .append('\t')
                        .append(n.yBodyRot)
                        .append('\t')
                        .append(n.yHeadRot)
                        .append('\t')
                        .append(n.walkAnimation.speed())
                        .append('\t')
                        .append(!n.getNavigation().isDone())
                        .append('\n');
            }
            Files.writeString(
                    NavScene.dir.resolve("client-" + NavScene.role + ".tsv"),
                    rows,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
            if (Files.exists(NavScene.dir.resolve("end-measurement"))) {
                mc.options.keyShift.setDown(false);
                mc.options.keyUp.setDown(false);
                NavScene.append(
                        "done-" + NavScene.role,
                        "actual client movement="
                                + Math.hypot(mc.player.getX() - startX, mc.player.getZ() - startZ));
                done = true;
                mc.stop();
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            NavScene.append("client-failed", failure.toString());
            done = true;
            mc.stop();
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void captureNavigation(net.minecraftforge.client.event.RenderGuiEvent.Post event)
            throws ReflectiveOperationException {
        var mc = Minecraft.getInstance();
        if (!ready
                || done
                || tookScreenshot
                || !Boolean.getBoolean("navqa.hud")
                || mc.screen != null
                || mc.options.hideGui
                || mc.level == null) return;
        for (var overlay : com.ksorgh.yblknpc.client.debug.ClientDebug.overlay()) {
            var npc = mc.level.getEntity(overlay.id());
            if (npc == null || !npc.getName().getString().equals("NavQA/Patrol")) continue;
            var trace =
                    (net.minecraft.nbt.CompoundTag)
                            overlay.getClass().getMethod("navigation").invoke(overlay);
            if (!trace.getBoolean("Active")
                    || !trace.getBoolean("Reused")
                    || trace.getList("Nodes", 10).isEmpty()) continue;
            if (++validNavigation < 4) return;
            event.getGuiGraphics().flush();
            net.minecraft.client.Screenshot.grab(
                    mc.gameDirectory,
                    "navigation-" + NavScene.role + ".png",
                    mc.getMainRenderTarget(),
                    message -> {});
            tookScreenshot = true;
            NavScene.append(
                    "hud-shot-" + NavScene.role + ".txt",
                    "world="
                            + mc.level.getGameTime()
                            + " entity="
                            + overlay.id()
                            + " patrol="
                            + npc.getId()
                            + " "
                            + trace);
            return;
        }
        validNavigation = 0;
    }
}
