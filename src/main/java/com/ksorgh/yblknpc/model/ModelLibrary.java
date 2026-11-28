package com.ksorgh.yblknpc.model;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.FMLPaths;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Bounded local model packages; contains no Minecraft client or GeckoLib references. */
public final class ModelLibrary {
    public static final int HARD_LIMIT = 3 * 1024 * 1024;
    public record Pack(String id, Map<String, byte[]> files, String hash, ModelDefinition model) { }
    public record Scan(Map<String, Pack> models, Map<String, String> errors) { }
    private ModelLibrary() { }

    public static Path folder() {
        Path path = FMLPaths.CONFIGDIR.get().resolve("yblk_npc/models");
        try {
            Files.createDirectories(path);
            Path readme = path.resolve("README_models.txt");
            if (!Files.exists(readme)) try (InputStream stream = ModelLibrary.class.getResourceAsStream("/assets/yblk_npc/readme_models.txt")) {
                if (stream != null) Files.copy(stream, readme);
            }
        } catch (IOException exception) { LogUtils.getLogger().warn("Cannot create imported model folder {}", path, exception); }
        return path;
    }

    public static Scan scan(Path root, int limit) {
        Map<String, Pack> models = new LinkedHashMap<>(); Map<String, String> errors = new LinkedHashMap<>();
        long total = 0;
        if (!Files.isDirectory(root)) return new Scan(models, errors);
        try (var folders = Files.list(root)) {
            for (Path folder : folders.filter(p -> Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) && !p.getFileName().toString().startsWith(".")).sorted().limit(128).toList()) {
                String id = folder.getFileName().toString();
                try {
                    if (!id.matches("[a-z0-9_-]{1,64}")) throw ModelDefinition.problem("id");
                    Map<String, byte[]> files = new TreeMap<>(); long size = 0;
                    try (var paths = Files.walk(folder, 8)) {
                        for (Path path : paths.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                            String name = folder.relativize(path).toString().replace('\\','/');
                            if (!allowed(name)) continue;
                            size += Files.size(path);
                            if (files.size() >= 128 || size > limit || size > HARD_LIMIT) throw ModelDefinition.problem("size");
                            files.put(name, Files.readAllBytes(path));
                        }
                    }
                    total += size;
                    if (total > 64L * 1024 * 1024) throw ModelDefinition.problem("size");
                    models.put(id, pack(id, files, limit));
                } catch (RuntimeException | IOException exception) {
                    String message = exception.getMessage();
                    errors.put(id, message != null && message.startsWith("models.error.") ? message : "models.error.invalid");
                    LogUtils.getLogger().warn("Invalid imported model {}: {}", folder, message);
                }
            }
        } catch (IOException exception) { errors.put("models", "models.error.folder"); }
        return new Scan(Collections.unmodifiableMap(models), Collections.unmodifiableMap(errors));
    }

    public static boolean allowed(String name) {
        return name.length() <= 180 && !name.startsWith("/") && !name.contains("..") && !name.contains("\\")
                && name.matches("[A-Za-z0-9_./ -]+") && (name.endsWith(".json") || name.endsWith(".bbmodel") || name.endsWith(".png"));
    }

    public static Pack pack(String id, Map<String, byte[]> input, int limit) {
        if (input.size() > 128) throw ModelDefinition.problem("size");
        Map<String, byte[]> files = new TreeMap<>(); long bytes = 0;
        for (var entry : input.entrySet()) {
            if (!allowed(entry.getKey())) throw ModelDefinition.problem("path");
            bytes += entry.getValue().length;
            if (bytes > limit || bytes > HARD_LIMIT) throw ModelDefinition.problem("size");
            files.put(entry.getKey(), entry.getValue().clone());
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (var entry : files.entrySet()) {
                digest.update(entry.getKey().getBytes(StandardCharsets.UTF_8)); digest.update((byte)0);
                digest.update(java.nio.ByteBuffer.allocate(4).putInt(entry.getValue().length).array()); digest.update(entry.getValue());
            }
            return new Pack(id, Collections.unmodifiableMap(files), HexFormat.of().formatHex(digest.digest()), ModelDefinition.load(id, files));
        } catch (java.security.NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
}
