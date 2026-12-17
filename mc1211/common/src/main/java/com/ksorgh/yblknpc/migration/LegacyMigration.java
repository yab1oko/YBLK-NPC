package com.ksorgh.yblknpc.migration;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.ksorgh.yblknpc.YblkNpc;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Keeps worlds, items and settings made with the mod's earlier id working after the move to {@value YblkNpc#MODID}:
 * <ul>
 * <li>registry entries are remapped (items, blocks, entities) or aliased (block entities, menus, attributes), so old
 * ids in chunks, inventories and saved NBT still resolve;</li>
 * <li>the world's saved data files are renamed before anything reads them;</li>
 * <li>the player data capability and the client and server configs are taken over from the old ids.</li>
 * </ul>
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = YblkNpc.MODID)
public final class LegacyMigration {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The earlier mod id, used only to read old data. Joined from parts so that nothing else can refer to it. */
    public static final String OLD_ID = String.join("", "npc", "studio");

    private LegacyMigration() {
    }

    /** The old key of something that is now {@code modid:path} or {@code modid_name}. */
    public static String oldKey(String newKey) {
        return newKey.replace(YblkNpc.MODID, OLD_ID);
    }

    // ---- files -------------------------------------------------------------------------------------------------

    public static Path gameFolder() { return com.ksorgh.yblknpc.platform.AssetFolders.gameFolder(); }

    // ---- registries --------------------------------------------------------------------------------------------

    /** Add aliases for the old namespace while the registries are writable. */
    public static void onRegister(RegisterEvent event) {
        var registry=event.getRegistry();
        for(ResourceLocation id:registry.keySet()) {
            if(id.getNamespace().equals(YblkNpc.MODID)) registry.addAlias(ResourceLocation.fromNamespaceAndPath(OLD_ID,id.getPath()),id);
        }
    }

    // ---- saved data --------------------------------------------------------------------------------------------

    /** Before any level (and so any saved data) is loaded: {@code data/<old>_x.dat} becomes {@code data/yblk_npc_x.dat}. */
    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        Path data = event.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        if (!Files.isDirectory(data)) {
            return;
        }
        try (Stream<Path> files = Files.list(data)) {
            files.filter(file -> file.getFileName().toString().startsWith(OLD_ID + "_")).forEach(file -> {
                Path target = file.resolveSibling(YblkNpc.MODID + file.getFileName().toString().substring(OLD_ID.length()));
                try {
                    if (!Files.exists(target)) {
                        Files.move(file, target);
                        LOGGER.info("Migrated saved data {} -> {}", file.getFileName(), target.getFileName());
                    }
                } catch (IOException e) {
                    LOGGER.warn("Could not migrate saved data {}", file, e);
                }
            });
        } catch (IOException e) {
            LOGGER.warn("Could not look for old saved data in {}", data, e);
        }
    }

    // ---- player capability -------------------------------------------------------------------------------------

    /**
     * After a player's file was read: data the earlier version kept under its own capability id is loaded into the
     * current one, unless the player already has data saved by this version.
     */
    public static void migratePlayerData(PlayerEvent.LoadFromFile event, String capabilityPath, Consumer<CompoundTag> load) {
        MinecraftServer server = event.getEntity().getServer();
        CompoundTag raw = null;
        if (server != null && server.isSingleplayerOwner(event.getEntity().getGameProfile())) {
            raw = server.getWorldData().getLoadedPlayerTag();
        }
        if (raw == null) {
            // The player's own file; Forge reserves the "dat" suffix in getPlayerFile, so the path is built here.
            raw = read(new File(event.getPlayerDirectory(), event.getPlayerUUID() + ".dat"));
        }
        if (raw == null) {
            return;
        }
        CompoundTag caps = raw.getCompound("ForgeCaps");
        String key=YblkNpc.MODID + ":" + capabilityPath;
        String oldKey = caps.contains(key)?key:OLD_ID + ":" + capabilityPath;
        if (caps.contains(oldKey) && !raw.getCompound("neoforge:attachments").contains(key)) {
            load.accept(caps.getCompound(oldKey));
            LOGGER.info("Migrated player data of {}", event.getEntity().getGameProfile().getName());
        }
    }

    @Nullable
    private static CompoundTag read(File file) {
        if (!file.isFile()) {
            return null;
        }
        try {
            return NbtIo.readCompressed(file.toPath(),net.minecraft.nbt.NbtAccounter.create(128L*1024*1024));
        } catch (IOException e) {
            LOGGER.warn("Could not read {}", file, e);
            return null;
        }
    }

    // ---- configs -----------------------------------------------------------------------------------------------

    /**
     * When one of the mod's configs is loaded and the earlier version's file sits next to it, its values are taken
     * over once and the old file is renamed to {@code .migrated}.
     */
    public static void onConfigLoading(ModConfigEvent.Loading event) {
        ModConfig config = event.getConfig();
        if (!config.getModId().equals(YblkNpc.MODID) || config.getFullPath() == null) {
            return;
        }
        Path current = config.getFullPath();
        Path old = current.resolveSibling(oldKey(current.getFileName().toString()));
        if (old.equals(current) || !Files.isRegularFile(old)) {
            return;
        }
        try (CommentedFileConfig previous = CommentedFileConfig.builder(old).sync().build()) {
            previous.load();
            copy(previous, config.getLoadedConfig().config(), "");
            config.getLoadedConfig().save();
            Files.move(old, old.resolveSibling(old.getFileName() + ".migrated"));
            LOGGER.info("Migrated config {} -> {}", old.getFileName(), current.getFileName());
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not migrate config {}", old, e);
        }
    }

    private static void copy(UnmodifiableConfig from, CommentedConfig to, String prefix) {
        for (Map.Entry<String, Object> entry : from.valueMap().entrySet()) {
            String path = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            if (entry.getValue() instanceof UnmodifiableConfig section) {
                copy(section, to, path);
            } else if (to.contains(path)) {
                to.set(path, entry.getValue());
            }
        }
    }
}
