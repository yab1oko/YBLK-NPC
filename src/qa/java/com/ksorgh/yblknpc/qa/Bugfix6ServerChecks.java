package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.*;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

@Mod.EventBusSubscriber(modid=YblkNpc.MODID)
public final class Bugfix6ServerChecks {
    private static MinecraftServer server;private static NpcEntity npc;private static LivingEntity target;private static int ticks;private static final List<String> RESULTS=new ArrayList<>();private static boolean done;
    private static NpcEntity untimed;private static LivingEntity untimedTarget;private static int lastUntimedHit=-1,untimedHits;private static float untimedHealth;private static boolean cooldownValid=true;private static final List<Integer> HIT_TICKS=new ArrayList<>();
    @SubscribeEvent public static void started(ServerStartedEvent event){if(Boolean.getBoolean("yblk_npc.qa6")&&event.getServer().isDedicatedServer())server=event.getServer();}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(server==null||done||event.phase!=TickEvent.Phase.END)return;
        try{
            ticks++;
            if(ticks==1){
                var library=ModelLibrary.scan(ModelLibrary.folder(),ModelLibrary.HARD_LIMIT);check("server parses BB models without client/renderer classes",library.models().containsKey("bb_test"));
                var level=server.overworld();var pos=level.getSharedSpawnPos();double y=level.getHeight(Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ())+12;
                npc=ModEntities.NPC.get().create(level);npc.moveTo(pos.getX()+.5,y,pos.getZ()+.5,0,0);
                AppearanceData data=new AppearanceData();data.model=AppearanceData.Model.IMPORTED;data.importedModel="bb_test";data.mob.enabled=true;data.mob.height=1.5F;data.mob.eyeHeight=1.3F;data.mob.reach=3;data.animations.timedAttacks=true;data.animations.hitTick=4;data.animations.mappings.put(ModelAnimationData.State.ATTACK,"animation.test.attack");npc.setAppearance(data);
                check("imported hitbox and eye height",Math.abs(npc.getBbHeight()-1.5)<.001&&Math.abs(npc.getEyeHeight()-1.3)<.001);
                CombatData combat=new CombatData();combat.enabled=true;combat.attackHostileMobs=false;combat.attackEnemyNpcs=false;combat.attackHostilePlayers=false;combat.retaliate=false;combat.retreatHealth=0;npc.setCombat(combat);
                var victim=EntityType.HUSK.create(level);victim.moveTo(npc.getX()+1.5,y,npc.getZ(),0,0);victim.setNoAi(true);victim.setNoGravity(true);npc.setNoGravity(true);victim.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);victim.setHealth(1000);target=victim;level.addFreshEntity(npc);level.addFreshEntity(target);npc.setTarget(target);
                var copy=ModEntities.NPC.get().create(level);copy.load(npc.saveWithoutId(new net.minecraft.nbt.CompoundTag()));check("imported ID/mapping saved in NPC NBT",copy.appearance().importedModel.equals("bb_test")&&copy.appearance().animations.hitTick==4);copy.discard();
                var flying=ModEntities.NPC.get().create(level);var air=data.copy();air.mob.flying=true;flying.setAppearance(air);check("flying movement control and fall immunity",flying.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation&&flying.isNoGravity()&&!flying.causeFallDamage(20,1,flying.damageSources().fall()));flying.discard();
                var swimming=ModEntities.NPC.get().create(level);var water=data.copy();water.mob.aquatic=true;swimming.setAppearance(water);check("aquatic navigation and breathing",swimming.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation&&swimming.canBreatheUnderwater());swimming.discard();
                check("aquatic goals do not push the mob to the surface",swimming.goals().getAvailableGoals().stream().noneMatch(goal->goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.FloatGoal));
                swimming.setAppearance(new AppearanceData());check("ground navigation and swimming goal restore",swimming.getNavigation() instanceof com.ksorgh.yblknpc.ai.NpcNavigation&&swimming.goals().getAvailableGoals().stream().anyMatch(goal->goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.FloatGoal));
                untimed=ModEntities.NPC.get().create(level);untimed.moveTo(npc.getX()+10,y,npc.getZ(),0,0);var plain=data.copy();plain.animations.timedAttacks=false;plain.mob.cooldown=60;untimed.setAppearance(plain);untimed.setNoGravity(true);untimed.setCombat(combat);untimed.setInvulnerable(true);
                var slowVictim=EntityType.HUSK.create(level);slowVictim.moveTo(untimed.getX()+1.5,y,untimed.getZ(),0,0);slowVictim.setNoAi(true);slowVictim.setNoGravity(true);slowVictim.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);slowVictim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);slowVictim.setHealth(1000);untimedTarget=slowVictim;untimedHealth=1000;level.addFreshEntity(untimed);level.addFreshEntity(slowVictim);
            }
            if(npc!=null)npc.setTarget(target);
            if(untimed!=null){untimed.setTarget(untimedTarget);float health=untimedTarget.getHealth();if(health<untimedHealth){if(lastUntimedHit>=0&&ticks-lastUntimedHit<60)cooldownValid=false;lastUntimedHit=ticks;untimedHits++;HIT_TICKS.add(ticks);}untimedHealth=health;}
            if(ticks==160){check("mapped attacks deal damage on dedicated server",target.getHealth()<target.getMaxHealth());RESULTS.add("Untimed hit ticks: "+HIT_TICKS+"; distance="+untimed.distanceTo(untimedTarget)+"; health="+untimedHealth);check("editable cooldown works without timed animations",untimedHits>=2&&cooldownValid);finish(true,null);}
        }catch(Throwable failure){finish(false,failure);}
    }
    private static void check(String name,boolean pass){RESULTS.add((pass?"PASS ":"FAIL ")+name);if(!pass)throw new AssertionError(name);}
    private static void finish(boolean pass,Throwable failure){done=true;try{if(failure!=null){RESULTS.add(failure.toString());failure.printStackTrace();}RESULTS.add(pass?"ALL CHECKS PASSED":"CHECKS FAILED");Files.write(Path.of("bugfix6-server-results.txt"),RESULTS);}catch(Exception exception){exception.printStackTrace();}if(npc!=null)npc.discard();if(target!=null)target.discard();if(untimed!=null)untimed.discard();if(untimedTarget!=null)untimedTarget.discard();server.halt(false);}
}
