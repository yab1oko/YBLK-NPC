package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** Exercises common-side profile capture, real melee damage and optional-dependency class loading. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID)
public final class Bugfix8ServerChecks {
    private static final List<String> RESULTS=new ArrayList<>();
    private static final List<NpcEntity> NPCS=new ArrayList<>();
    private static final List<LivingEntity> TARGETS=new ArrayList<>();
    private static final Set<Integer> HIT=new HashSet<>();
    private static final Map<Integer,Float> PREVIOUS=new HashMap<>();
    private static MinecraftServer server;private static int ticks;private static boolean done;
    private static final Set<UUID> PLAYERS=new HashSet<>();private static int concurrent;
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa8server"))return;server=event.getServer();
        try{
            boolean geo=CompatHooks.isLoaded(CompatHooks.GECKOLIB);var types=geo?List.of("endermanoverhaul:badlands_enderman","creeperoverhaul:bamboo_creeper","graveyard:ghoul"):List.of("minecraft:warden","minecraft:iron_golem","minecraft:ravager");
            var level=server.overworld();var origin=level.getSharedSpawnPos();double y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,origin.getX(),origin.getZ())+30;
            for(int i=0;i<types.size();i++){
                var npc=ModEntities.NPC.get().create(level);npc.moveTo(origin.getX()+i*5,y,origin.getZ(),0,0);npc.setNoGravity(true);npc.setImmovable(true);npc.setInvulnerable(true);
                npc.setCustomName(net.minecraft.network.chat.Component.literal("QA8/"+types.get(i)));
                var a=new AppearanceData();a.model=AppearanceData.Model.ENTITY;a.entityType=types.get(i);a.mob.enabled=true;a.mob.reach=3;a.mob.cooldown=40;npc.setAppearance(a);
                if(geo){check("legacy/command model captures profile on dedicated server: "+a.entityType,npc.appearance().profile.matches(npc.appearance()));check("source hit delay: "+a.entityType,npc.appearance().profile.attacks.get(0).hit()==(i==2?2:0));}
                var tag=npc.saveWithoutId(new net.minecraft.nbt.CompoundTag());var restored=ModEntities.NPC.get().create(level);restored.load(tag);check("dedicated profile NBT roundtrip: "+a.entityType,restored.appearance().profile.toTag().equals(npc.appearance().profile.toTag()));restored.discard();
                var combat=new CombatData();combat.enabled=true;combat.retaliate=false;combat.attackHostileMobs=false;combat.attackEnemyNpcs=false;combat.attackHostilePlayers=false;combat.defendAllies=false;combat.retreatHealth=0;if(i==0&&Boolean.getBoolean("yblk_npc.qaFullMP")){combat.boss.enabled=true;combat.boss.name="Multiplayer boss";combat.boss.music="minecraft:music_disc.cat";}npc.setCombat(combat);
                var target=EntityType.HUSK.create(level);target.moveTo(npc.getX()+1.2,y,npc.getZ(),0,0);target.setNoAi(true);target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000);target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);target.setHealth(100000);level.addFreshEntity(npc);level.addFreshEntity(target);npc.setTarget(target);NPCS.add(npc);TARGETS.add(target);
            }
            check("dedicated startup GeckoLib="+geo,true);
            if(geo){
                var migrated=ModEntities.NPC.get().create(level);var old=new AppearanceData();old.model=AppearanceData.Model.ENTITY;old.entityType="graveyard:ghoul";old.animations.timedAttacks=true;old.animations.attackTicks=14;old.animations.discoveredHitTick=7;migrated.setAppearance(old);
                check("legacy AUTO-derived midpoint migrates to native hit delay",!migrated.appearance().animations.timedAttacks&&migrated.appearance().profile.attacks.get(0).hit()==2);
                old.animations.hitTick=6;migrated.setAppearance(old);check("explicit legacy timing remains intact",migrated.appearance().animations.timedAttacks&&migrated.appearance().animations.hitTick==6);migrated.discard();
            }
        }catch(Throwable failure){finish(failure);}
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(server==null||done||event.phase!=TickEvent.Phase.END)return;
        try{
            ticks++;
            if(Boolean.getBoolean("yblk_npc.qa8mp")){
                concurrent=Math.max(concurrent,server.getPlayerCount());
                for(var player:server.getPlayerList().getPlayers())if(player.getGameProfile().getName().startsWith("QA8")&&PLAYERS.add(player.getUUID())){
                    server.getPlayerList().op(player.getGameProfile());player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);var first=NPCS.get(0);player.teleportTo(first.getX(),first.getY(),first.getZ()-4);player.getAbilities().flying=true;player.onUpdateAbilities();
                }
            }
            for(int i=0;i<NPCS.size();i++){
                var npc=NPCS.get(i);var target=TARGETS.get(i);npc.setNoGravity(true);npc.setTarget(target);var previous=PREVIOUS.put(i,target.getHealth());
                if(previous!=null&&target.getHealth()<previous){var state=npc.mobAttackState();check("damage at native hit frame: "+npc.appearance().entityType,npc.level().getGameTime()-state.getLong("Start")==state.getInt("Hit"));HIT.add(i);}
            }
            if(!Boolean.getBoolean("yblk_npc.qa8mp")&&ticks>=160||Boolean.getBoolean("yblk_npc.qa8mp")&&PLAYERS.size()>=2&&server.getPlayerCount()==0){check("all real melee goals damage targets",HIT.size()==NPCS.size());if(Boolean.getBoolean("yblk_npc.qa8mp"))check("two physical clients connected together",concurrent>=2);finish(null);}
            if(ticks>3600)throw new AssertionError("Dedicated QA timeout");
        }catch(Throwable failure){finish(failure);}
    }
    private static void check(String name,boolean pass){RESULTS.add((pass?"PASS ":"FAIL ")+name);if(!pass)throw new AssertionError(name);}
    private static void finish(Throwable failure){if(done)return;done=true;try{if(failure!=null){failure.printStackTrace();RESULTS.add("FAIL "+failure);}RESULTS.add(failure==null?"ALL CHECKS PASSED":"CHECKS FAILED");Files.write(server.getServerDirectory().toPath().resolve("bugfix8-server-results.txt"),RESULTS);}catch(Exception e){e.printStackTrace();}NPCS.forEach(Entity::discard);TARGETS.forEach(Entity::discard);server.halt(false);}
}
