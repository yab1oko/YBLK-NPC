package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.client.model.SourceModels;
import com.ksorgh.yblknpc.client.model.ModelAnimationPlayer;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.network.chat.Component;
import com.ksorgh.yblknpc.data.ModelAnimationProfile;
import com.ksorgh.yblknpc.data.ModelAnimationData;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.renderer.GeoRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Observe Gecko's baked queue after drawing; a requested RawAnimation can still be stopped or superseded. */
public final class GeckoAnimationDiagnostics {
    private static final Map<NpcEntity, String> LAST_PLAYED = new WeakHashMap<>();

    private GeckoAnimationDiagnostics() { }

    public static void profile(LivingEntity source, ModelAnimationProfile profile) {
        LogUtils.getLogger().info("[NPC-GEO-SOURCE] type={} class={} geometry={} texture={} animationFile={} names={} controllers={} triggers={} attackMechanisms={}",
                profile.type, source.getClass().getName(), profile.geometry, profile.texture, profile.resource,
                profile.animations, profile.controllers, profile.triggers, profile.attacks);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static List<String> playing(LivingEntity dummy, Object renderer) {
        if (!(dummy instanceof GeoAnimatable animatable) || !(renderer instanceof GeoRenderer geo)) return List.of();
        var manager = animatable.getAnimatableInstanceCache().getManagerForId(geo.getInstanceId(animatable));
        List<String> values = new ArrayList<>();
        for (AnimationController<?> controller : manager.getAnimationControllers().values()) {
            var current = controller.getCurrentAnimation();
            if (current != null && controller.getAnimationState() != AnimationController.State.STOPPED) {
                values.add(controller.getName() + "=" + current.animation().name());
            }
        }
        return List.copyOf(values);
    }

    private record Applied(SourceModels.Source source, String type, String variant, int settings) { }
    private static final Map<NpcEntity, Applied> APPLIED = new WeakHashMap<>();
    private static final Map<NpcEntity, List<String>> ACTIVE = new WeakHashMap<>();

    private static java.util.function.Predicate<NpcEntity> watched = npc -> false;

    public static void watchWhen(java.util.function.Predicate<NpcEntity> predicate) {
        watched = predicate;
    }

    public static void afterRender(NpcEntity npc, LivingEntity dummy, Object renderer, SourceModels.Source source) {
        if (source == null) return;
        var data = npc.appearance();
        Applied prior = APPLIED.get(npc);
        int settings = 31 * (31 * data.animations.mode.hashCode() + data.animations.overrides.hashCode())
                + data.animations.mappings.hashCode();
        boolean changed = prior == null || prior.source() != source || prior.settings() != settings
                || !prior.type().equals(data.entityType) || !prior.variant().equals(data.entityNbt);
        boolean trace = Boolean.getBoolean("yblk_npc.animationDiagnostics") || watched.test(npc);
        if (!changed && !trace) return;
        List<String> active = playing(dummy, renderer);
        ACTIVE.put(npc, active);
        var signal = npc.mobAttackState();
        String change = active + "#" + signal.getInt("Serial");
        boolean playbackChanged = !change.equals(LAST_PLAYED.put(npc, change));
        if (changed) {
            APPLIED.put(npc, new Applied(source, data.entityType, data.entityNbt, settings));
            var profile = resolve(npc, source);
            LogUtils.getLogger().info("[NPC-GEO-APPLIED] npc={} type={} class={} geometry={} texture={} resource={} clips={} controllers={} triggers={} auto/effective={} moving={} attacking={} queue={} lastSignal={}",
                    npc.getId(), data.entityType, dummy.getClass().getName(), source.geometry(), source.texture(), source.animations(),
                    source.model().animations.keySet(), source.controllers(), profile.triggers, mappings(npc, source, profile),
                    moving(npc), attacking(npc, signal), active, signal);
        } else if (playbackChanged) {
            LogUtils.getLogger().debug("[NPC-GEO-PLAYED] npc={} type={} moving={} attacking={} queue={} lastSignal={}",
                    npc.getId(), data.entityType, moving(npc), attacking(npc, signal), active, signal);
        }
    }

    private static ModelAnimationProfile resolve(NpcEntity npc, SourceModels.Source source) {
        var data = npc.appearance();
        if (data.profile.matches(data) && data.profile.resource.equals(source.animations())) return data.profile;
        var captured = GeckoProfileCapture.capture(npc, data, source);
        return captured == null ? data.profile : captured;
    }

    private record Mapping(ModelAnimationData.State state, String auto, String effective) { }

    private static List<Mapping> mappings(NpcEntity npc, SourceModels.Source source, ModelAnimationProfile profile) {
        List<Mapping> rows = new ArrayList<>();
        for (var state : ModelAnimationData.PRIMARY_STATES) {
            String automatic = ModelAnimationPlayer.auto(source.model(), profile, state);
            String effective = ModelAnimationPlayer.effective(npc.appearance().animations, source.model(), profile, state);
            rows.add(new Mapping(state, automatic, effective));
        }
        return rows;
    }

    private static boolean moving(NpcEntity npc) {
        return ModelAnimationPlayer.horizontalSpeed(npc) > .005;
    }

    private static boolean attacking(NpcEntity npc, net.minecraft.nbt.CompoundTag signal) {
        long age = npc.level().getGameTime() - signal.getLong("Start");
        return npc.isAlive() && age >= 0 && age < signal.getInt("Duration");
    }

    public static List<Component> describe(NpcEntity npc, SourceModels.Source source) {
        List<Component> rows = new ArrayList<>();
        rows.add(Lang.gui("geo_debug.entity", npc.appearance().entityType));
        rows.add(Lang.gui("geo_debug.resource", source.animations()));
        var signal = npc.mobAttackState();
        rows.add(Lang.gui("geo_debug.state", yesNo(moving(npc)), yesNo(attacking(npc, signal))));
        var active = ACTIVE.getOrDefault(npc, List.of());
        rows.add(Lang.gui("geo_debug.playing", active.isEmpty() ? "—" : String.join(", ", active)));
        rows.add(Lang.gui("geo_debug.trigger", signal.isEmpty() ? "—" :
                "#" + signal.getInt("Serial") + " " + signal.getString("Controller") + " "
                        + signal.getString("Trigger") + " " + signal.getString("Animation")));
        for (var mapping : mappings(npc, source, resolve(npc, source))) {
            var label = Lang.gui("models.state." + ModelAnimationData.key(mapping.state()));
            rows.add(Lang.gui("geo_debug.mapping", label, value(mapping.auto()), value(mapping.effective())));
        }
        rows.add(Lang.gui("geo_debug.controllers", String.join(", ", source.controllers())));
        rows.add(Lang.gui("geo_debug.clips", String.join(", ", source.model().animations.keySet())));
        return rows;
    }

    private static Component yesNo(boolean value) {
        return Component.translatable(value ? "gui.yes" : "gui.no");
    }

    private static String value(String name) {
        return name.isEmpty() ? "—" : name;
    }
}
