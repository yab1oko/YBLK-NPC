package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.editor.EditorSession;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.editor.search.SettingsSearch;
import com.ksorgh.yblknpc.client.gui.screen.QuestEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Command-launched integration runner. Compiled only for -Pqa; absent from the distributable jar. */
@Mod.EventBusSubscriber(modid = YblkNpc.MODID, value = Dist.CLIENT)
public final class Bugfix5ClientChecks {
    private static final List<Integer> IDS = new CopyOnWriteArrayList<>();
    private static final List<NpcEntity> SERVER_NPCS = new CopyOnWriteArrayList<>();
    private static final List<LivingEntity> TARGETS = new CopyOnWriteArrayList<>();
    private static final List<String> RESULTS = new ArrayList<>();
    private static int ticks;
    private static int phase;
    private static int phaseTick;
    private static boolean golemAttackSeen;
    private static boolean geoAttackSeen;
    private static boolean serverDamageSeen;
    private static boolean hurtSeen;
    private static boolean deathSeen;
    private static boolean finished;
    private static NpcEditorScreen editor;
    private static QuestEditorScreen quests;

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        for (int i = 0; i < SERVER_NPCS.size(); i++) {
            NpcEntity npc = SERVER_NPCS.get(i);
            LivingEntity target = TARGETS.get(i);
            if (target.getHealth() < target.getMaxHealth()) serverDamageSeen = true;
            npc.setTarget(target);
            npc.getNavigation().stop();
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if(Boolean.getBoolean("yblk_npc.qaR4Gui")) return;
        if(Boolean.getBoolean("yblk_npc.qaFull")||Boolean.getBoolean("yblk_npc.qaFullClient"))return;
        if (Boolean.getBoolean("yblk_npc.qa6") || Boolean.getBoolean("yblk_npc.qa7") || Boolean.getBoolean("yblk_npc.qa8")) return;
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getSingleplayerServer() == null) return;
        try {
            mc.options.pauseOnLostFocus = false;
            ticks++;
            if (phase == 0 && ticks >= 40) {
                mc.setScreen(null);
                mc.getSingleplayerServer().execute(Bugfix5ClientChecks::spawn);
                phase = 1;
                phaseTick = ticks;
            } else if (phase == 1 && ticks - phaseTick >= 80 && IDS.size() >= 3 && npcs().size() == IDS.size()) {
                check("optional dependency state: " + CompatHooks.isLoaded(CompatHooks.GECKOLIB), true);
                check("mod version 1.0", ModList.get().getModContainerById(YblkNpc.MODID).orElseThrow().getModInfo().getVersion().toString().equals("1.0"));
                mc.setScreen(new Models());
                phase = 2;
                phaseTick = ticks;
            } else if (phase == 2) {
                inspectAnimations();
                if (ticks - phaseTick >= 160) {
                    capture("01-models.png");
                    check("server-authoritative attack damage", serverDamageSeen);
                    check("iron golem native attack event reaches client", golemAttackSeen);
                    if (CompatHooks.isLoaded(CompatHooks.GECKOLIB)) check("original GeckoLib attack controller plays", geoAttackSeen);
                    NpcEntity npc = npcs().get(0);
                    CompoundTag payload = new CompoundTag();
                    payload.putInt("Entity", npc.getId());
                    payload.putUUID("Uuid", npc.getUUID());
                    payload.put("Sections", NpcSections.writeAll(npc));
                    long start = System.nanoTime();
                    editor = new NpcEditorScreen(new EditorSession(payload));
                    mc.setScreen(editor);
                    RESULTS.add("editor index build: " + (System.nanoTime() - start) / 1_000_000 + " ms");
                    check("indexing does not dirty NPC", !editor.session().isDirty());
                    SettingsSearch engine = (SettingsSearch) field(editor, "searchEngine");
                    for (String query : List.of("здоровье", "health", "hp", "crjhjcnm", "скорсти", "movement speed", "scale", "точность")) {
                        long before = System.nanoTime();
                        var found = engine.find(query, 10);
                        check("editor search: " + query, !found.isEmpty());
                        RESULTS.add("search time " + query + ": " + (System.nanoTime() - before) / 1_000_000 + " ms");
                    }
                    UiTextField search = (UiTextField) field(editor, "search");
                    search.requestFocus();
                    for (char c : "crjhjcnm".toCharArray()) editor.charTyped(c, 0);
                    phase = 3;
                    phaseTick = ticks;
                }
            } else if (phase == 3 && ticks - phaseTick >= 30) {
                check("search dropdown opens while typing", editor.ui().hasPopup());
                capture("02-search-layout.png");
                editor.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0);
                editor.keyPressed(GLFW.GLFW_KEY_UP, 0, 0);
                editor.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
                check("keyboard selection closes dropdown", !editor.ui().hasPopup());
                check("navigation does not change settings", !editor.session().isDirty());
                phase = 4;
                phaseTick = ticks;
            } else if (phase == 4 && ticks - phaseTick >= 30) {
                capture("03-search-destination.png");
                quests = new QuestEditorScreen(null, null);
                mc.setScreen(quests);
                Method create = QuestEditorScreen.class.getDeclaredMethod("create");
                create.setAccessible(true);
                create.invoke(quests);
                List<UiElement> widgets = flatten(quests.ui().root());
                long tasks = widgets.stream().filter(widget -> widget instanceof UiButton button
                        && button.label().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents key
                        && key.getKey().startsWith("gui.yblk_npc.quest_editor.wizard.type.") && !key.getKey().endsWith(".description")).count();
                check("wizard has exactly five task buttons", tasks == 5);
                phase = 5;
                phaseTick = ticks;
            } else if (phase == 5 && ticks - phaseTick >= 30) {
                capture("04-quest-wizard.png");
                check("no NPC disguise rendering fallback", npcs().stream().allMatch(npc -> DisguiseRenderer.isUsable(npc.appearance().disguiseType())));
                Object wizard = field(quests, "wizard");
                var quest = (com.ksorgh.yblknpc.quest.Quest) field(wizard, "quest");
                check("wizard creates exactly one objective", quest.objectives.size() == 1);
                mc.getSingleplayerServer().execute(() -> {
                    NpcEntity victim = SERVER_NPCS.get(SERVER_NPCS.size() - 1);
                    victim.setInvulnerable(false);
                    victim.hurt(victim.damageSources().generic(), 1);
                });
                phase = 6;
                phaseTick = ticks;
            } else if (phase == 6) {
                for (NpcEntity npc : npcs()) {
                    var dummy = DisguiseRenderer.dummyFor(npc, npc.appearance().disguiseType(), "");
                    if (npc.hurtTime > 0 && dummy.hurtTime > 0) hurtSeen = true;
                }
                if (hurtSeen) {
                    check("hurt state reaches native disguise offscreen", true);
                    mc.getSingleplayerServer().execute(() -> {
                        NpcEntity victim = SERVER_NPCS.get(SERVER_NPCS.size() - 1);
                        victim.hurt(victim.damageSources().genericKill(), 10000);
                    });
                    phase = 7;
                    phaseTick = ticks;
                } else if (ticks - phaseTick > 40) throw new AssertionError("Hurt state was not copied");
            } else if (phase == 7) {
                for (NpcEntity npc : npcs()) {
                    var dummy = DisguiseRenderer.dummyFor(npc, npc.appearance().disguiseType(), "");
                    if (npc.getHealth() <= 0 && dummy.getHealth() <= 0 && dummy.deathTime > 0) deathSeen = true;
                }
                if (deathSeen) {
                    check("death/health state reaches native disguise offscreen", true);
                    finish(true, null);
                } else if (ticks - phaseTick > 40) throw new AssertionError("Death state was not copied");
            }
            if (ticks > 1800) throw new AssertionError("Integration test timed out in phase " + phase);
        } catch (Throwable failure) {
            finish(false, failure);
        }
    }

    private static void spawn() {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        var level = server.overworld();
        var player = server.getPlayerList().getPlayers().get(0);
        List<String> types = new ArrayList<>(List.of("minecraft:zombie", "minecraft:iron_golem", "minecraft:spider"));
        if (CompatHooks.isLoaded(CompatHooks.GECKOLIB)) types.add("endermanoverhaul:badlands_enderman");
        for (int i = 0; i < types.size(); i++) {
            double x = player.getX() + 5 + i * 4;
            double y = player.getY();
            double z = player.getZ();
            NpcEntity npc = ModEntities.NPC.get().create(level);
            npc.moveTo(x, y, z, 90, 0);
            AppearanceData appearance = new AppearanceData();
            appearance.model = AppearanceData.Model.ENTITY;
            appearance.entityType = types.get(i);
            appearance.scale = 0.8F;
            appearance.animations.mode = ModelAnimationData.Mode.ORIGINAL;
            npc.setAppearance(appearance);
            CombatData combat = new CombatData();
            combat.enabled = true;
            combat.attackHostileMobs = false;
            combat.attackHostilePlayers = false;
            combat.attackEnemyNpcs = false;
            combat.retaliate = false;
            combat.retreatHealth = 0;
            npc.setCombat(combat);
            npc.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
            npc.setInvulnerable(true);
            npc.setPersistenceRequired();
            var target = EntityType.HUSK.create(level);
            target.moveTo(x + 1.6, y, z, 0, 0);
            target.setNoAi(true);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            target.setHealth(1000);
            target.setPersistenceRequired();
            level.addFreshEntity(target);
            level.addFreshEntity(npc);
            TARGETS.add(target);
            SERVER_NPCS.add(npc);
            IDS.add(npc.getId());
            npc.setTarget(target);
        }
    }

    private static List<NpcEntity> npcs() {
        var level = Minecraft.getInstance().level;
        return IDS.stream().map(level::getEntity).filter(NpcEntity.class::isInstance).map(NpcEntity.class::cast).toList();
    }

    private static void inspectAnimations() {
        for (NpcEntity npc : npcs()) {
            var type = npc.appearance().disguiseType();
            var dummy = DisguiseRenderer.dummyFor(npc, type, "");
            if (dummy instanceof IronGolem golem && golem.getAttackAnimationTick() > 0) golemAttackSeen = true;
            if (CompatHooks.isLoaded(CompatHooks.GECKOLIB)
                    && com.ksorgh.yblknpc.compat.geckolib.GeckoDisguiseBridge.isGeo(dummy)) {
                var geo = (software.bernie.geckolib.core.animatable.GeoAnimatable) dummy;
                var controllers = geo.getAnimatableInstanceCache().getManagerForId(dummy.getId()).getAnimationControllers();
                var attack = controllers.get("attack_controller");
                if (attack != null && attack.getCurrentRawAnimation() != null) geoAttackSeen = true;
            }
        }
    }

    private static Object field(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static List<UiElement> flatten(UiContainer root) {
        List<UiElement> result = new ArrayList<>();
        for (UiElement child : root.children()) {
            result.add(child);
            if (child instanceof UiContainer container) result.addAll(flatten(container));
        }
        return result;
    }

    private static void check(String label, boolean pass) {
        RESULTS.add((pass ? "PASS " : "FAIL ") + label);
        if (!pass) throw new AssertionError(label);
    }

    private static void capture(String file) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), message -> { });
    }

    private static void finish(boolean passed, Throwable failure) {
        finished = true;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (failure != null) {
                RESULTS.add("FAIL " + failure);
                failure.printStackTrace();
            }
            RESULTS.add(passed ? "ALL CHECKS PASSED" : "CHECKS FAILED");
            Files.write(Path.of(mc.gameDirectory.toString(), "bugfix5-results.txt"), RESULTS);
        } catch (Exception exception) {
            exception.printStackTrace();
        }
        mc.getSingleplayerServer().execute(() -> {
            SERVER_NPCS.forEach(NpcEntity::discard);
            TARGETS.forEach(LivingEntity::discard);
        });
        mc.stop();
    }

    private static final class Models extends UiScreen {
        Models() { super(Component.literal("YBLK NPC 1.0: native model integration checks"), null); }

        @Override
        protected void build() {
            var models = npcs();
            for (int i = 0; i < models.size(); i++) {
                NpcEntity npc = models.get(i);
                int w = width / models.size();
                int x = i * w;
                ui.root().add(new UiLabel(Component.literal(npc.appearance().entityType))).setBounds(x, 8, w, 20);
                ui.root().add(new UiEntityPreview(() -> npc)).setBounds(x, 35, w, height - 50);
            }
        }
    }
}
