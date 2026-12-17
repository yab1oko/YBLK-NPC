package com.ksorgh.yblknpc.client.render;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.UseAnim;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.compat.bettercombat.client.BetterCombatClientBridge;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.NpcGesture;

/**
 * The player model with the NPC's pose, idle animation, gestures, eating and custom part rotations on top of the usual
 * animation. Melee attacks are the vanilla arm swing, or Better Combat's own animations when that mod is installed.
 */
public class NpcPlayerModel extends PlayerModel<NpcEntity> {
    public NpcPlayerModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(NpcEntity npc, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        ActorMotion.reset(this);
        AppearanceData appearance = npc.appearance();
        crouching = appearance.pose == AppearanceData.Pose.SNEAKING || npc.isCrouching();
        float deck=com.ksorgh.yblknpc.role.ShipOrders.deckPose(npc,ageInTicks-npc.tickCount);
        if (deck>=0) {
            riding=false;
            limbSwingAmount=0;
        } else if (appearance.pose == AppearanceData.Pose.SITTING) {
            riding = true;
        }
        super.setupAnim(npc, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        float partial = ageInTicks - npc.tickCount;
        boolean manual = ActorMotion.manual(npc, partial);
        float gestureTime = npc.gestureTime(ageInTicks);
        if (gestureTime >= 0.0F && attackTime <= 0.0F) {
            gesture(npc.gesture(), gestureTime, npc.gestureLength());
        } else if (!manual && !appearance.routine.idleEnabled() && npc.automaticMotion() == 0
                && limbSwingAmount < 0.05F && attackTime <= 0.0F && !npc.isUsingItem()) {
            idle(appearance.idle, ageInTicks);
        }
        if (npc.isUsingItem()) {
            UseAnim use = npc.getUseItem().getUseAnimation();
            if (use == UseAnim.EAT || use == UseAnim.DRINK) {
                eating(npc, ageInTicks, use == UseAnim.DRINK);
            }
        }
        if (appearance.customPose) {
            custom(appearance);
        }
        if (CompatHooks.isLoaded(CompatHooks.BETTER_COMBAT)) {
            BetterCombatClientBridge.applyToModel(npc, this);
        }
        applyAdditionalAnimations(npc, ageInTicks - npc.tickCount);
        // Forge can reapply its passenger pose during setupAnim. On a standing deck,
        // blend from a planted stance even while the ship reserves a seat mid-jump.
        if (deck >= 0 && (!appearance.customPose || deck > 0)) {
            rightLeg.xRot = -.76F * deck;
            leftLeg.xRot = .5F * deck;
            rightLeg.zRot = leftLeg.zRot = 0;
            rightLeg.yRot = .08F;
            leftLeg.yRot = -.08F;
            leftArm.zRot -= .78F * deck;
            rightArm.zRot += .55F * deck;
            body.xRot += .12F * deck;
        }
        boolean free = !manual && gestureTime < 0 && attackTime <= 0 && !npc.isUsingItem()
                && npc.isAlive() && npc.hurtTime == 0 && !npc.isPassenger() && !npc.isSwimming()
                && !npc.isSleeping() && !npc.isFallFlying() && !crouching && !appearance.customPose
                && appearance.pose == AppearanceData.Pose.STANDING && !npc.isAggressive()
                && npc.visualCombatTarget() == null && npc.activityAnimation().isEmpty();
        ActorMotion.automatic(this, npc, partial, limbSwing, limbSwingAmount, free);
        ActorMotion.apply(this, npc, partial);
        hat.copyFrom(head);
        jacket.copyFrom(body);
        leftSleeve.copyFrom(leftArm);
        rightSleeve.copyFrom(rightArm);
        leftPants.copyFrom(leftLeg);
        rightPants.copyFrom(rightLeg);
    }

    protected void applyAdditionalAnimations(NpcEntity npc, float partialTick) {
    }

    /**
     * Eating or drinking: the hand with the food or potion is raised to the mouth (bobbing while chewing, as the item
     * does in first person), the head tilted a little; drinking tips the hand up instead of bobbing.
     */
    private void eating(NpcEntity npc, float ageInTicks, boolean drinking) {
        boolean mainHand = npc.getUsedItemHand() == InteractionHand.MAIN_HAND;
        boolean right = mainHand == (npc.getMainArm() == HumanoidArm.RIGHT);
        ModelPart arm = right ? rightArm : leftArm;
        float side = right ? 1.0F : -1.0F;
        float chew = drinking ? 0.0F : Mth.abs(Mth.cos(ageInTicks / 4.0F * Mth.PI)) * 0.18F;
        arm.xRot = (drinking ? -1.75F : -1.4F) + chew + head.xRot * 0.4F;
        arm.yRot = -0.5F * side + head.yRot * 0.5F;
        arm.zRot = 0.0F;
        head.xRot += drinking ? -0.25F : 0.1F;
    }

    /** A gesture faded in and out over a few ticks, so it starts and ends from whatever pose the NPC has. */
    private void gesture(NpcGesture gesture, float t, int length) {
        float w = Mth.clamp(Math.min(t, length - t) / 5.0F, 0.0F, 1.0F);
        switch (gesture) {
            case TALK -> {
                head.xRot += Mth.sin(t * 0.55F) * 0.07F * w;
                blend(rightArm, w, -0.55F + Mth.sin(t * 0.22F) * 0.25F, -0.25F, 0.05F + Mth.sin(t * 0.17F) * 0.1F);
                blend(leftArm, w, -0.2F + Mth.sin(t * 0.19F + 1.2F) * 0.12F, 0.1F, -0.05F);
            }
            case WAVE -> blend(rightArm, w, -2.8F, 0.0F, 0.15F + Mth.sin(t * 0.6F) * 0.35F);
            case NOD -> head.xRot += Math.abs(Mth.sin(t * 0.45F)) * 0.45F * w;
            case SHAKE_HEAD -> head.yRot += Mth.sin(t * 0.7F) * 0.55F * w;
            case POINT -> {
                blend(rightArm, w, -1.55F, -0.1F, 0.0F);
                head.xRot -= 0.05F * w;
            }
            case BOW -> {
                if (!crouching && !riding) {
                    body.xRot += 0.5F * w;
                    body.y += 3.2F * w;
                    head.y += 4.2F * w;
                    head.xRot += 0.35F * w;
                    rightArm.y += 3.2F * w;
                    leftArm.y += 3.2F * w;
                    rightArm.xRot += 0.4F * w;
                    leftArm.xRot += 0.4F * w;
                    rightLeg.z += 4.0F * w;
                    leftLeg.z += 4.0F * w;
                    rightLeg.y += 0.2F * w;
                    leftLeg.y += 0.2F * w;
                }
            }
            case SHRUG -> {
                blend(rightArm, w, -0.5F, 0.3F, 0.55F);
                blend(leftArm, w, -0.5F, -0.3F, -0.55F);
                head.zRot += 0.12F * w;
            }
            case THINK -> {
                blend(rightArm, w, -1.9F, -0.6F, 0.0F);
                head.xRot += 0.35F * w;
            }
            case CHEER -> {
                blend(rightArm, w, -2.9F + Mth.sin(t * 0.5F) * 0.15F, 0.0F, 0.35F);
                blend(leftArm, w, -2.9F + Mth.sin(t * 0.5F + 1.5F) * 0.15F, 0.0F, -0.35F);
            }
            case ANGRY -> {
                blend(rightArm, w, -2.3F + Mth.sin(t * 1.3F) * 0.25F, 0.0F, 0.1F);
                head.xRot -= 0.1F * w;
            }
            case NONE -> {
            }
        }
    }

    private static void blend(ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }

    private void idle(AppearanceData.IdleAnimation animation, float t) {
        switch (animation) {
            case WAVE -> {
                rightArm.xRot = -2.8F;
                rightArm.yRot = 0.0F;
                rightArm.zRot = 0.15F + Mth.sin(t * 0.35F) * 0.3F;
            }
            case LOOK_AROUND -> {
                head.yRot += Mth.sin(t * 0.03F) * 0.8F;
                head.xRot += Mth.sin(t * 0.021F) * 0.15F;
            }
            case CHEER -> {
                rightArm.xRot = -2.9F + Mth.sin(t * 0.5F) * 0.12F;
                rightArm.zRot = 0.35F;
                leftArm.xRot = -2.9F + Mth.sin(t * 0.5F + 1.5F) * 0.12F;
                leftArm.zRot = -0.35F;
            }
            case DANCE -> {
                float swing = Mth.sin(t * 0.3F);
                rightArm.xRot = -1.5F + swing * 1.2F;
                leftArm.xRot = -1.5F - swing * 1.2F;
                head.zRot = Mth.sin(t * 0.15F) * 0.2F;
                if (!riding) {
                    rightLeg.xRot = swing * 0.3F;
                    leftLeg.xRot = -swing * 0.3F;
                }
            }
            case THINK -> {
                rightArm.xRot = -1.9F;
                rightArm.yRot = -0.6F;
                rightArm.zRot = 0.0F;
                head.xRot = 0.35F;
            }
            case NONE -> {
            }
        }
    }

    /** The head rotation adds to where the NPC looks; arms and legs are set as given. */
    private void custom(AppearanceData appearance) {
        float[] headRotation = appearance.rotations[AppearanceData.Part.HEAD.ordinal()];
        head.xRot += headRotation[0] * Mth.DEG_TO_RAD;
        head.yRot += headRotation[1] * Mth.DEG_TO_RAD;
        head.zRot += headRotation[2] * Mth.DEG_TO_RAD;
        set(rightArm, appearance.rotations[AppearanceData.Part.RIGHT_ARM.ordinal()]);
        set(leftArm, appearance.rotations[AppearanceData.Part.LEFT_ARM.ordinal()]);
        set(rightLeg, appearance.rotations[AppearanceData.Part.RIGHT_LEG.ordinal()]);
        set(leftLeg, appearance.rotations[AppearanceData.Part.LEFT_LEG.ordinal()]);
    }

    private static void set(ModelPart part, float[] rotation) {
        if (rotation[0] != 0 || rotation[1] != 0 || rotation[2] != 0) {
            part.xRot = rotation[0] * Mth.DEG_TO_RAD;
            part.yRot = rotation[1] * Mth.DEG_TO_RAD;
            part.zRot = rotation[2] * Mth.DEG_TO_RAD;
        }
    }
}
