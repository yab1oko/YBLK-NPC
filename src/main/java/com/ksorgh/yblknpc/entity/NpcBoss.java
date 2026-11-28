package com.ksorgh.yblknpc.entity;

import com.ksorgh.yblknpc.ai.combat.NpcCombatRoles;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.network.NbtTransfer;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Persistent, once-per-life phase transitions; every health mutation and summon happens on the server. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=com.ksorgh.yblknpc.YblkNpc.MODID)
public final class NpcBoss {
    public static final String MUSIC="boss_music",FACTION="yblk_npc:encounter_faction";
    private static boolean encounterAlly(LivingEntity minion,LivingEntity target){
        if(minion.getServer()==null)return false;String faction=minion.getPersistentData().getString(FACTION);if(faction.isBlank())return false;
        var manager=com.ksorgh.yblknpc.faction.FactionManager.get(minion.getServer());
        if(target instanceof ServerPlayer player)return !manager.getOrNeutral(faction).isHostileTo(com.ksorgh.yblknpc.faction.Reputation.tier(player,faction));
        String other=target instanceof NpcEntity npc?npc.factionId():manager.mobFaction(target);return manager.relation(faction,other)==com.ksorgh.yblknpc.faction.Relation.ALLY;
    }
    @net.minecraftforge.eventbus.api.SubscribeEvent public static void target(net.minecraftforge.event.entity.living.LivingChangeTargetEvent event){if(event.getNewTarget()!=null&&encounterAlly(event.getEntity(),event.getNewTarget()))event.setCanceled(true);}
    @net.minecraftforge.eventbus.api.SubscribeEvent public static void damage(net.minecraftforge.event.entity.living.LivingHurtEvent event){if(event.getSource().getEntity() instanceof LivingEntity minion&&encounterAlly(minion,event.getEntity()))event.setCanceled(true);}
    private final NpcEntity npc;
    private final Set<UUID> fired=new HashSet<>();
    private final ServerBossEvent bar=new ServerBossEvent(Component.empty(),net.minecraft.world.BossEvent.BossBarColor.RED,net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
    private CompoundTag baseline=new CompoundTag();
    private String music="";
    private long nextMusic;
    private static final Map<String,Attribute> ATTRIBUTES=Map.of("minecraft:generic.max_health",Attributes.MAX_HEALTH,"minecraft:generic.attack_damage",Attributes.ATTACK_DAMAGE,"minecraft:generic.armor",Attributes.ARMOR,"minecraft:generic.movement_speed",Attributes.MOVEMENT_SPEED);
    public NpcBoss(NpcEntity npc){this.npc=npc;bar.setVisible(false);}
    public void track(ServerPlayer player){bar.addPlayer(player);if(npc.combat().boss.enabled&&!music.isBlank())music(player,false);}
    public void untrack(ServerPlayer player){bar.removePlayer(player);music(player,true);}
    public void close(){for(var player:List.copyOf(bar.getPlayers()))music(player,true);bar.removeAllPlayers();}
    public int phaseCount(){return fired.size();}
    public void edited(String section,CompoundTag before,CompoundTag after){
        if(baseline.isEmpty())return;
        if(section.equals(NpcSections.COMBAT)){
            patch(baseline.getCompound("Combat"),before,after);
            fired.retainAll(npc.combat().boss.phases.stream().map(p->p.id).collect(java.util.stream.Collectors.toSet()));
            if(!before.getCompound("Boss").getString("Music").equals(after.getCompound("Boss").getString("Music"))){for(var player:bar.getPlayers())music(player,true);music=npc.combat().boss.music;nextMusic=0;}
        }else if(section.equals(NpcSections.APPEARANCE)&&!before.getCompound("ModelAnimations").equals(after.getCompound("ModelAnimations")))baseline.put("Animations",after.getCompound("ModelAnimations").copy());
        else if(section.equals(NpcSections.STATS)){var keys=Map.of("minecraft:generic.max_health","MaxHealth","minecraft:generic.attack_damage","AttackDamage","minecraft:generic.armor","Armor","minecraft:generic.movement_speed","MovementSpeed");keys.forEach((id,key)->{if(!Objects.equals(before.get(key),after.get(key)))baseline.getCompound("Attributes").putDouble(id,npc.getAttributeBaseValue(ATTRIBUTES.get(id)));});}
    }
    private static void patch(CompoundTag base,CompoundTag before,CompoundTag after){Set<String> keys=new HashSet<>(before.getAllKeys());keys.addAll(after.getAllKeys());for(var key:keys){Tag old=before.get(key),value=after.get(key);if(Objects.equals(old,value))continue;if(old instanceof CompoundTag a&&value instanceof CompoundTag b&&base.contains(key,Tag.TAG_COMPOUND))patch(base.getCompound(key),a,b);else if(value==null)base.remove(key);else base.put(key,value.copy());}}
    private void capture(){if(!baseline.isEmpty())return;var values=new CompoundTag();ATTRIBUTES.forEach((id,a)->values.putDouble(id,npc.getAttributeBaseValue(a)));baseline.put("Attributes",values);baseline.put("Combat",npc.combat().toTag());baseline.put("Animations",npc.appearance().animations.toTag());}
    public void tick(){
        if(npc.level().isClientSide)return;var data=npc.combat().boss;bar.setVisible(data.enabled&&npc.isAlive());
        if(!data.enabled||!npc.isAlive()){if(!music.isBlank()){for(var player:bar.getPlayers())music(player,true);music="";}return;}
        capture();bar.setName(data.name.isBlank()?npc.getDisplayName():Component.literal(data.name));bar.setColor(data.color);bar.setOverlay(data.style);bar.setProgress(Math.max(0,Math.min(1,npc.getHealth()/npc.getMaxHealth())));
        if(music.isBlank()&&!data.music.isBlank())music=data.music;
        if(!music.isBlank()&&npc.level().getGameTime()>=nextMusic){for(var player:bar.getPlayers())music(player,false);nextMusic=npc.level().getGameTime()+data.musicTicks;}
        double percent=100.0*npc.getHealth()/npc.getMaxHealth();
        for(var phase:data.phases.stream().sorted(Comparator.comparingDouble((BossData.Phase p)->p.threshold).reversed()).toList())if(percent<=phase.threshold&&fired.add(phase.id))apply(phase);
    }
    private void attribute(Attribute attribute,double value){var instance=npc.getAttribute(attribute);if(instance!=null&&Double.isFinite(value))instance.setBaseValue(value);}
    private void apply(BossData.Phase p){
        float ratio=npc.getHealth()/npc.getMaxHealth();if(p.maxHealth>0){double health=Math.min(NpcHealth.limit(),p.maxHealth);NpcHealth.ensureCapacity(health);attribute(Attributes.MAX_HEALTH,health);npc.setHealth(Math.max(.01F,npc.getMaxHealth()*ratio));}
        if(p.attackDamage>=0)attribute(Attributes.ATTACK_DAMAGE,p.attackDamage);if(p.armor>=0)attribute(Attributes.ARMOR,p.armor);if(p.movementSpeed>=0)attribute(Attributes.MOVEMENT_SPEED,p.movementSpeed);
        var combat=npc.combat().copy();if(p.changeRole){combat.role.preset(p.role);combat.style=switch(p.role){case TANK,MELEE->CombatData.Style.MELEE;case RANGED,MAGE,HEALER->CombatData.Style.RANGED;default->CombatData.Style.AUTO;};}if(p.projectilePower>=0)combat.role.projectilePower=p.projectilePower;if(p.attackSpeed>=.2)combat.attackSpeed=(float)p.attackSpeed;npc.setCombat(combat);
        if(!p.animations.isEmpty()||p.attackTicks>=1){var appearance=new AppearanceData();appearance.load(npc.appearance().toTag());p.animations.forEach((state,name)->{appearance.animations.mappings.put(state,name);appearance.animations.overrides.add(state);});if(!p.animations.isEmpty())appearance.animations.mode=ModelAnimationData.Mode.MAPPED;if(p.attackTicks>=1){appearance.animations.attackTicks=p.attackTicks;appearance.animations.hitTick=Math.min(p.attackTicks-1,p.hitTick);appearance.animations.timedAttacks=true;appearance.animations.nativeAttackTicks=p.attackTicks;appearance.animations.nativeHitTick=Math.min(p.attackTicks-1,p.hitTick<0?appearance.animations.discoveredHitTick:p.hitTick);}npc.setAppearance(appearance);}
        if(!p.line.isBlank())NpcSpeech.say(npc,Component.literal(p.line));var sound=ResourceLocation.tryParse(p.sound);if(sound!=null&&ForgeRegistries.SOUND_EVENTS.containsKey(sound))npc.level().playSound(null,npc.blockPosition(),ForgeRegistries.SOUND_EVENTS.getValue(sound),SoundSource.HOSTILE,1,1);
        if(!p.music.isBlank()){music=p.music;nextMusic=0;}
        summon(p);
    }
    private void summon(BossData.Phase p){
        if(!(npc.level() instanceof ServerLevel level)||p.minionCount<=0)return;var id=ResourceLocation.tryParse(p.minion);if(id==null||!ForgeRegistries.ENTITY_TYPES.containsKey(id))return;var type=ForgeRegistries.ENTITY_TYPES.getValue(id);
        for(int i=0;i<p.minionCount;i++){
            for(int attempt=0;attempt<8;attempt++){double angle=(i+attempt*.37)*Math.PI*2/Math.max(1,p.minionCount);var pos=npc.blockPosition().offset((int)Math.round(Math.cos(angle)*(3+attempt/3)),0,(int)Math.round(Math.sin(angle)*(3+attempt/3)));if(!level.isLoaded(pos))continue;var entity=type.create(level);if(!(entity instanceof LivingEntity living))break;living.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,npc.getYRot(),0);if(!level.noCollision(living))continue;
                if(living instanceof Mob mob)mob.finalizeSpawn(level,level.getCurrentDifficultyAt(pos),MobSpawnType.MOB_SUMMONED,null,null);
                living.getPersistentData().putString(FACTION,npc.factionData().faction);
                if(living instanceof NpcEntity minion){var faction=new FactionData();faction.load(npc.factionData().toTag());minion.setFactionData(faction);minion.setTransient(true);minion.spawnData().respawn=false;}
                if(living instanceof Mob mob&&npc.getTarget()!=null)mob.setTarget(npc.getTarget());level.addFreshEntity(living);break;
            }
        }
    }
    private void music(ServerPlayer player,boolean stop){var tag=new CompoundTag();tag.putUUID("Npc",npc.getUUID());tag.putBoolean("Stop",stop);tag.putString("Sound",music);NbtTransfer.sendToPlayer(player,MUSIC,tag);}
    public CompoundTag save(){var tag=new CompoundTag();tag.put("Baseline",baseline.copy());var list=new ListTag();for(var id:fired){var row=new CompoundTag();row.putUUID("Id",id);list.add(row);}tag.put("Fired",list);tag.putString("Music",music);return tag;}
    public void load(CompoundTag tag){baseline=tag.getCompound("Baseline").copy();fired.clear();for(var value:tag.getList("Fired",Tag.TAG_COMPOUND)){var row=(CompoundTag)value;if(row.hasUUID("Id")&&fired.size()<BossData.MAX_PHASES)fired.add(row.getUUID("Id"));}music=NbtUtil.getString(tag,"Music","",128);nextMusic=0;}
    /** Respawns start a fresh encounter, keeping the creator's original stats and phase definitions. */
    public void resetSnapshot(CompoundTag tag){
        restoreBaseline(tag,baseline);
    }
    public static void resetSavedEncounter(CompoundTag tag){restoreBaseline(tag,tag.getCompound(NpcEntity.TAG_NPC).getCompound("BossState").getCompound("Baseline"));}
    private static void restoreBaseline(CompoundTag tag,CompoundTag baseline){
        var data=tag.getCompound(NpcEntity.TAG_NPC);data.remove("BossState");if(baseline.isEmpty())return;
        var attributes=tag.getList("Attributes",Tag.TAG_COMPOUND);var values=baseline.getCompound("Attributes");for(var value:attributes){var row=(CompoundTag)value;String id=row.getString("Name");if(values.contains(id))row.putDouble("Base",values.getDouble(id));}
        data.put("Combat",baseline.getCompound("Combat").copy());data.getCompound("Appearance").put("ModelAnimations",baseline.getCompound("Animations").copy());
    }
}
