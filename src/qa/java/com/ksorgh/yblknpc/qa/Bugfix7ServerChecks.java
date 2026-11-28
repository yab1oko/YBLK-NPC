package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.*;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.nio.file.*;
import java.util.*;

/** Actual Player.attack/health/restart and NPC goal tests, isolated from release code and user worlds. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID)
public final class Bugfix7ServerChecks {
    public static final List<String> TYPES=List.of("warden","iron_golem","ravager","zombie","evoker","hoglin","zoglin","vindicator","pillager","skeleton","piglin","piglin_brute","blaze","ghast","spider","slime","enderman","vex","guardian","creeper","frog","goat","polar_bear","bee","wolf","rabbit","shulker");
    public static final List<NpcEntity> NPCS=new ArrayList<>();
    public static final List<LivingEntity> TARGETS=new ArrayList<>();
    private static final List<String> RESULTS=new ArrayList<>();
    private static MinecraftServer server; private static int ticks; private static boolean done,ready,hit;
    private static final Set<UUID> OBSERVERS=new HashSet<>();private static int maxPlayers;
    private static double arenaX,arenaY,arenaZ;
    private static final Map<Integer,Float> PREVIOUS_HEALTH=new HashMap<>();
    private static final Set<UUID> POSITIONED=new HashSet<>();
    private static final Map<Integer,String> DAMAGE_SOURCES=new HashMap<>();
    @SubscribeEvent public static void damage(net.minecraftforge.event.entity.living.LivingDamageEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa7"))return;int index=TARGETS.indexOf(event.getEntity());
        if(index>=0)DAMAGE_SOURCES.put(index,event.getSource().getMsgId()+" from "+event.getSource().getEntity());
    }
    private static float sonicPrevious=1000; private static boolean sonicHit; private static NpcEntity sonic; private static LivingEntity sonicTarget;
    public static void check(String label,boolean pass){RESULTS.add((pass?"PASS ":"FAIL ")+label);if(!pass)throw new AssertionError(label);}
    @SubscribeEvent public static void started(ServerStartedEvent event){if(Boolean.getBoolean("yblk_npc.qa7")){server=event.getServer();}}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event){
        if(server==null||done||event.phase!=TickEvent.Phase.END)return;
        try{
            ticks++;
            if(ticks==40){
                health(server.overworld());
                if(server.isDedicatedServer()){
                    var level=server.overworld();var pos=level.getSharedSpawnPos();spawn(level,pos.getX(),level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ())+5,pos.getZ());
                }
                ready=true;
            }
            if(ready&&!NPCS.isEmpty())for(var player:server.getPlayerList().getPlayers()){
                if(POSITIONED.add(player.getUUID())){
                    player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);player.teleportTo(server.overworld(),arenaX,arenaY+4,arenaZ-12,0,0);
                    player.getAbilities().flying=true;player.onUpdateAbilities();
                }
            }
            if(ready&&ticks%40==0)for(var player:server.getPlayerList().getPlayers()){
                if(server.isDedicatedServer()&&!player.hasPermissions(2))server.getPlayerList().op(player.getGameProfile());
                com.ksorgh.yblknpc.debug.NpcDebug.sendList(player,false);
            }
            if(ready){for(var player:server.getPlayerList().getPlayers())OBSERVERS.add(player.getUUID());maxPlayers=Math.max(maxPlayers,server.getPlayerCount());}
            if(server.isDedicatedServer()&&Boolean.getBoolean("yblk_npc.qa7server")&&OBSERVERS.size()>=2&&server.getPlayerCount()==0){check("two physical clients observed together",maxPlayers>=2);check("opt-in sonic boom deals damage",sonicHit);finish(true,null,true);}
            for(int i=0;i<NPCS.size();i++){
                var attacker=NPCS.get(i);var victim=TARGETS.get(i);attacker.setNoGravity(true);attacker.setTarget(victim);
                var previous=PREVIOUS_HEALTH.put(i,victim.getHealth());
                if(previous!=null&&victim.getHealth()<previous){var signal=attacker.mobAttackState();boolean correct=!signal.isEmpty()&&attacker.level().getGameTime()-signal.getLong("Start")==signal.getInt("Hit");if(!correct)RESULTS.add("Unexpected damage "+TYPES.get(i)+": "+DAMAGE_SOURCES.get(i)+"; signal="+signal+" age="+(attacker.level().getGameTime()-signal.getLong("Start")));check("melee damage matches signal: "+TYPES.get(i),correct);}
            }
            if(Boolean.getBoolean("yblk_npc.qa7server")&&ticks%100==0&&!NPCS.isEmpty())System.out.println("QA7_STATE tick="+ticks+" npc="+NPCS.get(0).getId()+" pos="+NPCS.get(0).position()+" target="+TARGETS.get(0).position()+" hp="+TARGETS.get(0).getHealth()+" signal="+NPCS.get(0).mobAttackState());
            if(sonic!=null){sonic.setTarget(sonicTarget);if(sonicTarget.getHealth()<sonicPrevious){check("sonic damage frame 34",sonic.level().getGameTime()-sonic.mobAttackState().getLong("Start")==34);check("sonic damage is vanilla 10",Math.abs(sonicPrevious-sonicTarget.getHealth()-10)<.01);sonicHit=true;}sonicPrevious=sonicTarget.getHealth();}
            if(ticks==200&&server.isDedicatedServer()&&!Boolean.getBoolean("yblk_npc.qa7server")){
                check("real melee goals deal damage",TARGETS.stream().allMatch(target->target.getHealth()<target.getMaxHealth()));
                check("opt-in sonic boom deals damage",sonicHit);finish(true,null,true);
            }
            if(ticks>4800)throw new AssertionError("Server QA timeout");
        }catch(Throwable failure){finish(false,failure,true);}
    }

    public static void health(ServerLevel level){
        if(Boolean.getBoolean("yblk_npc.qa7reload")){
            var records=level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(NpcEntity.class),n->n.getTags().contains("qa7_persist"));
            check("health/max survive actual server restart",records.stream().anyMatch(n->Math.abs(n.getMaxHealth()-2000)<.01&&Math.abs(n.getHealth()-1993)<.01));
            return;
        }
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"HP_QA")){
            @Override public float getAttackStrengthScale(float partial){return 1;}
        };
        ItemStack sword=new ItemStack(Items.DIAMOND_SWORD);sword.getOrCreateTag().putBoolean("Unbreakable",true);player.setItemInHand(InteractionHand.MAIN_HAND,sword);
        player.getAttributes().addTransientAttributeModifiers(sword.getAttributeModifiers(EquipmentSlot.MAINHAND));player.setOnGround(true);
        check("diamond sword uses 7 attack damage",Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE)-7)<.001);
        for(int max:new int[]{20,500,1024,2000,100000}){
            var npc=ModEntities.NPC.get().create(level);var stats=new StatsData();stats.maxHealth=max;stats.apply(npc);
            check("server HP and max "+max,npc.getHealth()==max&&npc.getMaxHealth()==max);
            CompoundTag data=npc.saveWithoutId(new CompoundTag());var restored=ModEntities.NPC.get().create(level);restored.load(data);
            check("NBT reload HP "+max,restored.getHealth()==max&&restored.getMaxHealth()==max);restored.discard();
            int hits=0;while(npc.isAlive()&&hits<15000){npc.invulnerableTime=0;player.attack(npc);hits++;}
            check("diamond sword hits scale "+max+" -> "+hits,hits==(int)Math.ceil(max/7.0));npc.discard();
        }
        var wounded=ModEntities.NPC.get().create(level);var stats=new StatsData();stats.maxHealth=2000;stats.apply(wounded);
        wounded.hurt(wounded.damageSources().generic(),7);float remaining=wounded.getHealth();stats.name="renamed";stats.apply(wounded);
        check("unrelated editor save preserves wounded HP",wounded.getHealth()==remaining&&remaining==1993);
        var refill=new StatsData();refill.load(stats.toTag());refill.refillHealth=true;var savedRefill=new StatsData();savedRefill.load(refill.toTag());savedRefill.apply(wounded);check("explicit same max HP entry refills a legacy NPC",wounded.getHealth()==2000);
        stats.maxHealth=100000;stats.apply(wounded);check("max edit refills after updating attribute",wounded.getHealth()==100000);
        stats.maxHealth=20;stats.apply(wounded);check("lower max refills/clamps",wounded.getHealth()==20);
        var protectedNpc=ModEntities.NPC.get().create(level);var armor=new StatsData();armor.armor=20;armor.armorToughness=8;armor.resistances.add(new StatsData.Resistance("minecraft:player_attack",.5F));armor.apply(protectedNpc);
        protectedNpc.hurt(protectedNpc.damageSources().playerAttack(player),10);var trace=protectedNpc.lastDamageReport();check("last damage records actual reduced HP loss",trace.getBoolean("Seen")&&trace.getFloat("Lost")>0&&trace.getFloat("Lost")<5&&Math.abs(trace.getFloat("Lost")-(20-protectedNpc.getHealth()))<.001);
        check("debug source and raw input",trace.getString("Source").equals("minecraft:player_attack")&&trace.getFloat("Incoming")==10);protectedNpc.discard();wounded.discard();
        NpcHealth.ensureCapacity(2_000_000);NpcHealth.ensureCapacity(1024);check("higher external attribute ceiling is preserved",((net.minecraft.world.entity.ai.attributes.RangedAttribute)Attributes.MAX_HEALTH).getMaxValue()>=2_000_000);
        var raised=ModEntities.NPC.get().create(level);raised.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2_000_000);check("raised ceiling still sanitizes correctly after JIT warmup",raised.getMaxHealth()==2_000_000);raised.discard();
        var custom=ModEntities.NPC.get().create(level);var nativeData=new AppearanceData();nativeData.model=AppearanceData.Model.ENTITY;nativeData.entityType="minecraft:warden";nativeData.animations.nativeHitTick=8;custom.setAppearance(nativeData);
        var attack=com.ksorgh.yblknpc.api.MobMovesets.verifiedDefault(custom,20);check("native Warden custom hit tick and recovery",attack.hitTick()==8&&attack.duration()==26&&attack.entityEvent()==4);custom.discard();
        var persistent=ModEntities.NPC.get().create(level);var data=new StatsData();data.maxHealth=2000;data.apply(persistent);persistent.setHealth(1993);persistent.addTag("qa7_persist");persistent.setPersistenceRequired();persistent.setNoAi(true);persistent.setNoGravity(true);var pos=level.getSharedSpawnPos();persistent.moveTo(pos.getX(),level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ())+8,pos.getZ(),0,0);level.addFreshEntity(persistent);
    }

    public static void spawn(ServerLevel level,double x,double y,double z){
        if(!NPCS.isEmpty())return;
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(NpcEntity.class),n->n.getName().getString().startsWith("QA7/")).forEach(Entity::discard);
        for(int dx=-12;dx<=35;dx++)for(int dz=-16;dz<=35;dz++)y=Math.max(y,level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,(int)x+dx,(int)z+dz)+12);
        arenaX=x;arenaY=y;arenaZ=z;
        for(int i=0;i<TYPES.size();i++){
            var npc=ModEntities.NPC.get().create(level);npc.moveTo(x-7.5+(i%6)*3,y,z-6+(i/6)*3,90,0);
            var appearance=new AppearanceData();appearance.model=AppearanceData.Model.ENTITY;appearance.entityType="minecraft:"+TYPES.get(i);appearance.mob.enabled=true;appearance.mob.reach=3;appearance.mob.cooldown=50;appearance.animations.mode=ModelAnimationData.Mode.ORIGINAL;npc.setAppearance(appearance);npc.setNoGravity(true);npc.setInvulnerable(true);npc.setCustomName(Component.literal("QA7/"+TYPES.get(i)));npc.setPersistenceRequired();
            if(i==0){npc.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000);npc.setHealth(2000);}
            var combat=new CombatData();combat.enabled=true;combat.attackHostilePlayers=false;combat.attackHostileMobs=false;combat.attackEnemyNpcs=false;combat.retaliate=false;combat.defendAllies=false;combat.retreatHealth=0;npc.setCombat(combat);
            var target=EntityType.HUSK.create(level);target.moveTo(npc.getX()+1.5,y,npc.getZ(),0,0);target.setNoAi(true);target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000000);target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);target.setHealth(1000000);
            level.addFreshEntity(npc);level.addFreshEntity(target);NPCS.add(npc);TARGETS.add(target);npc.setTarget(target);
        }
        sonic=ModEntities.NPC.get().create(level);sonic.moveTo(x,y,z+28,0,0);var appearance=new AppearanceData();appearance.model=AppearanceData.Model.ENTITY;appearance.entityType="minecraft:warden";appearance.animations.wardenSonicBoom=true;sonic.setAppearance(appearance);sonic.setNoGravity(true);sonic.setInvulnerable(true);sonic.setCustomName(Component.literal("QA7/sonic"));var combat=new CombatData();combat.attackEnemyNpcs=false;combat.attackHostilePlayers=false;combat.attackHostileMobs=false;combat.retaliate=false;combat.defendAllies=false;sonic.setCombat(combat);
        var victim=EntityType.HUSK.create(level);victim.moveTo(x+8,y,z+28,0,0);victim.setNoAi(true);victim.setNoGravity(true);victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);victim.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);victim.setHealth(1000);sonicTarget=victim;sonicPrevious=1000;level.addFreshEntity(sonic);level.addFreshEntity(victim);sonic.setTarget(victim);
    }
    public static void finish(boolean pass,Throwable failure,boolean halt){
        if(done)return;done=true;try{if(failure!=null){failure.printStackTrace();RESULTS.add(failure.toString());}RESULTS.add(pass?"ALL CHECKS PASSED":"CHECKS FAILED");Files.write(Path.of("bugfix7-server-results.txt"),RESULTS);}catch(Exception exception){exception.printStackTrace();}
        NPCS.forEach(Entity::discard);TARGETS.forEach(Entity::discard);if(sonic!=null)sonic.discard();if(sonicTarget!=null)sonicTarget.discard();if(halt)server.halt(false);
    }
}
