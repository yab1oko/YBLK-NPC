package com.ksorgh.yblknpc.qa9;

import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** A separate, test-only mod. Drives actual NPC navigation and melee goals in the packaged release. */
@Mod("npcqa9")
@Mod.EventBusSubscriber(modid="npcqa9")
public class PlaybackScene {
    static final String MOD="mebahelcreaturesdwarven:";
    static final List<String> MODELS=List.of("dwarven_centurion","dwarven_sphere","dwarven_spider","dwarven_spider_guardian");
    static final Path SESSION=Path.of(System.getProperty("yblk.qa9.session"));
    static final String CLIENT=System.getProperty("yblk.qa9.id");
    static final int PEERS=Integer.getInteger("yblk.qa9.peers",1);
    private static final List<NpcEntity> npcs=new ArrayList<>();
    private static final List<LivingEntity> targets=new ArrayList<>();
    private static final Set<UUID> positioned=new HashSet<>();
    private static final float[] previous=new float[4];
    private static final int[] hitCount=new int[4];
    private static BlockPos origin;
    private static String phase="setup";
    private static int age,waiting,measurementEnd=-1;
    private static boolean finished;

    static synchronized void line(String file,String text){
        try{Files.writeString(SESSION.resolve(file),text+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    static boolean has(String name){return Files.exists(SESSION.resolve(name));}
    static String role(){return CLIENT.contains("observer")?"observer":"editor";}
    private static void phase(String next){
        phase=next;age=0;
        for(int i=0;i<npcs.size();i++)npcs.get(i).setCustomName(Component.literal("QA9/"+MODELS.get(i)+"/"+phase));
        line("server.txt","phase "+next);
    }
    private static void spawn(ServerPlayer player){
        var level=player.serverLevel();
        origin=player.blockPosition().offset(0,160-player.blockPosition().getY(),0);
        for(BlockPos p:BlockPos.betweenClosed(origin.offset(-10,-1,-8),origin.offset(27,-1,15)))level.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
        for(var old:level.getEntitiesOfClass(NpcEntity.class,new net.minecraft.world.phys.AABB(origin).inflate(45),n->n.getName().getString().startsWith("QA9/")))old.discard();
        for(int i=0;i<MODELS.size();i++){
            NpcEntity npc=ModEntities.NPC.get().create(level);
            npc.moveTo(origin.getX()+i*5+.5,origin.getY(),origin.getZ()+.5,0,0);
            npc.setTransient(true);npc.setInvulnerable(true);npc.spawnData().respawn=false;
            AppearanceData appearance=new AppearanceData();appearance.model=AppearanceData.Model.ENTITY;appearance.entityType=MOD+MODELS.get(i);npc.setAppearance(appearance);
            CombatData combat=npc.combat().copy();combat.enabled=false;combat.retaliate=false;combat.attackHostileMobs=false;combat.attackHostilePlayers=false;combat.attackEnemyNpcs=false;combat.defendAllies=false;combat.retreatHealth=0;npc.setCombat(combat);
            BehaviorData behavior=npc.behavior().copy();behavior.returnHome=false;behavior.lookAtPlayers=false;npc.setBehavior(behavior);
            var target=EntityType.HUSK.create(level);target.moveTo(npc.getX(),npc.getY(),npc.getZ()+13,0,0);target.setNoAi(true);target.setNoGravity(true);target.setPersistenceRequired();
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);target.setHealth(10000);
            level.addFreshEntity(target);level.addFreshEntity(npc);npcs.add(npc);targets.add(target);
        }
        phase("setup");
    }
    private static void walk(){
        for(int i=0;i<npcs.size();i++){
            var npc=npcs.get(i);var b=npc.behavior().copy();b.movement=BehaviorData.Movement.PATH;
            b.pathMode=BehaviorData.PathMode.PING_PONG;b.waypoints.clear();b.waypoints.add(new BehaviorData.Waypoint(origin.offset(i*5,0,11),0));
            b.waypoints.add(new BehaviorData.Waypoint(origin.offset(i*5,0,-3),0));npc.setBehavior(b);
        }
        phase("walk");
    }
    private static void startCombat(){
        for(int i=0;i<npcs.size();i++){
            var npc=npcs.get(i);var target=targets.get(i);npc.setImmovable(true);
            target.moveTo(npc.getX()+1.4,npc.getY(),npc.getZ(),0,0);target.setDeltaMovement(Vec3.ZERO);
            var combat=npc.combat().copy();combat.enabled=true;npc.setCombat(combat);npc.setTarget(target);previous[i]=target.getHealth();
        }
        phase("attack");
    }
    private static void finish(MinecraftServer server){
        for(var target:targets)target.discard();
        finished=true;
        if(server.isDedicatedServer())server.halt(false);
    }
    @SubscribeEvent public static void serverTick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END||finished||Boolean.getBoolean("yblk.qa9.relog"))return;
        var server=event.getServer();
        try{
            if(has("client-failed")){finish(server);return;}
            if(npcs.isEmpty()){
                if(server.getPlayerCount()<PEERS)return;
                spawn(server.getPlayerList().getPlayers().get(0));
            }
            for(var player:server.getPlayerList().getPlayers())if(positioned.add(player.getUUID())){
                player.setGameMode(GameType.CREATIVE);player.teleportTo(origin.getX()+6,origin.getY()+3,origin.getZ()-5);player.getAbilities().flying=true;player.onUpdateAbilities();
            }
            age++;
            if(phase.equals("setup")&&has("ready-editor")&&(PEERS==1||has("ready-observer")))walk();
            else if(phase.equals("walk")&&age>=120){
                for(var npc:npcs){npc.getNavigation().stop();npc.setImmovable(true);}
                phase("idle");
            }else if(phase.equals("idle")&&age>=30)startCombat();
            else if(phase.equals("attack")){
                for(int i=0;i<npcs.size();i++){
                    var npc=npcs.get(i);var target=targets.get(i);npc.setTarget(target);
                    // After a fourth physical hit its live target waits outside melee range. The NPC
                    // keeps its current targeting goal and server signal until the clip naturally ends.
                    double separation=hitCount[i]>=4?18:1.4;
                    target.setPos(npc.getX()+separation,npc.getY(),npc.getZ());target.setDeltaMovement(Vec3.ZERO);
                    if(target.getHealth()<previous[i]){
                        // Sample a fixed four consecutive real hits. Leave time for the last clip to render
                        // on both clients before the editor opens and hides the other three previews.
                        int serial=npc.mobAttackState().getInt("Serial");hitCount[i]++;
                        line("hits.tsv",MODELS.get(i)+"\t"+serial+"\t"+npc.level().getGameTime()+"\t"+(previous[i]-target.getHealth()));
                    }
                    previous[i]=target.getHealth();
                }
                if(Arrays.stream(hitCount).min().orElse(0)>=4&&measurementEnd<0){
                    int longest=npcs.stream().mapToInt(n->n.mobAttackState().getInt("Duration")).max().orElse(40);
                    measurementEnd=age+longest+20;
                }
                if(measurementEnd>=0&&age>=measurementEnd||age>=900){
                    for(var npc:npcs){var c=npc.combat().copy();c.enabled=false;npc.setCombat(c);npc.setTarget(null);}
                    phase("edit");
                }
            }else if(phase.equals("edit")&&has("override-editor")){
                var sphere=npcs.get(1);
                if(!sphere.appearance().animations.overrides.contains(ModelAnimationData.State.ATTACK))return;
                var tag=sphere.saveWithoutId(new net.minecraft.nbt.CompoundTag());var copy=ModEntities.NPC.get().create(sphere.level());copy.load(tag);
                line("server.txt","NBT sphere override "+copy.appearance().animations.mappings);copy.discard();
                var combat=sphere.combat().copy();combat.enabled=true;sphere.setCombat(combat);sphere.setTarget(targets.get(1));phase("override");
            }else if(phase.equals("override")){
                var sphere=npcs.get(1);var target=targets.get(1);sphere.setTarget(target);target.setPos(sphere.getX()+1.4,sphere.getY(),sphere.getZ());
                if(age>=145){phase("complete");}
            }else if(phase.equals("complete")&&has("done-editor")&&(PEERS==1||has("done-observer"))){
                line("server.txt","COMPLETE real participants="+positioned.size()+" hits="+Arrays.toString(hitCount));
                finish(server);
            }
            if(++waiting>3200){line("server.txt","FAIL timeout in "+phase);finish(server);}
        }catch(Throwable t){t.printStackTrace();line("server.txt","FAIL "+t);finish(server);}
    }
}
