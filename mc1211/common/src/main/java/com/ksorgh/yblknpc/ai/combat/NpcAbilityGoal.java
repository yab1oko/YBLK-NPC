package com.ksorgh.yblknpc.ai.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.ai.NpcMovement;
import com.ksorgh.yblknpc.data.AbilitiesData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.spawn.NpcTemplates;

import java.util.EnumSet;
import java.util.List;

/**
 * Uses the NPC's special abilities while it fights: once a second each ability whose cooldown is over, whose range
 * fits and whose conditions pass gets its chance. Runs alongside the attack goals, taking no movement control.
 */
public class NpcAbilityGoal extends Goal {
    private final NpcEntity npc;
    private long[] nextUse = new long[0];
    private int chargeTicks;
    private float chargeDamage;

    public NpcAbilityGoal(NpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.noneOf(Flag.class));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = npc.getTarget();
        return npc.combat().enabled && target != null && target.isAlive() && !npc.abilities().abilities.isEmpty()
                && !npc.itemUser().isConsuming();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = npc.getTarget();
        if (target == null || !(npc.level() instanceof ServerLevel level)) {
            return;
        }
        if (chargeTicks > 0) {
            chargeTicks--;
            if (npc.distanceTo(target) < (npc.getBbWidth() + target.getBbWidth()) / 2.0F + 1.0F) {
                target.hurt(npc.damageSources().mobAttack(npc), chargeDamage);
                target.knockback(1.2, npc.getX() - target.getX(), npc.getZ() - target.getZ());
                chargeTicks = 0;
            }
        }
        if (npc.tickCount % 20 != 0) {
            return;
        }
        List<AbilitiesData.Ability> abilities = npc.abilities().abilities;
        if (nextUse.length != abilities.size()) {
            nextUse = new long[abilities.size()];
        }
        long now = level.getGameTime();
        double distance = npc.distanceTo(target);
        for (int i = 0; i < abilities.size(); i++) {
            AbilitiesData.Ability ability = abilities.get(i);
            if (now < nextUse[i] || distance < ability.minRange || distance > ability.maxRange
                    || npc.getRandom().nextDouble() * 100.0 >= ability.chance) {
                continue;
            }
            ActionContext context = ActionContext.of(npc, target instanceof ServerPlayer player ? player : null)
                    .with("target", target.getName().getString());
            if (!Conditions.testAll(ability.conditions, context)) {
                continue;
            }
            if (use(level, ability, target, context)) {
                nextUse[i] = now + ability.cooldown * 20L;
                return;
            }
        }
    }

    private boolean use(ServerLevel level, AbilitiesData.Ability ability, LivingEntity target, ActionContext context) {
        Vec3 toTarget = target.position().subtract(npc.position());
        Vec3 flat = new Vec3(toTarget.x, 0.0, toTarget.z);
        double horizontal = flat.length();
        switch (ability.type) {
            case LEAP -> {
                if (!npc.onGround() || horizontal < 0.01) {
                    return false;
                }
                Vec3 push = flat.normalize().scale(Math.min(1.6, 0.25 + horizontal * 0.12));
                npc.setDeltaMovement(push.x, 0.45 + Math.min(0.35, horizontal * 0.03), push.z);
                npc.hasImpulse = true;
                level.playSound(null, npc, SoundEvents.GOAT_LONG_JUMP, SoundSource.HOSTILE, 1.0F, 1.0F);
            }
            case CHARGE -> {
                if (!npc.onGround() || horizontal < 0.01) {
                    return false;
                }
                Vec3 dash = flat.normalize().scale(1.4);
                npc.setDeltaMovement(dash.x, 0.1, dash.z);
                npc.hasImpulse = true;
                chargeTicks = 15;
                chargeDamage = ability.damage;
                level.sendParticles(ParticleTypes.CLOUD, npc.getX(), npc.getY() + 0.2, npc.getZ(), 8, 0.3, 0.1, 0.3, 0.02);
                level.playSound(null, npc, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.6F, 1.4F);
            }
            case SUMMON -> {
                return summon(level, ability, target);
            }
            case AREA_ATTACK -> {
                float radius = ability.radius;
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, npc.getBoundingBox().inflate(radius))) {
                    if (victim != npc && victim.isAlive() && npc.distanceTo(victim) <= radius
                            && (victim == target || NpcTargeting.isEnemy(npc, victim))) {
                        victim.hurt(npc.damageSources().mobAttack(npc), ability.damage);
                        victim.knockback(0.8, npc.getX() - victim.getX(), npc.getZ() - victim.getZ());
                    }
                }
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, npc.getX(), npc.getY() + 1.0, npc.getZ(), (int) (radius * 3), radius / 2, 0.2, radius / 2, 0.0);
                level.sendParticles(ParticleTypes.EXPLOSION, npc.getX(), npc.getY() + 0.5, npc.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, npc, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.7F, 1.3F);
            }
            case TELEPORT -> {
                Vec3 from = npc.position();
                boolean moved;
                if (ability.towards) {
                    moved = NpcMovement.teleportNear(npc, target.position());
                } else {
                    moved = false;
                    for (int attempt = 0; attempt < 16 && !moved; attempt++) {
                        double angle = npc.getRandom().nextDouble() * Math.PI * 2.0;
                        double away = 8.0 + npc.getRandom().nextDouble() * 8.0;
                        moved = npc.randomTeleport(target.getX() + Math.cos(angle) * away, target.getY() + npc.getRandom().nextInt(5) - 2,
                                target.getZ() + Math.sin(angle) * away, true);
                    }
                }
                if (!moved) {
                    return false;
                }
                level.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1.0, from.z, 32, 0.4, 0.8, 0.4, 0.2);
                level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 1.0F);
            }
            case ACTIONS -> Actions.runAll(ability.actions, context);
        }
        return true;
    }

    private boolean summon(ServerLevel level, AbilitiesData.Ability ability, LivingEntity target) {
        NpcTemplates.Template template = ability.template.isEmpty() ? null : NpcTemplates.get(level.getServer()).template(ability.template);
        ResourceLocation id = ResourceLocation.tryParse(ability.entity);
        EntityType<?> type = template == null && id != null ? BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null) : null;
        if (template == null && type == null) {
            return false;
        }
        boolean any = false;
        for (int i = 0; i < ability.count; i++) {
            double angle = Math.PI * 2.0 * i / ability.count;
            BlockPos pos = BlockPos.containing(npc.getX() + Math.cos(angle) * 1.5, npc.getY(), npc.getZ() + Math.sin(angle) * 1.5);
            Entity summoned = template != null
                    ? NpcTemplates.spawn(level, template, Vec3.atBottomCenterOf(pos), Mth.wrapDegrees(npc.getYRot()))
                    : type.spawn(level, pos, MobSpawnType.MOB_SUMMONED);
            if (summoned instanceof Mob mob) {
                mob.setTarget(target);
            }
            if (summoned != null) {
                any = true;
                level.sendParticles(ParticleTypes.POOF, summoned.getX(), summoned.getY() + 0.5, summoned.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            }
        }
        if (any) {
            level.playSound(null, npc, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 0.8F, 1.0F);
        }
        return any;
    }
}
