package com.ksorgh.yblknpc.compat.irons;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.data.*;
import io.redspace.ironsspellbooks.api.entity.IMagicEntity;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.registry.*;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import io.redspace.ironsspellbooks.spells.ender.TeleportSpell;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Loaded exclusively with Iron's 1.20.1 3.16.4. Uses its IMagicEntity lifecycle and tracked spell data. */
public final class SpellcastingNpc extends NpcEntity implements IMagicEntity {
    private final MagicData magicData=new MagicData(true);
    private final Map<String,Long> cooldowns=new HashMap<>();
    private SpellData casting;
    private LivingEntity castTarget;
    private boolean singleAttack;
    private int drinkTicks;
    public SpellcastingNpc(EntityType<? extends NpcEntity> type,Level level){super(type,level);magicData.setSyncedData(new SyncedSpellData(this));magicData.setMana((float)magic().maxMana);}
    public static void attributes(AttributeSupplier.Builder builder){for(var entry:ForgeRegistries.ATTRIBUTES.getEntries())if(entry.getKey().location().getNamespace().equals("irons_spellbooks"))builder.add(entry.getValue());}
    @Override public MagicData getMagicData(){return magicData;}
    public void configureMagic(){var power=getAttribute(AttributeRegistry.SPELL_POWER.get());if(power!=null)power.setBaseValue(magic().spellPower);var max=getAttribute(AttributeRegistry.MAX_MANA.get());if(max!=null)max.setBaseValue(magic().maxMana);magicData.setMana(Math.max(0,Math.min((float)magic().maxMana,magicData.getMana())));}
    @Override public void setMagic(MagicConfigData data){super.setMagic(data);configureMagic();if(!magic().enabled)cancelCast();}
    public long cooldown(String id){return cooldowns.getOrDefault(id,0L);}
    public boolean begin(NpcSpellGoal.Plan plan){
        if(isCasting()||cooldown(plan.spell().getSpellId())>level().getGameTime()||magicData.getMana()<plan.spell().getManaCost(plan.level())||!plan.spell().isEnabled())return false;
        if(!NpcSpellGoal.sourceStillValid(this,plan))return false;
        castTarget=plan.target();if(castTarget!=null&&castTarget!=this)aim(castTarget);
        if(!plan.spell().checkPreCastConditions(level(),plan.level(),this,magicData))return false;
        var purpose=NpcSpellGoal.purpose(plan.config());
        if(plan.target()!=null&&(purpose==MagicConfigData.Purpose.HEAL_ALLIES||purpose==MagicConfigData.Purpose.HEAL_SELF||purpose==MagicConfigData.Purpose.DEFENSE)
                &&(plan.spell()==SpellRegistry.HEALING_CIRCLE_SPELL.get()||magicData.getAdditionalCastData() instanceof io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData))magicData.setAdditionalCastData(new io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData(plan.target()));
        singleAttack=false;
        prepareAdditional(plan.spell());
        magicData.setMana(Math.max(0,magicData.getMana()-plan.spell().getManaCost(plan.level())));
        cooldowns.put(plan.spell().getSpellId(),level().getGameTime()+Math.max(1,(long)Math.ceil(plan.spell().getSpellCooldown()*magic().cooldownMultiplier)));
        if(plan.slot()>=0&&magic().source==MagicConfigData.Source.SCROLLS&&magic().consumeScrolls){inventory().getItem(plan.slot()).shrink(1);inventory().setChanged();}
        initiateCastSpell(plan.spell(),plan.level());return true;
    }
    @Override public void initiateCastSpell(AbstractSpell spell,int level){
        if(spell==SpellRegistry.none())return;casting=new SpellData(spell,Math.max(1,Math.min(spell.getMaxLevel(),level)));
        magicData.initiateCast(spell,casting.getLevel(),Math.max(1,spell.getEffectiveCastTime(casting.getLevel(),this)),CastSource.MOB,"mainhand");
        if(!this.level().isClientSide)spell.onServerPreCast(this.level(),casting.getLevel(),this,magicData);
    }
    private void prepareAdditional(AbstractSpell spell){
        if(spell==SpellRegistry.TELEPORT_SPELL.get()||spell==SpellRegistry.FROST_STEP_SPELL.get()||spell==SpellRegistry.BLOOD_STEP_SPELL.get())setTeleportLocationBehindTarget(spell==SpellRegistry.BLOOD_STEP_SPELL.get()?3:10);
        else if(spell==SpellRegistry.BURNING_DASH_SPELL.get())setBurningDashDirectionData();
        else if(spell==SpellRegistry.RAY_OF_SIPHONING_SPELL.get())magicData.setAdditionalCastData(new io.redspace.ironsspellbooks.spells.CastingMobAimingData());
    }
    @Override public void aiStep(){
        super.aiStep();if(magicData==null)return;
        if(level().isClientSide){if(isCasting())magicData.handleCastDuration();return;}
        if(!isAlive()||!magic().enabled||behavior().aiDisabled){cancelCast();return;}
        if(tickCount%20==0){configureMagic();magicData.setMana(Math.min((float)magic().maxMana,magicData.getMana()+(float)magic().regeneration));cooldowns.entrySet().removeIf(e->e.getValue()<=level().getGameTime());}
        if(drinkTicks>0&&--drinkTicks==0)heal(Math.min(10,getMaxHealth()/4));
        if(casting==null||!isCasting())return;
        try{
            var spell=casting.getSpell();int level=casting.getLevel();
            if(castTarget!=null&&(!castTarget.isAlive()||spell.shouldAIStopCasting(level,this,castTarget))){cancelCast();return;}
            if(castTarget!=null&&castTarget!=this)aim(castTarget);magicData.handleCastDuration();
            if(isCasting())spell.onServerCastTick(level(),level,this,magicData);
            if(magicData.getCastDurationRemaining()<=0){if(spell.getCastType()==CastType.LONG||spell.getCastType()==CastType.INSTANT)spell.onCast(level(),level,this,CastSource.MOB,magicData);castComplete();}
            else if(spell.getCastType()==CastType.CONTINUOUS&&(magicData.getCastDurationRemaining()+1)%10==0)spell.onCast(level(),level,this,CastSource.MOB,magicData);
        }catch(RuntimeException exception){com.mojang.logging.LogUtils.getLogger().error("NPC spell failed: {}",casting==null?"none":casting.getSpell().getSpellId(),exception);cancelCast();}
    }
    private void aim(LivingEntity target){getLookControl().setLookAt(target,90,90);Vec3 delta=target.getEyePosition().subtract(getEyePosition());float yaw=(float)(Math.atan2(delta.z,delta.x)*180/Math.PI)-90;float pitch=(float)(-Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z))*180/Math.PI);setYRot(yaw);setYHeadRot(yaw);setYBodyRot(yaw);setXRot(pitch);}
    @Override public void setSyncedSpellData(SyncedSpellData data){
        if(!level().isClientSide)return;boolean before=isCasting();magicData.setSyncedData(data);
        if(data.isCasting()&&(!before||casting==null||!casting.getSpell().getSpellId().equals(data.getCastingSpellId()))){var spell=SpellRegistry.getSpell(data.getCastingSpellId());initiateCastSpell(spell,data.getCastingSpellLevel());spell.onClientPreCast(level(),data.getCastingSpellLevel(),this,net.minecraft.world.InteractionHand.MAIN_HAND,magicData);com.ksorgh.yblknpc.compat.irons.client.NpcSpellAnimations.begin(this,spell,false);}
        else if(!data.isCasting()&&before){if(casting!=null)com.ksorgh.yblknpc.compat.irons.client.NpcSpellAnimations.begin(this,casting.getSpell(),true);casting=null;magicData.resetCastingState();}
    }
    @Override public void startSeenByPlayer(ServerPlayer player){super.startSeenByPlayer(player);io.redspace.ironsspellbooks.setup.PacketDistributor.sendToPlayer(player,new io.redspace.ironsspellbooks.network.casting.SyncEntityDataPacket(magicData.getSyncedData(),this));}
    @Override public boolean isCasting(){return magicData!=null&&magicData.isCasting();}
    @Override public boolean isAlliedTo(Entity other){if(magic().enabled&&other instanceof LivingEntity living&&getServer()!=null)return com.ksorgh.yblknpc.ai.combat.NpcCombatRoles.canHeal(this,living);return super.isAlliedTo(other);}
    @Override public void cancelCast(){complete(true);}
    @Override public void castComplete(){complete(false);}
    private void complete(boolean cancelled){if(magicData==null)return;var previous=casting;casting=null;castTarget=null;if(previous!=null&&!level().isClientSide)previous.getSpell().onServerCastComplete(level(),previous.getLevel(),this,magicData,cancelled);if(magicData.isCasting())magicData.resetCastingState();}
    @Override public void notifyDangerousProjectile(Projectile projectile){ }
    @Override public boolean setTeleportLocationBehindTarget(int distance){var target=castTarget!=null?castTarget:getTarget();if(target!=null)for(int i=0;i<16;i++){Vec3 point=target.position().add(new Vec3(0,0,distance).yRot((float)Math.toRadians(-target.getYRot()+i*45)));var pos=net.minecraft.core.BlockPos.containing(point);if(!level().isLoaded(pos))continue;for(int dy=3;dy>=-3;dy--){var candidate=pos.offset(0,dy,0);var location=Vec3.atBottomCenterOf(candidate);if(level().getBlockState(candidate.below()).isSolidRender(level(),candidate.below())&&level().noCollision(this,getBoundingBox().move(location.subtract(position())))){magicData.setAdditionalCastData(new TeleportSpell.TeleportData(location));return true;}}}magicData.setAdditionalCastData(new TeleportSpell.TeleportData(position()));return false;}
    @Override public void setBurningDashDirectionData(){magicData.setAdditionalCastData(new io.redspace.ironsspellbooks.spells.fire.BurningDashSpell.BurningDashDirectionOverrideCastData());}
    @Override public boolean isDrinkingPotion(){return drinkTicks>0;}
    @Override public boolean getHasUsedSingleAttack(){return singleAttack;}
    @Override public void setHasUsedSingleAttack(boolean value){singleAttack=value;}
    @Override public void startDrinkingPotion(){if(!level().isClientSide)drinkTicks=35;}
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);var state=new CompoundTag();state.putFloat("Mana",magicData.getMana());var cooldown=new CompoundTag();cooldowns.forEach((id,tick)->cooldown.putLong(id,Math.max(0,tick-level().getGameTime())));state.put("Cooldowns",cooldown);tag.getCompound(TAG_NPC).put("MagicState",state);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);configureMagic();var state=magicState();magicData.setMana(NbtUtil.getFloat(state,"Mana",(float)magic().maxMana,0,(float)magic().maxMana));cooldowns.clear();var values=state.getCompound("Cooldowns");for(var id:values.getAllKeys())if(cooldowns.size()<256)cooldowns.put(id,level().getGameTime()+Math.max(0,Math.min(720000,values.getLong(id))));}
}
