package com.ksorgh.yblknpc.navqa;

import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.io.BufferedWriter;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;

/**
 * Test-only server scene in a copied world. All normal goals and vanilla navigation execute
 * unchanged.
 */
@Mod("navqa102")
@Mod.EventBusSubscriber(modid = "navqa102")
public final class NavScene {
    static final Path dir = Path.of(System.getProperty("navqa.session"));
    static final String role = System.getProperty("navqa.role");
    static final boolean baseline = Boolean.getBoolean("navqa.baseline");
    static int peers = Integer.getInteger("navqa.peers", 1);
    private static final Map<String, NpcEntity> npcs = new LinkedHashMap<>();
    private static BlockPos origin;
    private static ServerLevel level;
    private static ServerPlayer leader;
    private static ScriptWalkCheck finishedScript, activeScript;
    private static net.minecraft.world.entity.monster.Husk enemy;
    private static BufferedWriter measurements;
    private static Method snapshot;
    private static int tick, wait;
    private static boolean done, hit, gateOpened;
    private static final int LAST = 480;

    static void append(String name, String s) {
        try {
            Files.writeString(
                    dir.resolve(name),
                    s + "\n",
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static NpcEntity npc(String label, int x, int z, BehaviorData behavior) {
        var npc = ModEntities.NPC.get().create(level);
        npc.moveTo(origin.getX() + x + .5, origin.getY(), origin.getZ() + z + .5, 0, 0);
        npc.setCustomName(Component.literal("NavQA/" + label));
        npc.setInvulnerable(true);
        npc.setTransient(true);
        npc.spawnData().respawn = false;
        if (label.equals("Patrol") && ModList.get().isLoaded("mebahelcreaturesdwarven")) {
            var appearance = new AppearanceData();
            appearance.model = AppearanceData.Model.ENTITY;
            appearance.entityType = "mebahelcreaturesdwarven:dwarven_sphere";
            npc.setAppearance(appearance);
        }
        var combat = npc.combat().copy();
        combat.enabled = false;
        combat.retaliate = false;
        combat.attackHostileMobs = false;
        combat.attackHostilePlayers = false;
        combat.attackEnemyNpcs = false;
        combat.defendAllies = false;
        combat.retreatHealth = 0;
        npc.setCombat(combat);
        npc.setBehavior(behavior);
        level.addFreshEntity(npc);
        npcs.put(label, npc);
        return npc;
    }

    private static BehaviorData behavior() {
        var b = new BehaviorData();
        b.returnHome = false;
        b.lookAtPlayers = false;
        return b;
    }

    private static BehaviorData scheduled(int x, int z) {
        var b = behavior();
        b.schedule.enabled = true;
        var row = new ScheduleData.Entry();
        row.from = 0;
        row.to = 0;
        row.point = origin.offset(x, 0, z);
        row.speed = 1;
        b.schedule.entries.add(row);
        return b;
    }

    private static void cell(int x, int z) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = 0; dy < 4; dy++)
                    level.setBlockAndUpdate(
                            origin.offset(x + dx, dy, z + dz), Blocks.STONE.defaultBlockState());
            }
    }

    private static void init(MinecraftServer server) throws Exception {
        leader = server.getPlayerList().getPlayerByName("PlayerQA9");
        if (leader == null) leader = server.getPlayerList().getPlayers().get(0);
        level = leader.serverLevel();
        origin = leader.blockPosition().offset(8, 154 - leader.blockPosition().getY(), 4);
        for (BlockPos p :
                BlockPos.betweenClosed(origin.offset(-12, -1, -24), origin.offset(80, -1, 28)))
            level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        level.setDayTime(1000);
        level.setWeatherParameters(100000, 0, false, false);
        for (var player : server.getPlayerList().getPlayers()) {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            boolean lead = player == leader;
            player.teleportTo(
                    level,
                    origin.getX() + (lead ? 10.5 : 11.5),
                    origin.getY(),
                    origin.getZ() + (lead ? 1.5 : 8.5),
                    lead ? -90 : 180,
                    0);
        }
        String diag =
                System.getProperty("navqa.diagnostics", "com.ksorgh.yblknpc.debug.NavDiagnostics");
        snapshot = Class.forName(diag).getMethod("snapshot", NpcEntity.class);
        measurements = Files.newBufferedWriter(dir.resolve("server.tsv"));
        measurements.write(
                "tick\tactor\tx\tz\tyaw\tbody\thead\tbuilds20\ttotal\treason\treused\tactive\tnodes"
                    + "\tindex\tgoal\tnav\tmove\tlook\tdelta\twaypoint\tfinished\tanim\n");
        finishedScript = new ScriptWalkCheck(npc("ScriptFinished", -8, -15, behavior()), false);
        activeScript = new ScriptWalkCheck(npc("ScriptActive", -8, -18, behavior()), true);
        var b = behavior();
        b.movement = BehaviorData.Movement.FOLLOW;
        b.followPlayer = leader.getGameProfile().getName();
        b.followTeleport = false;
        b.followDistance = 2.0f;
        npc("Follow", 0, 1, b);
        b = behavior();
        b.movement = BehaviorData.Movement.PATH;
        b.pathMode = BehaviorData.PathMode.PING_PONG;
        b.waypoints.add(new BehaviorData.Waypoint(origin.offset(12, 0, 7), 4));
        b.waypoints.add(new BehaviorData.Waypoint(origin.offset(12, 0, -3), 4));
        b.waypoints.add(new BehaviorData.Waypoint(origin.offset(1, 0, -3), 4));
        npc("Patrol", 1, 7, b);
        b = behavior();
        b.home = origin.offset(1, 0, -11);
        b.returnHome = true;
        b.homeYaw = -90;
        npc("Home", 15, -11, b);
        npc("Schedule", 1, -16, scheduled(17, -16));
        for (int x = 1; x <= 16; x++)
            for (int y = 0; y < 3; y++)
                for (int z : new int[] {-20, -22})
                    level.setBlockAndUpdate(
                            origin.offset(x, y, z), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(
                origin.offset(8, 0, -21),
                Blocks.OAK_FENCE_GATE
                        .defaultBlockState()
                        .setValue(
                                net.minecraft.world.level.block.FenceGateBlock.FACING,
                                net.minecraft.core.Direction.EAST));
        npc("Gate", 2, -21, scheduled(15, -21));
        b = behavior();
        b.movement = BehaviorData.Movement.WANDER;
        b.wanderRadius = 9;
        b.home = origin.offset(4, 0, 17);
        npc("Wander", 4, 17, b);
        for (int i = 0; i < 6; i++) {
            int x = 23 + i * 4;
            cell(x, -10);
            npc("Blocked" + i, x, -10, scheduled(x, -20));
        }
        if (!baseline) {
            int x = 47;
            cell(x, -10);
            var original = scheduled(x, -20);
            var settings = original.toTag();
            settings.putBoolean("OverridePathfinding", true);
            settings.putInt("PathRecomputeIntervalTicks", 60);
            settings.putInt("PathRecomputeJitterTicks", 0);
            original.load(settings);
            var custom = npc("Override60", x, -10, original);
            append("override60.txt", custom.behavior().toTag().toString());
        }
        var chaser = npc("Chase", 1, 23, scheduled(2, 23));
        var c = chaser.combat().copy();
        c.enabled = true;
        chaser.setCombat(c);
        enemy = EntityType.HUSK.create(level);
        enemy.moveTo(origin.getX() + 18.5, origin.getY(), origin.getZ() + 23.5, 0, 0);
        enemy.setNoAi(true);
        enemy.setPersistenceRequired();
        level.addFreshEntity(enemy);
        chaser.setTarget(enemy);
        // Old data intentionally only contains the prior movement keys.
        var old = new CompoundTag();
        old.putString("Movement", "FOLLOW");
        old.putFloat("FollowDistance", 4.5f);
        old.putBoolean("FollowTeleport", false);
        var legacy = new BehaviorData();
        legacy.load(old);
        append("old-nbt.txt", legacy.toTag().toString());
        var probe = ModEntities.NPC.get().create(level);
        var model = new AppearanceData();
        model.model = AppearanceData.Model.ENTITY;
        model.entityType = "minecraft:bat";
        model.mob.enabled = true;
        model.mob.flying = true;
        probe.setAppearance(model);
        append(
                "navigators.txt",
                "flying "
                        + probe.getNavigation().getClass().getName()
                        + " / "
                        + probe.getMoveControl().getClass().getName());
        model.entityType = "minecraft:cod";
        model.mob.flying = false;
        model.mob.aquatic = true;
        probe.setAppearance(model);
        append(
                "navigators.txt",
                "aquatic "
                        + probe.getNavigation().getClass().getName()
                        + " / "
                        + probe.getMoveControl().getClass().getName());
        model.mob.aquatic = false;
        probe.setAppearance(model);
        append(
                "navigators.txt",
                "ground "
                        + probe.getNavigation().getClass().getName()
                        + " / "
                        + probe.getMoveControl().getClass().getName());
        probe.discard();
        append(
                "server.txt",
                "ready players="
                        + server.getPlayerCount()
                        + " world="
                        + level.dimension().location()
                        + " origin="
                        + origin);
        append(
                "mode",
                Boolean.getBoolean("navqa.hud") ? "enabled" : baseline ? "baseline" : "disabled");
        append("ready-server", "ready");
    }

    private static String str(CompoundTag t, String k) {
        return t.getString(k).replace("\t", " ").replace("\n", " ");
    }

    private static void record() throws Exception {
        for (var entry : npcs.entrySet()) {
            var n = entry.getValue();
            var d = (CompoundTag) snapshot.invoke(null, n);
            if (tick % 40 == 0
                    && (entry.getKey().equals("Follow") || entry.getKey().equals("Patrol")))
                append("snapshots.txt", tick + " " + entry.getKey() + " " + d);
            measurements.write(
                    String.join(
                                    "\t",
                                    "" + tick,
                                    entry.getKey(),
                                    "" + (n.getX() - origin.getX()),
                                    "" + (n.getZ() - origin.getZ()),
                                    "" + n.getYRot(),
                                    "" + n.yBodyRot,
                                    "" + n.yHeadRot,
                                    "" + d.getInt("Builds"),
                                    "" + d.getLong("Total"),
                                    str(d, "Reason"),
                                    "" + d.getBoolean("Reused"),
                                    "" + d.getBoolean("Active"),
                                    "" + d.getInt("Length"),
                                    "" + d.getInt("Index"),
                                    str(d, "Goal"),
                                    str(d, "Navigation"),
                                    str(d, "MoveControl"),
                                    str(d, "LookControl"),
                                    "" + d.getDouble("TargetDelta"),
                                    "" + n.pathState().index,
                                    "" + n.pathState().finished,
                                    "" + n.walkAnimation.speed())
                            + "\n");
        }
        var loc = leader.position();
        append(
                "leader.tsv",
                tick + "\t" + (loc.x - origin.getX()) + "\t" + (loc.z - origin.getZ()));
        if (tick % 20 == 0) measurements.flush();
    }

    private static void finish(MinecraftServer server, boolean successful) {
        done = true;
        try {
            if (measurements != null) measurements.close();
        } catch (Exception ignored) {
        }
        if (successful)
            append(
                    "server.txt",
                    "COMPLETE watched="
                            + npcs.size()
                            + " players="
                            + server.getPlayerCount()
                            + " chaseHit="
                            + hit);
        append("done-server", "done");
        if (server.isDedicatedServer()) server.halt(false);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        var server = event.getServer();
        try {
            if (npcs.isEmpty()) {
                if (server.getPlayerCount() < peers) return;
                init(server);
            }
            if (!Files.exists(dir.resolve("ready-editor"))
                    || (peers > 1 && !Files.exists(dir.resolve("ready-observer")))) {
                if (++wait > 1800) throw new AssertionError("client readiness timeout");
                return;
            }
            if (++tick == 1) append("drive-player", "start");
            finishedScript.tick(tick);
            activeScript.tick(tick);
            if (tick == 170) append("stop-player", "stop");
            if (tick == 190) append("walk-player", "walk");
            if (tick == 250) append("end-walk", "stop");
            if (tick == 265 && !baseline) {
                for (var p : server.getPlayerList().getPlayers())
                    p.setItemSlot(
                            EquipmentSlot.MAINHAND,
                            new net.minecraft.world.item.ItemStack(
                                    com.ksorgh.yblknpc.registry.ModItems.DEBUG_WAND.get()));
                append("aim", "aim at patrol");
            }
            var gate = level.getBlockState(origin.offset(8, 0, -21));
            if (!gateOpened && gate.getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN)) {
                gateOpened = true;
                append("server.txt", "gate opened by walking NPC tick=" + tick);
            }
            if (tick == 245)
                for (int y = 0; y < 4; y++)
                    level.setBlockAndUpdate(
                            origin.offset(23, y, -11), Blocks.AIR.defaultBlockState());
            if (!hit && enemy.getHealth() < enemy.getMaxHealth()) {
                hit = true;
                append("server.txt", "chase damage tick=" + tick + " hp=" + enemy.getHealth());
                enemy.discard();
                npcs.get("Chase").setTarget(null);
            }
            if (tick <= LAST) record();
            boolean hud = Boolean.getBoolean("navqa.hud");
            if (tick == LAST && hud) {
                leader.teleportTo(
                        level, origin.getX() + 6.5, origin.getY(), origin.getZ() + 12.5, 180, 0);
            }
            if (tick == (hud ? LAST + 85 : LAST)) append("end-measurement", "done");
            if (tick > LAST
                    && Files.exists(dir.resolve("done-editor"))
                    && (peers == 1 || Files.exists(dir.resolve("done-observer"))))
                finish(server, true);
            if (tick > LAST + 450) throw new AssertionError("Client completion timeout");
        } catch (Throwable t) {
            t.printStackTrace();
            append("server.txt", "FAIL " + t);
            finish(server, false);
        }
    }
}
