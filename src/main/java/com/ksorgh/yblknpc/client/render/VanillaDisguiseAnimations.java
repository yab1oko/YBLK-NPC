package com.ksorgh.yblknpc.client.render;

import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/** Client-only adapters over the original vanilla render entities. No duplicate mobs/AI run on the server. */
public final class VanillaDisguiseAnimations {
    private static final Map<String, Field> FIELDS = new HashMap<>();
    private VanillaDisguiseAnimations() { }

    public static void apply(NpcEntity npc, LivingEntity dummy, CompoundTag signal, boolean started, boolean geo) {
        long age = npc.level().getGameTime() - signal.getLong("Start");
        boolean active = !signal.isEmpty() && age >= 0 && age < signal.getInt("Duration") && npc.isAlive();
        int elapsed = (int)Math.max(0, age), start = npc.tickCount - elapsed;
        byte event = signal.getByte("Event");
        boolean sonic = dummy instanceof Warden && (signal.getBoolean("Sonic") || event == 62);
        int strikeAge = elapsed - (sonic ? 0 : signal.getInt("Hit"));
        boolean vanilla = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(dummy.getType()).getNamespace().equals("minecraft");
        if (started && active) {
            if (event != 0 && strikeAge >= 0) dummy.handleEntityEvent(event);
            else if (!vanilla && !geo) dummy.handleEntityEvent((byte)4);
        }
        if (!vanilla) return; // Bugfix 6's original/mapped Gecko controllers retain ownership of their bones.
        if (dummy instanceof Warden warden) {
            if (active) {
                if (sonic) { if(started)warden.sonicBoomAnimationState.start(start); }
                else if (strikeAge >= 0) { warden.roarAnimationState.stop(); if(started||!warden.attackAnimationState.isStarted())warden.attackAnimationState.start(npc.tickCount-strikeAge); }
                else warden.attackAnimationState.stop();
            }
            if (!active || !npc.isAlive()) { warden.attackAnimationState.stop(); warden.sonicBoomAnimationState.stop(); }
        }
        // Tick counters are reconstructed directly from the authoritative timestamp, including late tracking.
        // SRG names below were verified against Forge 47.4.20's resolved official mappings.
        int remaining = active && strikeAge >= 0 ? Math.max(0, 10 - strikeAge) : 0;
        if (dummy instanceof IronGolem) set(IronGolem.class, dummy, "f_28830_", remaining);
        if (dummy instanceof Ravager) set(Ravager.class, dummy, "f_33320_", remaining);
        if (dummy instanceof Hoglin) set(Hoglin.class, dummy, "f_34483_", remaining);
        if (dummy instanceof Zoglin) set(Zoglin.class, dummy, "f_34199_", remaining);
        if (dummy instanceof SpellcasterIllager caster) data(caster, SpellcasterIllager.class, "f_33720_", (byte)(active ? dummy instanceof Evoker ? 2 : 5 : 0));
        if (dummy instanceof Ghast ghast) ghast.setCharging(active);
        if (dummy instanceof Vex vex) vex.setIsCharging(active);
        if (dummy instanceof Blaze blaze) {
            EntityDataAccessor<Byte> key = key(Blaze.class, "f_32216_");
            byte flags = blaze.getEntityData().get(key);
            blaze.getEntityData().set(key, (byte)(active ? flags | 1 : flags & ~1));
        }
        if (dummy instanceof Guardian guardian) {
            LivingEntity target = npc.visualCombatTarget();
            data(guardian, Guardian.class, "f_32807_", active && target != null ? target.getId() : 0);
            set(Guardian.class, guardian, "f_32804_", active ? Math.min(elapsed, guardian.getAttackDuration()) : 0);
        }
        if (dummy instanceof Creeper creeper) creeper.setSwellDir(active ? 1 : -1);
        if (dummy instanceof Slime slime && started && active) slime.targetSquish = -0.5F;
        if (dummy instanceof PolarBear bear) bear.setStanding(active);
        if (dummy instanceof Bee bee) {
            EntityDataAccessor<Byte> key=key(Bee.class,"f_27703_");byte flags=bee.getEntityData().get(key);
            bee.getEntityData().set(key,(byte)(active?flags|2:flags&~2));
            bee.setRemainingPersistentAngerTime(npc.isAggressive()?400:0);
        }
        if (dummy instanceof Wolf wolf) wolf.setRemainingPersistentAngerTime(npc.isAggressive()?400:0);
        if (dummy instanceof Rabbit rabbit && started && active) {
            rabbit.handleEntityEvent((byte)1);set(Rabbit.class,rabbit,"f_29649_",Math.min(elapsed,10));
        }
        if (dummy instanceof Shulker shulker) data(shulker,Shulker.class,"f_33401_",(byte)(active?100:0));
        if (dummy instanceof Goat goat && started && active) goat.handleEntityEvent((byte)58);
        if (dummy instanceof Goat goat && !active) goat.handleEntityEvent((byte)59);
        if (dummy instanceof Frog frog && active) {
            frog.setPose(Pose.USING_TONGUE); frog.tongueAnimationState.start(start);
            if (npc.visualCombatTarget() != null) frog.setTongueTarget(npc.visualCombatTarget());
        } else if (dummy instanceof Frog frog) frog.eraseTongueTarget();
        if (dummy instanceof Pillager pillager) pillager.setChargingCrossbow(active && signal.getBoolean("Ranged"));
        if (dummy instanceof Piglin piglin) piglin.setChargingCrossbow(active && signal.getBoolean("Ranged"));
        if (active && !signal.getBoolean("Ranged") && strikeAge >= 0 && strikeAge < 6 && npc.attackAnim <= 0) {
            dummy.swinging=true; dummy.swingTime=strikeAge;
            dummy.attackAnim=strikeAge/6.0F; dummy.oAttackAnim=Math.max(0,strikeAge-1)/6.0F;
        }
        // Zombies, skeletons, vindicators, piglins/brutes, endermen and other humanoids read the copied swing,
        // arm, equipment, aggression and attackAnim. Spiders have locomotion/leap, but no separate attack clip.
        if (active && signal.getBoolean("Ranged") && dummy.getMainHandItem().getItem() instanceof net.minecraft.world.item.BowItem) {
            if (!dummy.isUsingItem()) dummy.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
        } else if (dummy.isUsingItem()) dummy.stopUsingItem();
    }

    private static Field field(Class<?> type, String srg) { return FIELDS.computeIfAbsent(type.getName()+srg, ignored -> ObfuscationReflectionHelper.findField(type, srg)); }
    private static void set(Class<?> type, Object entity, String srg, Object value) {
        try { field(type, srg).set(entity, value); }
        catch (IllegalAccessException exception) { throw new IllegalStateException("Cannot update vanilla animation " + srg, exception); }
    }
    @SuppressWarnings("unchecked") private static <T> EntityDataAccessor<T> key(Class<?> type, String srg) {
        try { return (EntityDataAccessor<T>)field(type, srg).get(null); }
        catch (IllegalAccessException exception) { throw new IllegalStateException("Cannot resolve vanilla animation " + srg, exception); }
    }
    private static <T> void data(Entity entity, Class<?> type, String srg, T value) { entity.getEntityData().set(key(type,srg),value); }
}
