package com.ksorgh.yblknpc.model;

import com.ksorgh.yblknpc.data.RoutineData;
import com.ksorgh.yblknpc.script.MotionClip;
import com.ksorgh.yblknpc.script.RoutinePlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

import java.util.List;

final class RoutineTest {
    private static void check(boolean ok, String scenario) {
        if (!ok) throw new AssertionError(scenario);
    }

    static void run() {
        var config = new RoutineData();
        config.load(new CompoundTag());
        check(!config.walking && config.talking && !config.idleEnabled(), "existing NPC defaults");
        check(config.talk.name.equals("talk") && config.walk.name.equals("walk"), "default clips");
        config.walking = true;
        config.talking = false;
        config.walk = MotionClip.preset("stride");
        config.talk.name = "custom";
        config.talk.keys.get(0)[7] = -52;
        config.enableIdle(true);
        var saved = config.toTag();
        check(!saved.getCompound("Walk").contains("Frames"), "built-in presets remain compact");
        config.load(saved);
        check(config.walking && !config.talking && config.idleEnabled(), "independent switches");
        check(config.talk.keys.get(0)[7] == -52 && config.walk.name.equals("stride"), "custom pose survives");
        var random = RandomSource.create(147);
        String previous = "";
        for (int i = 0; i < 128; i++) {
            String id = config.pick(random, previous);
            check(config.idle.contains(id) && !id.equals(previous), "random idle without repeats");
            long signal = (3456789123L << 8) | (3 + RoutineData.GESTURES.indexOf(id));
            check(RoutinePlayer.start(signal) == 3456789123L && RoutinePlayer.idleId(signal).equals(id), "sync");
            int pause = config.pauseTicks(random);
            check(pause >= 100 && pause <= 240, "default idle pause");
            previous = id;
        }
        config.idle.clear();
        config.idle.addAll(List.of("wave", "wave", "walk", "unknown"));
        config.minPause = 80;
        config.maxPause = -1;
        config.enableIdle(false);
        config.load(config.toTag());
        check(!config.idleEnabled() && config.idle.equals(List.of("wave")), "disabled list preserved and filtered");
        check(config.pick(random, "wave").equals("wave") && config.pauseTicks(random) == 1200, "single choice");
        config.idle.clear();
        config.enableIdle(true);
        check(config.idleEnabled(), "reenable empty pool");
        for (String id : RoutineData.GAITS) {
            var walk = MotionClip.preset(id);
            check(!RoutineData.GESTURES.contains(id), "no walking in place");
            check(walk.sample(5)[13] == -walk.sample(5)[16] && walk.sample(5)[13] < 0, "alternating legs");
            check(Math.abs(walk.sample(19.9F)[13] + walk.sample(20.1F)[13]) < .02F, "cycle continuity");
        }
        System.out.println("Automatic NPC animation checks passed");
    }
}
