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
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegisterEvent;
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
@Mod.EventBusSubscriber(modid = YblkNpc.MODID)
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

    private static boolean folderChecked;

    /**
     * The mod's folder in the game directory (skins, sounds, images and the like). The earlier version's folder is
     * renamed to it the first time it is asked for, if there is no new folder yet.
     */
    public static synchronized Path gameFolder() {
        Path folder = FMLPaths.GAMEDIR.get().resolve(YblkNpc.MODID);
        if (!folderChecked) {
            folderChecked = true;
            Path old = FMLPaths.GAMEDIR.get().resolve(OLD_ID);
            if (Files.isDirectory(old) && !Files.exists(folder)) {
                try {
                    Files.move(old, folder);
                    LOGGER.info("Moved {} to {}", old, folder);
                } catch (IOException e) {
                    LOGGER.warn("Could not move {} to {}", old, folder, e);
                }
            }
        }
        return folder;
    }

    // ---- registries --------------------------------------------------------------------------------------------

    /**
     * Registries the game does not save with the world (block entities, menus, attributes) never report missing
     * entries, so old ids in chunks and entity data would just be dropped. They get aliases instead, added on the mod
     * bus while the registries are still open.
     */
    public static void onRegister(RegisterEvent event) {
        ResourceKey<? extends Registry<?>> key = event.getRegistryKey();
        if (!key.equals(ForgeRegistries.Keys.BLOCK_ENTITY_TYPES) && !key.equals(ForgeRegistries.Keys.MENU_TYPES)
                && !key.equals(ForgeRegistries.Keys.ATTRIBUTES)) {
            return;
        }
        if (event.getForgeRegistry() instanceof ForgeRegistry<?> registry) {
            for (ResourceLocation id : registry.getKeys()) {
                if (id.getNamespace().equals(YblkNpc.MODID)) {
                    registry.addAlias(ResourceLocation.fromNamespaceAndPath(OLD_ID, id.getPath()), id);
                }
            }
        }
    }

    /** Registries saved with the world (items, blocks, entities): their old entries are remapped when a world loads. */
    @SubscribeEvent
    public static void onMissingMappings(MissingMappingsEvent event) {
        remap(event, ForgeRegistries.Keys.ITEMS, ForgeRegistries.ITEMS);
        remap(event, ForgeRegistries.Keys.BLOCKS, ForgeRegistries.BLOCKS);
        remap(event, ForgeRegistries.Keys.ENTITY_TYPES, ForgeRegistries.ENTITY_TYPES);
    }

    private static <T> void remap(MissingMappingsEvent event, ResourceKey<? extends Registry<T>> key, IForgeRegistry<T> registry) {
        for (MissingMappingsEvent.Mapping<T> mapping : event.getMappings(key, OLD_ID)) {
            ResourceLocation now = YblkNpc.id(mapping.getKey().getPath());
            if (registry.containsKey(now)) {
                mapping.remap(registry.getValue(now));
            }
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
        String oldKey = OLD_ID + ":" + capabilityPath;
        if (caps.contains(oldKey) && !caps.contains(YblkNpc.MODID + ":" + capabilityPath)) {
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
            return NbtIo.readCompressed(file);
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
            copy(previous, config.getConfigData(), "");
            config.save();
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
