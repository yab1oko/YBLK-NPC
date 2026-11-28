package com.ksorgh.yblknpc.ai.combat;

import com.ksorgh.yblknpc.api.MobMovesets.Attack;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.ModelClipNames;
import com.ksorgh.yblknpc.model.ModelDefinition;
import com.ksorgh.yblknpc.model.ModelSharing;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Server-local sequence for this NPC. Animation identifiers and their clock travel in DATA_MOB_ATTACK. */
public final class AttackAnimationSequence {
    private int cursor;
    private long previousTick = Long.MIN_VALUE;

    public void reset() { cursor = 0; previousTick = Long.MIN_VALUE; }

    @Nullable public Attack select(NpcEntity npc, Attack base, boolean ranged, @Nullable Entity target) {
        var appearance = npc.appearance();
        var config = appearance.animations;
        var attacks = config.attacks;
        boolean imported = appearance.model == AppearanceData.Model.IMPORTED;
        boolean geo = appearance.model == AppearanceData.Model.ENTITY && appearance.profile.hasClips(appearance)
                && !appearance.entityType.startsWith("minecraft:");
        if (!imported && !geo) return null;
        var state = ranged ? ModelAnimationData.State.RANGED : ModelAnimationData.State.ATTACK;
        if (attacks.entries.isEmpty() && ("-".equals(config.mappings.get(state)) ||
                ranged && config.overrides.contains(state))) return null;
        var profile = appearance.profile;
        ModelDefinition model = imported ? ModelSharing.serverModel(appearance.importedModel) : null;
        List<AttackAnimations.Entry> options;
        if (!attacks.entries.isEmpty()) {
            options = attacks.entries.stream().filter(e -> geo ? profile.animations.contains(e.clip)
                    : model == null || model.animations.containsKey(e.clip)).toList();
        } else if (geo) {
            options = profile.attacks.stream().map(ModelAnimationProfile.Attack::animation).distinct()
                    .map(AttackAnimations.Entry::new).toList();
        } else {
            var names = model == null ? attacks.importedAuto : model.animations.keySet();
            options = names.stream().filter(n -> ModelClipNames.score(ModelAnimationData.State.ATTACK,n) < ModelClipNames.NO_MATCH)
                    .sorted().map(AttackAnimations.Entry::new).toList();
        }
        long now = npc.level().getGameTime();
        if (attacks.resetTicks > 0 && previousTick != Long.MIN_VALUE && now - previousTick >= attacks.resetTicks) cursor = 0;
        var entry = attacks.choose(options, npc.getRandom(), cursor, ranged, target == null ? 0 : npc.distanceTo(target));
        if (entry == null) return null;
        if (attacks.mode == AttackAnimations.Mode.SEQUENTIAL) cursor = (cursor + 1) % options.size();
        previousTick = now;

        var captured = profile.attacks.stream().filter(a -> a.animation().equals(entry.clip)).findFirst().orElse(null);
        String controller = entry.controller;
        String trigger = "";
        int duration = base.duration(), hit = base.hitTick();
        boolean fixedTiming = config.timedAttacks && config.mode != ModelAnimationData.Mode.ORIGINAL;
        if (captured != null) {
            if (controller.isEmpty()) controller = captured.controller();
            if (controller.equals(captured.controller())) trigger = captured.trigger();
            if (!fixedTiming && !ranged) {
                duration = config.nativeAttackTicks > 0 ? config.nativeAttackTicks : captured.duration();
                hit = config.nativeHitTick >= 0 ? config.nativeHitTick : captured.hit();
            } else if (ranged) duration = captured.duration();
        }
        if (trigger.isEmpty() && geo) {
            for (var registered : profile.triggers) {
                if (!entry.clip.equals(registered.getString("Animation")) ||
                        !controller.isEmpty() && !controller.equals(registered.getString("Controller"))) continue;
                controller = registered.getString("Controller");
                trigger = registered.getString("Trigger");
                break;
            }
        }
        if (model != null && !fixedTiming) {
            var clip = model.animations.get(entry.clip);
            if (clip != null) {
                duration = Math.max(1, Math.min(1200, (int)Math.ceil(clip.seconds()*20)));
                hit = Math.max(0, Math.min(duration - 1, (int)Math.round(clip.hitSeconds()*20)));
            }
        }
        return new Attack(hit, Math.max(hit + 1, duration), base.entityEvent(), controller, trigger, entry.clip);
    }
}
