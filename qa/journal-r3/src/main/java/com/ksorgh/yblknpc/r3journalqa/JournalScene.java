package com.ksorgh.yblknpc.r3journalqa;

import com.ksorgh.yblknpc.api.journal.*;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.*;
import java.util.*;

@Mod("r3journalqa")
@Mod.EventBusSubscriber(modid = "r3journalqa")
public final class JournalScene {
    static final Path DIR = Path.of(System.getProperty("navqa.session"));
    static final String ENTRY = "r3journalqa:route";
    private static String applied = "";
    private static final List<MobEffect> MIXED =
            List.of(
                    MobEffects.MOVEMENT_SPEED,
                    MobEffects.DAMAGE_BOOST,
                    MobEffects.WEAKNESS,
                    MobEffects.NIGHT_VISION,
                    MobEffects.DAMAGE_RESISTANCE,
                    MobEffects.DIG_SPEED,
                    MobEffects.JUMP,
                    MobEffects.FIRE_RESISTANCE,
                    MobEffects.WATER_BREATHING,
                    MobEffects.LUCK,
                    MobEffects.DIG_SLOWDOWN,
                    MobEffects.MOVEMENT_SLOWDOWN);

    public JournalScene() {
        var tabs =
                net.minecraftforge.registries.DeferredRegister.create(
                        net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, "r3journalqa");
        for (int i = 0; i < 12; i++) {
            final int pageItem = i + 1;
            tabs.register(
                    "page_" + pageItem,
                    () ->
                            net.minecraft.world.item.CreativeModeTab.builder()
                                    .title(Component.literal("QA tab " + pageItem))
                                    .icon(
                                            () ->
                                                    net.minecraft.world.item.Items.BOOK
                                                            .getDefaultInstance())
                                    .displayItems(
                                            (parameters, output) ->
                                                    output.accept(
                                                            net.minecraft.world.item.Items.BOOK))
                                    .build());
        }
        tabs.register(
                net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus());
        var entry =
                new JournalEntry(
                        ENTRY,
                        Component.literal("Journal route"),
                        Component.literal("Meet the route observer."),
                        "",
                        JournalEntry.NO_DEADLINE,
                        null,
                        null,
                        JournalEntry.State.ACTIVE);
        JournalApi.INSTANCE.registerProvider(
                new ResourceLocation("r3journalqa", "entries"), player -> List.of(entry));
    }

    static void write(String name, String value) {
        try {
            Files.writeString(
                    DIR.resolve(name),
                    value + "\n",
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) throws Exception {
        if (e.phase != TickEvent.Phase.END || e.getServer().getPlayerCount() < 1) return;
        var player = e.getServer().getPlayerList().getPlayers().get(0);
        if (!Files.exists(DIR.resolve("request"))) return;
        String request = Files.readString(DIR.resolve("request")).strip();
        if (request.isEmpty() || applied.equals(request)) return;
        String[] split = request.split(" ");
        if (split.length != 3) return;
        int n = Integer.parseInt(split[1]);
        player.setGameMode(split[2].equals("creative") ? GameType.CREATIVE : GameType.SURVIVAL);
        player.removeAllEffects();
        player.setInvulnerable(true);
        player.serverLevel().setDayTime(3000);
        for (int i = 0; i < n; i++)
            player.addEffect(new MobEffectInstance(MIXED.get(i), 24000, 0, false, false, true));
        JournalApi.INSTANCE.refresh(player);
        JournalApi.INSTANCE.track(player, ENTRY);
        applied = request;
        write("effects.txt", request);
    }
}
