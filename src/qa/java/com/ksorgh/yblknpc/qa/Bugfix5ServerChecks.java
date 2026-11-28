package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Dedicated-server smoke/regression checks. Only the development -Pqa source set contains this class. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
public final class Bugfix5ServerChecks {
    private static MinecraftServer server;
    private static int ticks;
    private static NpcEntity npc;
    private static LivingEntity target;
    private static boolean finished;
    private static final List<String> RESULTS = new ArrayList<>();

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if(Boolean.getBoolean("yblk_npc.qaFull")||Boolean.getBoolean("yblk_npc.qaFullClient"))return;
        if (Boolean.getBoolean("yblk_npc.qa6") || Boolean.getBoolean("yblk_npc.qa7") || Boolean.getBoolean("yblk_npc.qa8") || Boolean.getBoolean("yblk_npc.qa8server")) return;
        if (event.getServer().isDedicatedServer()) server = event.getServer();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (server == null || finished || event.phase != TickEvent.Phase.END) return;
        try {
            ticks++;
            if (ticks == 1) {
                var level = server.overworld();
                var spawn = level.getSharedSpawnPos();
                double x = spawn.getX() + 0.5;
                double z = spawn.getZ() + 0.5;
                double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, spawn.getX(), spawn.getZ());
                npc = ModEntities.NPC.get().create(level);
                npc.moveTo(x, y, z, 0, 0);
                AppearanceData appearance = new AppearanceData();
                appearance.model = AppearanceData.Model.ENTITY;
                appearance.entityType = "minecraft:iron_golem";
                npc.setAppearance(appearance);
                CombatData combat = new CombatData();
                combat.enabled = true;
                combat.retaliate = false;
                combat.attackHostileMobs = false;
                combat.attackHostilePlayers = false;
                combat.attackEnemyNpcs = false;
                combat.retreatHealth = 0;
                npc.setCombat(combat);
                npc.setInvulnerable(true);
                target = EntityType.HUSK.create(level);
                target.moveTo(x + 1.5, y, z, 0, 0);
                ((net.minecraft.world.entity.Mob) target).setNoAi(true);
                target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                target.setHealth(1000);
                level.addFreshEntity(npc);
                level.addFreshEntity(target);
                npc.setTarget(target);
                check("no Better Combat priority for mob models", !CompatHooks.betterCombat(npc));
                CompoundTag saved = npc.saveWithoutId(new CompoundTag());
                NpcEntity loaded = ModEntities.NPC.get().create(level);
                loaded.load(saved);
                check("existing NPC NBT round trip", loaded.appearance().entityType.equals(appearance.entityType)
                        && loaded.appearance().model == AppearanceData.Model.ENTITY && loaded.combat().enabled);
                loaded.discard();
                if (CompatHooks.isLoaded(CompatHooks.GECKOLIB)) {
                    var type = ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.fromNamespaceAndPath("endermanoverhaul", "badlands_enderman"));
                    var model = (LivingEntity) type.create(level);
                    check("Geo detection without loading client render classes", com.ksorgh.yblknpc.compat.geckolib.GeckoDisguiseBridge.isGeo(model));
                    model.discard();
                }
            }
            if (npc != null) npc.setTarget(target);
            if (ticks == 100) {
                check("native attack state on dedicated server", !npc.mobAttackState().isEmpty() && npc.mobAttackState().getByte("Event") == 4);
                check("native attack damage on dedicated server", target.getHealth() < target.getMaxHealth());
                finish(true, null);
            }
        } catch (Throwable failure) {
            finish(false, failure);
        }
    }

    private static void check(String label, boolean pass) {
        RESULTS.add((pass ? "PASS " : "FAIL ") + label);
        if (!pass) throw new AssertionError(label);
    }

    private static void finish(boolean pass, Throwable failure) {
        finished = true;
        try {
            if (failure != null) {
                RESULTS.add(failure.toString());
                failure.printStackTrace();
            }
            if (npc != null) npc.discard();
            if (target != null) target.discard();
            RESULTS.add(pass ? "ALL CHECKS PASSED" : "CHECKS FAILED");
            Files.write(Path.of("bugfix5-server-results.txt"), RESULTS);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
        server.halt(false);
    }
}
