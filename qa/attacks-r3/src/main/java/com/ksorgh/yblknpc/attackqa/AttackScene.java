package com.ksorgh.yblknpc.attackqa;

import com.ksorgh.yblknpc.api.MobMovesets;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.*;
import java.util.*;

@Mod("npcattackqa")
@Mod.EventBusSubscriber(modid="npcattackqa")
public final class AttackScene {
    static final List<String> CLIPS=List.of("attack_dual","attack_double","attack3","attack2","attack1","attack");
    static final Path DIR=Path.of(System.getProperty("npcattackqa.dir"));
    private static NpcEntity npc;
    private static Husk target;
    private static int ticks, serial, count, stage, next;
    private static int expected(){return stage==1 ? 7 : stage==2 ? 6 : 2;}
    private static final Set<String> auto=new HashSet<>();
    private static boolean finished;

    static void line(String file,String text) {
        try { Files.writeString(DIR.resolve(file),text+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND); }
        catch(Exception e){throw new RuntimeException(e);}
    }

    private static void spawn(List<ServerPlayer> players) {
        var level=players.get(0).serverLevel();
        var origin=players.get(0).blockPosition().atY(160);
        for (var p:BlockPos.betweenClosed(origin.offset(-5,-1,-5),origin.offset(6,-1,6)))
            level.setBlockAndUpdate(p,Blocks.STONE.defaultBlockState());
        for (var p:players) {p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.teleportTo(origin.getX()+2.5,160,origin.getZ()-4.5);}
        npc=ModEntities.NPC.get().create(level);
        npc.moveTo(origin.getX()+.5,160,origin.getZ()+.5,0,0);npc.setImmovable(true);npc.setInvulnerable(true);
        npc.setCustomName(Component.literal("R3QA/Centurion"));
        npc.setTransient(true);
        var data=new AppearanceData();data.model=AppearanceData.Model.ENTITY;
        data.entityType="mebahelcreaturesdwarven:dwarven_centurion";
        data.animations.attacks.mode=AttackAnimations.Mode.SEQUENTIAL;npc.setAppearance(data);
        var c=npc.combat().copy();c.enabled=false;c.attackHostileMobs=false;c.attackHostilePlayers=false;c.attackEnemyNpcs=false;c.retaliate=false;c.retreatHealth=0;npc.setCombat(c);
        level.addFreshEntity(npc);
        line("npc-id",npc.getUUID().toString());
        target=EntityType.HUSK.create(level);target.moveTo(npc.getX()+1.3,160,npc.getZ(),0,0);
        target.setNoAi(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);target.setPersistenceRequired();level.addFreshEntity(target);
        line("server.tsv","PROFILE\t"+npc.appearance().profile.attacks.stream().map(a->a.animation()+"/"+a.controller()+"/"+a.trigger()).toList());
    }

    private static void configure(int s) {
        stage=s;count=0;
        var data=npc.appearance().copy();var list=data.animations.attacks;
        list.entries.clear();list.mode=AttackAnimations.Mode.SEQUENTIAL;
        if (s>=2) for(String name:CLIPS) list.entries.add(new AttackAnimations.Entry(name));
        if (s==3) {
            list.mode=AttackAnimations.Mode.BY_WEAPON_DISTANCE;
            for (var entry : list.entries) entry.use=AttackAnimations.Use.MELEE;
            list.entries.get(1).use=AttackAnimations.Use.RANGED;list.entries.get(1).minDistance=1;
            list.entries.get(1).maxDistance=3;
        }
        if (s==4) list.mode=AttackAnimations.Mode.RANDOM;
        if (s==5) {
            list.mode=AttackAnimations.Mode.WEIGHTED;
            for (int i=0;i<list.entries.size();i++)list.entries.get(i).weight=i+1;
        }
        npc.setAppearance(data);
        var combat=npc.combat().copy();combat.enabled=(s==1||s==2||s==4||s==5);npc.setCombat(combat);
        if(combat.enabled){target.setPos(npc.getX()+1.3,npc.getY(),npc.getZ());npc.setTarget(target);}
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (finished || event.phase!=TickEvent.Phase.END) return;
        var server=event.getServer();
        try {
            if (Files.exists(DIR.resolve("failed")))throw new AssertionError("Client failed");
            if(npc==null){if(server.getPlayerCount()>=2)spawn(server.getPlayerList().getPlayers());return;}
            if(++ticks>2600)throw new AssertionError("timeout stage="+stage+" count="+count);
            if(stage==0){if(Files.exists(DIR.resolve("ready-editor"))&&Files.exists(DIR.resolve("ready-observer")))configure(1);return;}
            var signal=npc.mobAttackState();
            if(signal.getInt("Serial")!=serial){
                serial=signal.getInt("Serial");String clip=signal.getString("Animation");
                if(!signal.getBoolean("SelectedClip"))throw new AssertionError("No server selection "+signal);
                if(stage==1)auto.add(clip);
                if(stage==2&&!CLIPS.get(count % CLIPS.size()).equals(clip))throw new AssertionError("sequence "+clip+" after "+count);
                if(stage==3&&!CLIPS.get(count==0?1:0).equals(clip))throw new AssertionError("condition "+clip+" after "+count);
                if((stage==4||stage==5)&&!CLIPS.contains(clip))throw new AssertionError("draw outside configured list "+clip);
                line("server.tsv",serial+"\t"+stage+"\t"+clip+"\t"+signal.getString("Controller")+"\t"+signal.getString("Trigger"));
                count++;next=ticks+signal.getInt("Duration")+3;

            }
            if(npc.combat().enabled){boolean finalHit = count >= expected() && npc.level().getGameTime() - signal.getLong("Start") >= signal.getInt("Hit"); target.setPos(npc.getX()+(finalHit ? 16 : 1.3),npc.getY(),npc.getZ());npc.setTarget(target);}
            if(stage==1&&count>=expected()&&ticks>=next){if(!auto.contains("power_attack") || !auto.containsAll(CLIPS))throw new AssertionError("Auto "+auto);configure(2);}
            else if(stage==2&&count>=expected()&&ticks>=next){configure(3);target.setPos(npc.getX()+1.3,npc.getY(),npc.getZ());npc.startRangedModelAnimation(target);}
            else if(stage==3&&count==1&&ticks>=next){target.setPos(npc.getX()+16,npc.getY(),npc.getZ());npc.startRangedModelAnimation(target);next=ticks+40;}
            else if(stage==3&&count==2&&ticks>=next)configure(4);
            else if(stage==4&&count==2&&ticks>=next)configure(5);
            else if(stage==5&&count==2&&ticks>=next){configure(6);line("complete","done");}
            if(stage==6&&Files.exists(DIR.resolve("done-editor"))&&Files.exists(DIR.resolve("done-observer"))){line("server.tsv","PASS");finished=true;server.halt(false);}
        }catch(Throwable t){line("server.tsv","FAIL "+t);line("complete","failed");finished=true;t.printStackTrace();server.halt(false);}
    }
}
