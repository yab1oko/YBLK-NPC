package com.ksorgh.yblknpc.client.render;

import com.ksorgh.yblknpc.script.MotionClip;
import com.ksorgh.yblknpc.script.RoutinePlayer;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.util.Mth;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.WeakHashMap;

public final class ActorMotion {
    private ActorMotion() {}
    private record Playback(MotionClip clip, int start) {}
    private record Rest(PartPose head, PartPose body, PartPose right, PartPose left) {
        Rest(PlayerModel<?> m) {
            this(m.head.storePose(), m.body.storePose(), m.rightArm.storePose(), m.leftArm.storePose());
        }
    }
    private static final Map<LivingEntity, Playback> PLAYING = new WeakHashMap<>();
    private static final Map<PlayerModel<?>, Rest> REST = new WeakHashMap<>();
    private static final Map<NpcEntity, Transition> TRANSITIONS = new WeakHashMap<>();
    private static final Map<String, MotionClip> IDLES = new java.util.HashMap<>();
    private static LivingEntity preview;
    private static float[] pose;

    public static void receive(CompoundTag packet) {
        var world = Minecraft.getInstance().level;
        if (world == null || !(world.getEntity(packet.getInt("Actor")) instanceof LivingEntity actor)
                || !packet.hasUUID("ActorUuid") || !actor.getUUID().equals(packet.getUUID("ActorUuid"))) return;
        PLAYING.put(actor, new Playback(MotionClip.read(packet), actor.tickCount));
    }

    public static void preview(LivingEntity actor, float[] angles, Runnable draw) {
        preview = actor;
        pose = angles;
        try {
            draw.run();
        } finally {
            preview = null;
            pose = null;
        }
    }

    // Player models are shared. Vanilla resets limb rotation, but leaves head and torso roll intact.
    public static void reset(PlayerModel<?> model) {
        var rest = REST.remove(model);
        if (rest != null) {
            model.head.loadPose(rest.head);
            model.body.loadPose(rest.body);
            model.rightArm.loadPose(rest.right);
            model.leftArm.loadPose(rest.left);
        }
    }

    static boolean manual(NpcEntity actor, float partial) {
        if (actor == preview) return true;
        var play = PLAYING.get(actor);
        return play != null && actor.tickCount - play.start + partial < play.clip.cycle() * play.clip.repeats;
    }

    /** Hold only the source pose during an interrupted gesture. Use game time,
     * so rendering both the world and the dialog portrait can't advance it twice. */
    private static final class Transition {
        long signal, changed;
        float[] from, last;
        float[] blend(long next, float[] angles, long now, float partial) {
            if (next != signal) {
                signal = next;
                from = last;
                changed = now;
            }
            float t = Mth.clamp((now - changed + partial) / 4F, 0, 1);
            if (from != null && t < 1) {
                if (angles == null) angles = new float[MotionClip.SIZE];
                for (int i = 1; i < angles.length; i++) angles[i] = Mth.lerp(t, from[i], angles[i]);
            } else from = null;
            return last = angles;
        }
    }

    static void automatic(PlayerModel<?> model, NpcEntity actor, float partial, float swing,
                          float speed, boolean allowed) {
        if (!allowed) {
            TRANSITIONS.remove(actor);
            return;
        }
        var config = actor.appearance().routine;
        long signal = actor.automaticMotion();
        int kind = RoutinePlayer.kind(signal);
        long now = actor.level().getGameTime();
        long elapsed = Math.max(0, now - RoutinePlayer.start(signal));
        float[] angles = null;
        if (kind == RoutinePlayer.TALK && config.talking) {
            var talk = config.talk;
            angles = talk.sample(elapsed % talk.cycle() + partial);
        } else if (signal != 0 && speed < .05F && config.idleEnabled()) {
            String id = RoutinePlayer.idleId(signal);
            if (config.idle.contains(id)) angles = IDLES.computeIfAbsent(id, MotionClip::preset).sample(elapsed + partial);
        }
        if (angles != null || TRANSITIONS.containsKey(actor)) {
            var transition = TRANSITIONS.computeIfAbsent(actor, key -> new Transition());
            angles = transition.blend(angles == null ? 0 : signal, angles, now, partial);
            if (angles == null) TRANSITIONS.remove(actor);
        }
        if (angles == null && config.walking && speed > .001F && actor.onGround() && !actor.isSprinting()) {
            // Vanilla accumulates swing from actual horizontal displacement. A
            // stationary actor stops, even if navigation still has a destination.
            MotionClip walk = config.walk;
            float phase = swing * .106F;
            angles = walk.sample((phase - Mth.floor(phase)) * walk.cycle());
            float weight = Mth.clamp(speed / .36F, 0, 1);
            for (int i = 1; i < angles.length; i++) angles[i] *= weight;
            model.rightLeg.xRot *= 1 - weight;
            model.leftLeg.xRot *= 1 - weight;
            model.rightArm.xRot *= 1 - weight;
            model.leftArm.xRot *= 1 - weight;
        }
        if (angles != null) pose(model, angles);
    }

    public static void apply(PlayerModel<?> model, LivingEntity actor, float partial) {
        float[] angles;
        if (actor == preview) angles = pose;
        else {
            var play = PLAYING.get(actor);
            if (play == null) return;
            float age = actor.tickCount - play.start + partial;
            if (age >= play.clip.cycle() * play.clip.repeats || !actor.isAlive()) {
                PLAYING.remove(actor);
                return;
            }
            angles = play.clip.sample(age);
            // Blend out vanilla strides while the scripted gait takes over.
            // Sitting, swimming and active hand poses keep their own animation.
            if (MotionClip.gait(play.clip.name)) {
                if (actor.isPassenger() || actor.isSwimming() || actor.isFallFlying()) return;
                float base = 1 - net.minecraft.util.Mth.clamp(
                        Math.min(age, play.clip.cycle() * play.clip.repeats - age) / 4, 0, 1);
                model.rightLeg.xRot *= base;
                model.leftLeg.xRot *= base;
                if (actor.isUsingItem() || model.attackTime > 0) {
                    angles[7] = angles[10] = 0;
                } else {
                    model.rightArm.xRot *= base;
                    model.leftArm.xRot *= base;
                }
            }
        }
        pose(model, angles);
    }

    private static void pose(PlayerModel<?> model, float[] angles) {
        REST.put(model, new Rest(model));
        // Vanilla model parts are siblings. Move neck and shoulder joints with
        // the torso, pivoting it around the waist instead of leaving a gap there.
        if (angles[4] != 0 || angles[5] != 0 || angles[6] != 0) {
            var turn = new org.joml.Quaternionf().rotationZYX((float) Math.toRadians(angles[6]),
                    (float) Math.toRadians(angles[5]), (float) Math.toRadians(angles[4]));
            var hip = new org.joml.Vector3f(model.body.x, model.body.y + 12, model.body.z);
            for (var joint : new ModelPart[]{model.body, model.head, model.rightArm, model.leftArm}) {
                var point = new org.joml.Vector3f(joint.x, joint.y, joint.z).sub(hip).rotate(turn).add(hip);
                joint.setPos(point.x, point.y, point.z);
            }
        }
        rotate(model.head, angles, 1);
        rotate(model.body, angles, 4);
        rotate(model.rightArm, angles, 7);
        rotate(model.leftArm, angles, 10);
        rotate(model.rightLeg, angles, 13);
        rotate(model.leftLeg, angles, 16);
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }

    private static void rotate(ModelPart part, float[] values, int start) {
        part.xRot += (float) Math.toRadians(values[start]);
        part.yRot += (float) Math.toRadians(values[start + 1]);
        part.zRot += (float) Math.toRadians(values[start + 2]);
    }
}