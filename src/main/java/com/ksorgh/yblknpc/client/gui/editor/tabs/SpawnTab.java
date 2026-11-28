package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiEntityPreview;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.SpawnData;
import com.ksorgh.yblknpc.entity.NameVisibility;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.spawn.NpcSpawnerBlockEntity;

import java.util.Arrays;
import java.util.List;

/**
 * "Spawn &amp; Respawn": respawning after death, the corpse it leaves (with a preview of it), despawn rules, the spawn
 * point, natural spawning and spawner links.
 */
public final class SpawnTab extends EditorTab {
    private static final int SPAWNER_SEARCH_CHUNKS = 3;
    private static final int CORPSE_PREVIEW_HEIGHT = 84;
    @Nullable
    private NpcEntity puppet;

    public SpawnTab() {
        super(NpcSections.SPAWN, new ItemStack(Items.SPAWNER));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        SpawnData data = editor.session().get(NpcSections.SPAWN);
        UiForm form = form(editor, content, x, y, width);
        Runnable changedShape = () -> {
            editor.markDirty(NpcSections.SPAWN);
            editor.rebuildTab();
        };

        form.section("respawn");
        form.toggle("respawn", () -> data.respawn, value -> {
            data.respawn = value;
            changedShape.run();
        });
        if (data.respawn) {
            form.integer("respawn_delay", 1, 86400, () -> data.respawnDelay, value -> data.respawnDelay = value);
            form.choice("respawn_at", SpawnData.RespawnAt.class, () -> data.respawnAt, value -> data.respawnAt = value);
            form.integer("respawn_limit", 0, 10000, () -> data.respawnLimit, value -> data.respawnLimit = value);
            form.hint(form.label("respawn.hint"));
        }

        form.section("corpse");
        form.toggle("corpse", () -> data.corpse, value -> {
            data.corpse = value;
            changedShape.run();
        });
        if (data.corpse) {
            form.full(new UiEntityPreview(() -> corpsePuppet(editor)).lying().view(-60.0F, 25.0F).caption(form.label("corpse.preview")),
                    CORPSE_PREVIEW_HEIGHT);
            form.integer("corpse_despawn", 0, 86400, () -> data.corpseDespawn, value -> data.corpseDespawn = value);
            form.choice("corpse_leftovers", SpawnData.CorpseLeftovers.class, () -> data.corpseLeftovers,
                    value -> data.corpseLeftovers = value);
            form.choice("corpse_access", SpawnData.CorpseAccess.class, () -> data.corpseAccess, value -> data.corpseAccess = value);
            form.choice("corpse_items", SpawnData.CorpseItems.class, () -> data.corpseItems, value -> data.corpseItems = value);
            form.toggle("corpse_remove_empty", () -> data.corpseRemoveEmpty, value -> data.corpseRemoveEmpty = value);
            form.hint(form.label("corpse.hint"));
        }

        form.section("spawn_point");
        form.row("spawn_point_position", new UiLabel(() -> data.spawnPoint != null ? position(data.spawnPoint)
                : form.label("spawn_point.home")), 16);
        UiRow pointButtons = new UiRow();
        pointButtons.add(new UiButton(form.label("spawn_point.npc"), () -> {
            NpcEntity live = editor.session().entity();
            if (live != null) {
                data.spawnPoint = live.blockPosition();
                data.spawnYaw = live.getYRot();
                changedShape.run();
            }
        })).tooltip(form.label("spawn_point.npc"), form.tooltip("spawn_point.npc"));
        pointButtons.add(new UiButton(form.label("spawn_point.player"), () -> {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                data.spawnPoint = player.blockPosition();
                data.spawnYaw = player.getYRot();
                changedShape.run();
            }
        })).tooltip(form.label("spawn_point.player"), form.tooltip("spawn_point.player"));
        pointButtons.add(new UiButton(form.label("spawn_point.clear"), () -> {
            data.spawnPoint = null;
            changedShape.run();
        }).style(UiButton.Style.GHOST)).setEnabled(data.spawnPoint != null);
        form.row("set_spawn_point", pointButtons);
        if (data.spawnPoint != null) {
            form.integer("spawn_x", -30_000_000, 30_000_000, () -> data.spawnPoint.getX(),
                    value -> data.spawnPoint = new BlockPos(value, data.spawnPoint.getY(), data.spawnPoint.getZ()));
            form.integer("spawn_y", -2048, 2048, () -> data.spawnPoint.getY(),
                    value -> data.spawnPoint = new BlockPos(data.spawnPoint.getX(), value, data.spawnPoint.getZ()));
            form.integer("spawn_z", -30_000_000, 30_000_000, () -> data.spawnPoint.getZ(),
                    value -> data.spawnPoint = new BlockPos(data.spawnPoint.getX(), data.spawnPoint.getY(), value));
        }

        form.section("despawn");
        form.choice("despawn", SpawnData.Despawn.class, () -> data.despawn, value -> {
            data.despawn = value;
            changedShape.run();
        });
        switch (data.despawn) {
            case NO_PLAYERS -> form.integer("despawn_range", 8, 512, () -> data.despawnRange, value -> data.despawnRange = value);
            case LIFETIME -> form.integer("lifetime", 5, 864000, () -> data.lifetime, value -> data.lifetime = value);
            case DAY, NIGHT -> form.hint(form.label(data.respawn ? "despawn.time_returns" : "despawn.time_gone"));
            case NEVER -> {
            }
        }

        form.section("natural");
        form.toggle("natural", () -> data.natural, value -> {
            data.natural = value;
            changedShape.run();
        });
        if (data.natural) {
            form.text("biomes", () -> String.join(", ", data.biomes), value -> split(value, data.biomes)).maxLength(1024)
                    .placeholder(form.label("anywhere"));
            form.text("dimensions", () -> String.join(", ", data.dimensions), value -> split(value, data.dimensions)).maxLength(512)
                    .placeholder(form.label("anywhere"));
            form.hint(form.label("lists.hint"));
            form.choice("time", SpawnData.Time.class, () -> data.time, value -> data.time = value);
            form.integer("min_light", 0, 15, () -> data.minLight, value -> data.minLight = value);
            form.integer("max_light", 0, 15, () -> data.maxLight, value -> data.maxLight = value);
            form.integer("max_count", 1, 64, () -> data.maxCount, value -> data.maxCount = value);
            form.number("chance", 0, 100, 1, () -> data.chance, value -> data.chance = value);
            form.integer("min_distance", 0, 128, () -> data.minDistance, value -> data.minDistance = value);
            form.integer("max_distance", 1, 128, () -> data.maxDistance, value -> data.maxDistance = value);
            form.hint(form.label("natural.hint"));
        }

        form.section("spawner");
        form.row("spawner_position", new UiLabel(() -> data.spawner != null ? position(data.spawner) : form.label("spawner.none")), 16);
        UiRow spawnerButtons = new UiRow();
        spawnerButtons.add(new UiButton(form.label("spawner.nearest"), () -> {
            NpcEntity live = editor.session().entity();
            BlockPos found = live != null ? nearestSpawner(live.level(), live.blockPosition()) : null;
            if (found == null) {
                editor.ui().toast(form.label("spawner.not_found"), Theme.WARNING);
                return;
            }
            data.spawner = found;
            changedShape.run();
        })).tooltip(form.label("spawner.nearest"), form.tooltip("spawner.nearest"));
        spawnerButtons.add(new UiButton(form.label("spawner.unlink"), () -> {
            data.spawner = null;
            changedShape.run();
        }).style(UiButton.Style.GHOST)).setEnabled(data.spawner != null);
        form.row("link_spawner", spawnerButtons);
        form.hint(form.label("spawner.hint"));
    }

    /** A client-only NPC with the look being edited, lying like its corpse will. */
    @Nullable
    private LivingEntity corpsePuppet(NpcEditorScreen editor) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        if (puppet == null || puppet.level() != level) {
            puppet = ModEntities.NPC.get().create(level);
            if (puppet == null) {
                return null;
            }
            puppet.setNameVisibility(NameVisibility.NEVER);
        }
        AppearanceData edited = editor.session().get(NpcSections.APPEARANCE);
        NpcEntity live = editor.session().entity();
        AppearanceData lying = (edited != null ? edited : live != null ? live.appearance() : new AppearanceData()).copy();
        lying.pose = AppearanceData.Pose.LYING;
        lying.customPose = false;
        if (!lying.toTag().equals(puppet.appearance().toTag())) {
            puppet.setAppearance(lying);
        }
        return puppet;
    }

    private static Component position(BlockPos pos) {
        return Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
    }

    private static void split(String value, List<String> target) {
        target.clear();
        Arrays.stream(value.split(",")).map(String::trim).filter(entry -> !entry.isEmpty()).forEach(target::add);
    }

    /** The closest NPC spawner block in the loaded chunks around a position. */
    @Nullable
    private static BlockPos nearestSpawner(Level level, BlockPos around) {
        ChunkPos center = new ChunkPos(around);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -SPAWNER_SEARCH_CHUNKS; dx <= SPAWNER_SEARCH_CHUNKS; dx++) {
            for (int dz = -SPAWNER_SEARCH_CHUNKS; dz <= SPAWNER_SEARCH_CHUNKS; dz++) {
                if (!level.hasChunk(center.x + dx, center.z + dz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(center.x + dx, center.z + dz);
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof NpcSpawnerBlockEntity) {
                        double distance = blockEntity.getBlockPos().distSqr(around);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = blockEntity.getBlockPos();
                        }
                    }
                }
            }
        }
        return best;
    }
}
