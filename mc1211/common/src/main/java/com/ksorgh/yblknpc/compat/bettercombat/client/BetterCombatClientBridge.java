package com.ksorgh.yblknpc.compat.bettercombat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.api.layered.modifier.AdjustmentModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.core.util.MathHelper;
import dev.kosmx.playerAnim.core.util.Vec3f;
import net.bettercombat.BetterCombatMod;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.bettercombat.client.animation.AttackAnimationSubStack;
import net.bettercombat.client.animation.CustomAnimationPlayer;
import net.bettercombat.client.animation.StateCollectionHelper;
import net.bettercombat.client.animation.modifier.TransmissionSpeedModifier;
import net.bettercombat.logic.AnimatedHand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import org.jetbrains.annotations.NotNull;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.network.AttackAnimationPacket;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Plays Better Combat's own attack animations on NPCs. Better Combat plays them on players through PlayerAnimator,
 * whose hooks only work for players, so this does for an NPC what Better Combat and PlayerAnimator do for a player:
 * the animation is taken from Better Combat's animation registry by the attack's name, put on Better Combat's own
 * attack layer (speed gears for the upswing, mirroring for the offhand, pitch adjustment, fade-in) in a PlayerAnimator
 * animation stack, and the stack's transforms for each body part, the whole body and the held items are applied to
 * the NPC's player model. No animation data of this mod's own is involved. Client only; only loaded with Better Combat.
 */
public final class BetterCombatClientBridge {
    private static final Map<NpcEntity, Animator> ANIMATORS = new WeakHashMap<>();

    private BetterCombatClientBridge() {
    }

    public static void init() {
        AttackAnimationPacket.setClientHandler(BetterCombatClientBridge::onPacket);
        NpcEntity.addClientTicker(BetterCombatClientBridge::tick);
    }

    private static void onPacket(AttackAnimationPacket packet) {
        if (Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(packet.entity()) instanceof NpcEntity npc) {
            ANIMATORS.computeIfAbsent(npc, Animator::new).play(packet.animation(), AnimatedHand.from(packet.offHand(), packet.twoHanded()),
                    packet.length(), packet.upswing());
        }
    }

    /** Every client tick of an NPC, as PlayerAnimator ticks a player's animation stack. */
    public static void tick(NpcEntity npc) {
        Animator animator = ANIMATORS.get(npc);
        if (animator != null) {
            animator.stack.tick();
        }
    }

    /** After the renderer's own rotations: the whole-body part of the animation (PlayerAnimator's body transform). */
    public static void setupRotations(NpcEntity npc, PoseStack poseStack, float partialTick) {
        Animator animator = ANIMATORS.get(npc);
        if (animator == null) {
            return;
        }
        animator.partialTick = partialTick;
        animator.stack.setupAnim(partialTick);
        if (!animator.stack.isActive()) {
            return;
        }
        Vec3f position = animator.transform("body", TransformType.POSITION, Vec3f.ZERO);
        Vec3f rotation = animator.transform("body", TransformType.ROTATION, Vec3f.ZERO);
        if (!Animator.finite(position) || !Animator.finite(rotation)) {
            return;
        }
        poseStack.translate(position.getX(), position.getY() + 0.7F, position.getZ());
        poseStack.mulPose(Axis.ZP.rotation(rotation.getZ()));
        poseStack.mulPose(Axis.YP.rotation(rotation.getY()));
        poseStack.mulPose(Axis.XP.rotation(rotation.getX()));
        poseStack.translate(0.0F, -0.7F, 0.0F);
    }

    /** At the end of the model's setupAnim: the animated parts, as PlayerAnimator sets them on a player's model. */
    public static void applyToModel(NpcEntity npc, PlayerModel<NpcEntity> model) {
        Animator animator = ANIMATORS.get(npc);
        if (animator == null || !animator.stack.isActive()) {
            return;
        }
        animator.updatePart("head", model.head);
        animator.updatePart("leftArm", model.leftArm);
        animator.updatePart("rightArm", model.rightArm);
        animator.updatePart("leftLeg", model.leftLeg);
        animator.updatePart("rightLeg", model.rightLeg);
        animator.updatePart("torso", model.body);
    }

    /** Just before a held item is drawn: the animation's item transform for that hand. */
    public static void applyItemTransform(NpcEntity npc, HumanoidArm arm, PoseStack poseStack) {
        Animator animator = ANIMATORS.get(npc);
        if (animator == null || !animator.stack.isActive()) {
            return;
        }
        String part = arm == HumanoidArm.LEFT ? "leftItem" : "rightItem";
        Vec3f rotation = animator.transform(part, TransformType.ROTATION, Vec3f.ZERO);
        Vec3f position = animator.transform(part, TransformType.POSITION, Vec3f.ZERO).scale(0.0625F);
        poseStack.translate(position.getX(), position.getY(), position.getZ());
        poseStack.mulPose(Axis.ZP.rotation(rotation.getZ()));
        poseStack.mulPose(Axis.YP.rotation(rotation.getY()));
        poseStack.mulPose(Axis.XP.rotation(rotation.getX()));
    }

    /** One NPC's PlayerAnimator stack with Better Combat's attack layer on it. */
    private static final class Animator {
        private final NpcEntity npc;
        private final AnimationStack stack = new AnimationStack();
        private final AttackAnimationSubStack attack;
        private float partialTick;

        Animator(NpcEntity npc) {
            this.npc = npc;
            attack = new AttackAnimationSubStack(pitchAdjustment());
            // The priority Better Combat gives its attack layer on players.
            stack.addAnimLayer(2000, attack.base);
        }

        /** Better Combat's playAttackAnimation for players, with the same speed, mirroring, upswing and fade-in. */
        @SuppressWarnings("unchecked")
        void play(String name, AnimatedHand hand, float length, float upswing) {
            var key=net.minecraft.resources.ResourceLocation.tryParse(name);
            if (key==null || !(PlayerAnimationRegistry.getAnimation(key) instanceof KeyframeAnimation animation)) {
                return;
            }
            KeyframeAnimation.AnimationBuilder copy = animation.mutableCopy();
            if (npc.getPose() == Pose.SWIMMING || npc.getVehicle() != null) {
                // Riding or swimming: the legs keep their own pose, as for players.
                StateCollectionHelper.configure(copy.rightLeg, false, false);
                StateCollectionHelper.configure(copy.leftLeg, false, false);
            }
            copy.torso.fullyEnablePart(true);
            copy.head.pitch.setEnabled(false);
            float speed = animation.endTick / length;
            boolean mirror = hand.isOffHand();
            if (npc.getMainArm() == HumanoidArm.LEFT) {
                mirror = !mirror;
            }
            float upswingMultiplier = BetterCombatMod.config.getUpswingMultiplier();
            float upswingSpeed = speed / upswingMultiplier;
            float downwindSpeed = (float) (speed * Mth.lerp(Math.max(upswingMultiplier - 0.5, 0.0) / 0.5, 1.0F - upswing,
                    upswing / (1.0F - upswing)));
            attack.speed.set(upswingSpeed, List.of(new TransmissionSpeedModifier.Gear(length * upswing, downwindSpeed),
                    new TransmissionSpeedModifier.Gear(length, speed)));
            attack.mirror.setEnabled(mirror);
            // The local player's own first-person Better Combat animation makes PlayerAnimator skip, for the rest of
            // that frame's first-person pass, every layer without a first-person mode, so NPCs drawn in that pass
            // would lose their attack pose for the frame. This layer always counts as a third-person model.
            IAnimation player = new CustomAnimationPlayer(copy.build(), 0) {
                @Override
                public @NotNull FirstPersonMode getFirstPersonMode(float tickDelta) {
                    return FirstPersonMode.THIRD_PERSON_MODEL;
                }
            };
            // Fades in from a running attack (combo chains); a first attack starts from the animation's own first frame.
            attack.base.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(copy.beginTick, Ease.INOUTSINE), player);
        }

        /** Better Combat's third-person adjustment: body, arms and legs follow the head's pitch. */
        private AdjustmentModifier pitchAdjustment() {
            return new AdjustmentModifier(part -> {
                float pitch = (float) Math.toRadians(npc.getXRot());
                float x;
                switch (part) {
                    case "body" -> x = -pitch * 0.75F;
                    case "rightArm", "leftArm" -> x = pitch * 0.25F;
                    case "rightLeg", "leftLeg" -> x = -pitch * 0.75F;
                    default -> {
                        return Optional.empty();
                    }
                }
                return Optional.of(new AdjustmentModifier.PartModifier(new Vec3f(x, 0.0F, 0.0F), Vec3f.ZERO));
            });
        }

        Vec3f transform(String part, TransformType type, Vec3f base) {
            return stack.get3DTransform(part, type, partialTick, base);
        }

        /** PlayerAnimator's update of one model part: position, then rotation (bends are not used by Better Combat). */
        void updatePart(String name, ModelPart part) {
            Vec3f position = transform(name, TransformType.POSITION, new Vec3f(part.x, part.y, part.z));
            // A fade over zero ticks can give NaN, which would make the part (and all that follows it) vanish.
            if (finite(position)) {
                part.x = position.getX();
                part.y = position.getY();
                part.z = position.getZ();
            }
            Vec3f rotation = transform(name, TransformType.ROTATION, new Vec3f(MathHelper.clampToRadian(part.xRot),
                    MathHelper.clampToRadian(part.yRot), MathHelper.clampToRadian(part.zRot)));
            if (finite(rotation)) {
                part.setRotation(rotation.getX(), rotation.getY(), rotation.getZ());
            }
        }

        private static boolean finite(Vec3f v) {
            return Float.isFinite(v.getX()) && Float.isFinite(v.getY()) && Float.isFinite(v.getZ());
        }
    }
}
