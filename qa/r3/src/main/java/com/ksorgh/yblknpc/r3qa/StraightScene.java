package com.ksorgh.yblknpc.r3qa;

import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.ScheduleData;
import com.ksorgh.yblknpc.debug.NavDiagnostics;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * The independent server fixture generates a disposable arena and records authentic path-following
 * ticks.
 */
@Mod("r3routeqa")
@Mod.EventBusSubscriber(modid = "r3routeqa")
public final class StraightScene {
    static final Path DIR = Path.of(System.getProperty("navqa.session"));
    static final String ROLE = System.getProperty("navqa.role");
    static final String PREFIX = "StraightQA/";
    static final int PEERS = Integer.getInteger("navqa.peers", 1);
    static final String HEADER =
            "time\tactor\tx\ty\tz\tyaw\tbody\thead\tactive\tnode\tlength\tmoveHeading\tbuilds\tfire"
                + "\tfall\tcollision";
    static final int LAST = 490;
    static final Map<String, NpcEntity> actors = new LinkedHashMap<>();
    static BlockPos origin;
    static ServerLevel level;
    static int tick, waiting;
    static BufferedWriter trace;
    static boolean done, arena, doorOpened, changedWall, changedGap;

    record Run(String name, int x, int z, int dx, int dz, float speed) {
        float bearing() {
            return (float) Math.toDegrees(Math.atan2(-dx, dz));
        }
    }

    static final List<Run> RUNS =
            List.of(
                    new Run("axis_walk", 0, 0, 40, 0, 1), new Run("axis_run", 0, 5, 40, 0, 2),
                    new Run("slope_walk", 0, 12, 36, 12, 1), new Run("slope_run", 0, 21, 36, 12, 2),
                    new Run("turn_walk", 0, 36, 40, 0, 1), new Run("wrap_run", 43, 35, -1, -40, 2),
                    new Run("wall", 0, -8, 40, 0, 1.5f), new Run("gap", 0, -18, 40, 0, 1.5f),
                    new Run("fire", 0, -28, 40, 0, 1.5f), new Run("door", 0, -38, 40, 0, 1.5f),
                    new Run("dynamic_wall", 0, -47, 40, 0, 2),
                            new Run("dynamic_gap", 0, -57, 40, 0, 2));

    static void say(String filename, String line) {
        try {
            Files.writeString(
                    DIR.resolve(filename),
                    line + "\n",
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void init(MinecraftServer server) throws IOException {
        var leader = server.getPlayerList().getPlayers().get(0);
        level = leader.serverLevel();
        origin = new BlockPos(leader.getBlockX() - 20, 168, leader.getBlockZ());
        for (BlockPos pos :
                BlockPos.betweenClosed(origin.offset(-4, -1, -63), origin.offset(46, -1, 40)))
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        for (BlockPos pos :
                BlockPos.betweenClosed(origin.offset(17, 0, -10), origin.offset(19, 2, -6)))
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        for (BlockPos pos :
                BlockPos.betweenClosed(origin.offset(17, -1, -20), origin.offset(20, -1, -16)))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, server);
        for (BlockPos pos :
                BlockPos.betweenClosed(origin.offset(17, 0, -29), origin.offset(19, 0, -27))) {
            level.setBlock(pos.below(), Blocks.NETHERRACK.defaultBlockState(), 2);
            level.setBlock(pos, Blocks.FIRE.defaultBlockState(), 2);
        }
        for (int side : new int[] {-39, -37})
            for (BlockPos pos :
                    BlockPos.betweenClosed(origin.offset(11, 0, side), origin.offset(29, 2, side)))
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        var door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        level.setBlock(origin.offset(19, 0, -38), door, 2);
        level.setBlock(
                origin.offset(19, 1, -38), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
        level.setDayTime(3000);
        level.setWeatherParameters(100000, 0, false, false);
        int id = 0;
        for (var player : server.getPlayerList().getPlayers()) {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(
                    level, origin.getX() + 20 + id++, origin.getY() + 5, origin.getZ() - 10, 90, 0);
        }
        say("routes.tsv", "actor\tx\ty\tz\tendX\tendZ\tspeed\tbearing");
        for (Run r : RUNS) {
            var n = ModEntities.NPC.get().create(level);
            double x = origin.getX() + r.x + .5, z = origin.getZ() + r.z + .5;
            float bearing = r.bearing();
            float initial =
                    r.name.equals("turn_walk") ? 90 : r.name.equals("wrap_run") ? -179 : bearing;
            n.moveTo(x, origin.getY(), z, initial, 0);
            n.yBodyRot = initial;
            n.yHeadRot = initial;
            n.yBodyRotO = initial;
            n.yHeadRotO = initial;
            n.setCustomName(Component.literal(PREFIX + r.name));
            n.setTransient(true);
            n.setPersistenceRequired();
            n.spawnData().respawn = false;
            var combat = n.combat().copy();
            combat.enabled = false;
            n.setCombat(combat);
            var b = new BehaviorData();
            b.returnHome = false;
            b.lookAtPlayers = false;
            b.openDoors = true;
            b.closeDoors = true;
            b.schedule.enabled = true;
            var leg = new ScheduleData.Entry();
            leg.from = 0;
            leg.to = 0;
            leg.point = origin.offset(r.x + r.dx, 0, r.z + r.dz);
            leg.speed = r.speed;
            b.schedule.entries.add(leg);
            n.setBehavior(b);
            n.setNoAi(true);
            level.addFreshEntity(n);
            actors.put(r.name, n);
            say(
                    "routes.tsv",
                    String.join(
                            "\t",
                            r.name,
                            "" + x,
                            "" + origin.getY(),
                            "" + z,
                            "" + (x + r.dx),
                            "" + (z + r.dz),
                            "" + r.speed,
                            "" + bearing));
        }
        trace = Files.newBufferedWriter(DIR.resolve("server.tsv"));
        trace.write(HEADER + "\n");
        arena = true;
        say("ready-server", "players=" + server.getPlayerCount());
    }

    static void row(
            BufferedWriter writer,
            long time,
            NpcEntity n,
            boolean active,
            int index,
            int length,
            double wanted,
            int builds)
            throws IOException {
        writer.write(
                String.join(
                        "\t",
                        "" + time,
                        n.getName().getString().substring(PREFIX.length()),
                        "" + n.getX(),
                        "" + n.getY(),
                        "" + n.getZ(),
                        "" + n.getYRot(),
                        "" + n.yBodyRot,
                        "" + n.yHeadRot,
                        "" + active,
                        "" + index,
                        "" + length,
                        "" + wanted,
                        "" + builds,
                        "" + n.isOnFire(),
                        "" + n.fallDistance,
                        "" + n.horizontalCollision));
        writer.newLine();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();
        try {
            if (!arena) {
                if (server.getPlayerCount() < PEERS) return;
                init(server);
            }
            if (!Files.exists(DIR.resolve("ready-editor"))
                    || PEERS > 1 && !Files.exists(DIR.resolve("ready-observer"))) {
                if (++waiting > 2000) throw new AssertionError("No client ready");
                return;
            }
            if (++tick == 1) {
                for (var n : actors.values()) n.setNoAi(false);
                say("start", "" + level.getGameTime());
            }
            if (tick <= LAST) {
                if (!changedWall && actors.get("dynamic_wall").getX() > origin.getX() + 9) {
                    changedWall = true;
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    origin.offset(17, 0, -49), origin.offset(19, 2, -45)))
                        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                    say("dynamic.txt", "wall " + tick);
                }
                if (!changedGap && actors.get("dynamic_gap").getX() > origin.getX() + 9) {
                    changedGap = true;
                    for (BlockPos pos :
                            BlockPos.betweenClosed(
                                    origin.offset(17, -1, -59), origin.offset(20, -1, -55)))
                        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    say("dynamic.txt", "gap " + tick);
                }
                for (var e : actors.entrySet()) {
                    var n = e.getValue();
                    var nav = n.getNavigation();
                    var p = nav.getPath();
                    var move = n.getMoveControl();
                    var data = NavDiagnostics.snapshot(n);
                    double heading =
                            move.hasWanted() || p != null && !p.isDone()
                                    ? Math.toDegrees(
                                            Math.atan2(
                                                    n.getX() - move.getWantedX(),
                                                    move.getWantedZ() - n.getZ()))
                                    : Double.NaN;
                    row(
                            trace,
                            level.getGameTime(),
                            n,
                            p != null && !p.isDone(),
                            p == null ? -1 : p.getNextNodeIndex(),
                            p == null ? 0 : p.getNodeCount(),
                            heading,
                            data.getInt("Builds"));
                    if (tick % 20 == 0 && e.getKey().endsWith("_run"))
                        say("diagnostics.txt", tick + " " + e.getKey() + " " + data);
                }
                if (!doorOpened
                        && level.getBlockState(origin.offset(19, 0, -38))
                                .getValue(DoorBlock.OPEN)) {
                    doorOpened = true;
                    say("door.txt", "opened at " + tick);
                }
                if (tick % 20 == 0) trace.flush();
            }
            if (tick == LAST) {
                trace.close();
                say("end", "" + level.getGameTime());
            }
            if (tick > LAST
                    && Files.exists(DIR.resolve("done-editor"))
                    && (PEERS == 1 || Files.exists(DIR.resolve("done-observer")))) {
                done = true;
                say("complete", "PASS server");
                if (server.isDedicatedServer()) server.halt(false);
            }
            if (tick > LAST + 320) throw new AssertionError("No client completion");
        } catch (Throwable ex) {
            done = true;
            ex.printStackTrace();
            say("failed", ex.toString());
            if (server.isDedicatedServer()) server.halt(false);
        }
    }
}
