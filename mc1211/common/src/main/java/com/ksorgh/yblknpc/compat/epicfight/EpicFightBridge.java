package com.ksorgh.yblknpc.compat.epicfight;

import net.neoforged.bus.api.IEventBus;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import yesman.epicfight.api.animation.Animator;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.event.types.registry.EntityPatchRegistryEvent;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.Factions;
import yesman.epicfight.world.capabilities.entitypatch.HumanoidMobPatch;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Epic Fight integration through its public entity patch API: NPCs get a humanoid patch, so Epic Fight animates
 * idle, walking, hits and death, and melee swings play its mob attack animations (which also deal the damage).
 * The NPC keeps its own AI; disguised NPCs and NPCs with Epic Fight turned off are rendered normally.
 * Only loaded when Epic Fight is installed.
 */
public final class EpicFightBridge {
    private static final Map<NpcEntity, Boolean> PLAYED = new WeakHashMap<>();

    private EpicFightBridge() {
    }

    public static void init(IEventBus modBus) {
        yesman.epicfight.api.event.EpicFightEventHooks.Registry.ENTITY_PATCH.registerEvent(EpicFightBridge::onPatchRegistry);
    }

    private static void onPatchRegistry(EntityPatchRegistryEvent event) {
        event.registerEntityPatch(ModEntities.NPC.get(),NpcPatch::new);
        Armatures.registerEntityTypeArmature(ModEntities.NPC.get(), Armatures.BIPED);
    }

    public static boolean hasPatch(NpcEntity npc) {
        return EpicFightCapabilities.getEntityPatch(npc, NpcPatch.class) != null;
    }

    public static void playAttack(NpcEntity npc, int combo, boolean twoHanded) {
        NpcPatch patch = EpicFightCapabilities.getEntityPatch(npc, NpcPatch.class);
        AssetAccessor<? extends StaticAnimation> animation = twoHanded
                ? Animations.BIPED_MOB_GREATSWORD
                : combo % 2 == 0 ? Animations.BIPED_MOB_ONEHAND1 : Animations.BIPED_MOB_ONEHAND2;
        boolean played = patch != null && animation != null && !npc.level().isClientSide;
        if (played) {
            patch.playAnimationSynchronized(animation, 0.0F);
        }
        PLAYED.put(npc, played);
    }

    public static boolean lastAttackPlayed(NpcEntity npc) {
        return PLAYED.getOrDefault(npc, false);
    }

    /** The NPC's Epic Fight patch; keeps the NPC's goals instead of Epic Fight's own mob AI. */
    public static final class NpcPatch extends HumanoidMobPatch<NpcEntity> {
        public NpcPatch(NpcEntity npc) {
            super(npc,Factions.NEUTRAL);
        }

        @Override
        protected void initAnimator(Animator animator) {
            super.initAnimator(animator);
            animator.addLivingAnimation(LivingMotions.IDLE, Animations.BIPED_IDLE);
            animator.addLivingAnimation(LivingMotions.WALK, Animations.BIPED_WALK);
            animator.addLivingAnimation(LivingMotions.CHASE, Animations.BIPED_WALK);
            animator.addLivingAnimation(LivingMotions.FALL, Animations.BIPED_FALL);
            animator.addLivingAnimation(LivingMotions.MOUNT, Animations.BIPED_MOUNT);
            animator.addLivingAnimation(LivingMotions.DEATH, Animations.BIPED_DEATH);
        }

        @Override
        public void updateMotion(boolean considerInaction) {
            super.commonAggressiveMobUpdateMotion(considerInaction);
        }

        @Override
        protected void initAI() {
            // Intentionally empty: Epic Fight's mob AI would replace the NPC's configurable combat goals.
        }

        @Override
        public boolean overrideRender() {
            NpcEntity npc = getOriginal();
            return npc != null && npc.combat().useEpicFight && npc.appearance().model != AppearanceData.Model.ENTITY;
        }
    }
}
