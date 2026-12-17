package com.ksorgh.yblknpc.client.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/** Blocking HTTP helpers for skins; always called from a background thread. */
final class SkinDownloader {
    static final int MAX_BYTES = 1024 * 1024;
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private SkinDownloader() {
    }

    /** Downloads (or reads from the disk cache) an image by URL. */
    static byte[] download(String url) throws IOException {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid URL");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new IOException("Only http and https links are supported");
        }
        Path cached = ClientFolders.skinCache().resolve(sha1(url.trim()) + ".png");
        if (Files.isRegularFile(cached)) {
            return Files.readAllBytes(cached);
        }
        byte[] data = get(uri);
        Files.write(cached, data);
        return data;
    }

    private static byte[] get(URI uri) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "YBLK-NPC-Minecraft-Mod")
                .GET().build();
        try {
            HttpResponse<InputStream> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = response.body()) {
                if (response.statusCode() == 204 || response.statusCode() == 404) {
                    throw new IOException("Not found");
                }
                if (response.statusCode() / 100 != 2) {
                    throw new IOException("HTTP " + response.statusCode());
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    if (out.size() > MAX_BYTES) {
                        throw new IOException("File is too large");
                    }
                }
                return out.toByteArray();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted");
        }
    }

    /** Resolves a player name to their skin URL through the public Mojang profile API. */
    static PlayerSkin lookupPlayer(String name) throws IOException {
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            throw new IOException("Invalid player name");
        }
        JsonObject profile = json(get(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name)));
        String id = profile.get("id").getAsString();
        JsonObject session = json(get(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + id)));
        JsonArray properties = session.getAsJsonArray("properties");
        for (JsonElement element : properties) {
            JsonObject property = element.getAsJsonObject();
            if ("textures".equals(property.get("name").getAsString())) {
                String decoded = new String(Base64.getDecoder().decode(property.get("value").getAsString()), StandardCharsets.UTF_8);
                JsonObject textures = JsonParser.parseString(decoded).getAsJsonObject().getAsJsonObject("textures");
                if (textures == null || !textures.has("SKIN")) {
                    throw new IOException("The player has no custom skin");
                }
                JsonObject skin = textures.getAsJsonObject("SKIN");
                boolean slim = skin.has("metadata") && "slim".equals(skin.getAsJsonObject("metadata").get("model").getAsString());
                return new PlayerSkin(skin.get("url").getAsString(), slim);
            }
        }
        throw new IOException("The player has no custom skin");
    }

    record PlayerSkin(String url, boolean slim) {
    }

    private static JsonObject json(byte[] data) throws IOException {
        try {
            return JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IOException("Unexpected response");
        }
    }

    static String sha1(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(text.hashCode());
        }
    }
}
