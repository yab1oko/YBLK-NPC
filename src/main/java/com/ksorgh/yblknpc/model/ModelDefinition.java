package com.ksorgh.yblknpc.model;

import com.google.gson.*;
import com.ksorgh.yblknpc.data.ModelAnimationData.State;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Validated, renderer-independent Bedrock data. Also used on a dedicated server to inspect packages. */
public final class ModelDefinition {
    public record Animation(String name, JsonObject json, double seconds, double hitSeconds, boolean loop) { }
    public final String id, displayName;
    public final JsonObject geometry, animationJson, meta;
    public final Map<String, byte[]> textures;
    public final boolean sourceEntity;
    public final LinkedHashMap<String, Animation> animations = new LinkedHashMap<>();
    private final EnumMap<State, String> defaults = new EnumMap<>(State.class);
    public final List<JsonObject> bones;
    public final double labelHeight;
    public final int textureWidth, textureHeight;

    private ModelDefinition(String id, JsonObject geometry, JsonObject animationJson, Map<String, byte[]> textures, JsonObject meta, boolean sourceEntity) {
        this.id = id; this.geometry = geometry; this.animationJson = animationJson; this.textures = Map.copyOf(textures); this.meta = meta;
        this.sourceEntity = sourceEntity;
        displayName = string(meta, "name", string(meta, "display_name", id));
        if (displayName.length() > 128 || number(meta,"scale",1) <= 0 || number(meta,"scale",1) > 20) throw problem("meta");
        JsonArray geometries = geometry.getAsJsonArray("minecraft:geometry");
        if (geometries == null || geometries.isEmpty()) throw problem("geometry");
        JsonObject model = geometries.get(0).getAsJsonObject();
        JsonObject description = object(model, "description");
        textureWidth = (int) number(description, "texture_width", 64);
        textureHeight = (int) number(description, "texture_height", 64);
        if (textureWidth < 1 || textureHeight < 1 || textureWidth > 8192 || textureHeight > 8192) throw problem("texture_size");
        bones = new ArrayList<>();
        JsonArray boneArray = model.getAsJsonArray("bones");
        if (boneArray == null || boneArray.size() > 1024) throw problem("bones");
        Set<String> names = new HashSet<>();
        double top = number(description, "visible_bounds_height", 0) * 0.5;
        var offset = description.getAsJsonArray("visible_bounds_offset");
        if (offset != null && offset.size() == 3) top += offset.get(1).getAsDouble();
        int cubes = 0;
        for (JsonElement element : boneArray) {
            JsonObject bone = element.getAsJsonObject();
            String name = string(bone, "name", "");
            if (name.isEmpty() || name.length() > 128 || !names.add(name)) throw problem("bone_name");
            if (bone.has("cubes")) cubes += bone.getAsJsonArray("cubes").size();
            if (bone.has("cubes")) for (JsonElement cube : bone.getAsJsonArray("cubes")) {
                JsonObject value = cube.getAsJsonObject();
                var origin = value.getAsJsonArray("origin");
                var size = value.getAsJsonArray("size");
                if (origin != null && size != null && origin.size() == 3 && size.size() == 3)
                    top = Math.max(top, (origin.get(1).getAsDouble() + size.get(1).getAsDouble()
                            + number(value, "inflate", 0)) / 16.0);
                for (String field : List.of("origin","size")) {
                    JsonArray vector = value.getAsJsonArray(field);
                    if (vector == null || vector.size() != 3) throw problem("geometry");
                    for (JsonElement axis : vector) { double number = axis.getAsDouble(); if (!Double.isFinite(number) || Math.abs(number) > 4096 || field.equals("size") && number < 0) throw problem("geometry"); }
                }
            }
            bones.add(bone);
        }
        if (cubes > 8192) throw problem("cubes");
        Map<String, String> parents = new HashMap<>();
        for (JsonObject bone : bones) {
            String name = bone.get("name").getAsString(), parent = string(bone, "parent", "");
            if (!parent.isEmpty() && !names.contains(parent)) throw problem("parent");
            parents.put(name, parent);
        }
        for (String name : names) {
            Set<String> chain = new HashSet<>(); String node = name;
            while (!node.isEmpty()) {
                if (!chain.add(node) || chain.size() > 64) throw problem("cycle");
                node = parents.getOrDefault(node, "");
            }
        }
        JsonObject entries = object(animationJson, "animations");
        if (entries.size() > 512) throw problem("animations");
        for (var entry : entries.entrySet()) {
            if (entry.getKey().length() > 256) throw problem("animations");
            animations.put(entry.getKey(), describeAnimation(entry.getKey(),entry.getValue().getAsJsonObject()));
        }
        for (State state : State.values()) defaults.put(state, chooseDefault(state));
        for (State state : List.of(State.RUN, State.SWIM, State.FLY)) {
            if (defaults.get(state).isEmpty()) defaults.put(state, defaults.get(State.WALK));
        }
        labelHeight = Math.max(0, top * number(meta, "scale", 1));
    }

    /** Shared resource timing parser for client inspection and authoritative server asset capture. */
    public static Animation describeAnimation(String name,JsonObject animation){
        double length=number(animation,"animation_length",lastKeyframe(animation));
        if(!Double.isFinite(length)||length<0||length>600)throw problem("animation_length");length=Math.max(.05,length);
        boolean loop=animation.has("loop")&&animation.get("loop").isJsonPrimitive()&&animation.get("loop").getAsString().equals("true");
        return new Animation(name,animation,length,marker(animation,length/2),loop);
    }

    public static ModelDefinition load(String id, Map<String, byte[]> files) {
        if (!id.matches("[a-z0-9_-]{1,64}")) throw problem("id");
        JsonObject meta = files.containsKey("model.json") ? json(files.get("model.json")) : new JsonObject();
        String selected = string(meta, "geometry", "");
        String geo = selected.endsWith(".geo.json") ? selected : selected.endsWith(".bbmodel") ? "" : files.keySet().stream().filter(name -> name.endsWith(".geo.json")).sorted().findFirst().orElse("");
        JsonObject geometry, animations = new JsonObject();
        Map<String, byte[]> textures = new LinkedHashMap<>();
        for (var file : files.entrySet()) if (file.getKey().endsWith(".png")) { validatePng(file.getValue()); textures.put(file.getKey(), file.getValue()); }
        if (!geo.isEmpty()) {
            if (!files.containsKey(geo)) throw problem("geometry");
            geometry = json(files.get(geo));
        } else {
            String bb = selected.endsWith(".bbmodel") ? selected : files.keySet().stream().filter(name -> name.endsWith(".bbmodel")).sorted().findFirst().orElse("");
            if (bb.isEmpty()) throw problem("format");
            var converted = BlockbenchImporter.convert(json(files.get(bb)), textures);
            geometry = converted.geometry(); animations = converted.animations(); textures = new LinkedHashMap<>(converted.textures());
            JsonArray atlasTextures = new JsonArray(); textures.keySet().forEach(atlasTextures::add); meta.add("textures", atlasTextures);
        }
        JsonObject all = object(animations, "animations");
        for (String name : files.keySet().stream().filter(name -> name.endsWith(".animation.json")).sorted().toList()) {
            for (var entry : object(json(files.get(name)), "animations").entrySet()) all.add(entry.getKey(), entry.getValue());
        }
        animations.add("animations", all);
        if (textures.isEmpty()) throw problem("texture");
        if (meta.has("textures")) for (JsonElement texture : meta.getAsJsonArray("textures")) if (!textures.containsKey(texture.getAsString())) throw problem("texture");
        if (!geometry.has("minecraft:geometry")) {
            var legacy = geometry.entrySet().stream().filter(entry -> entry.getKey().startsWith("geometry.") && entry.getValue().isJsonObject()).findFirst().orElseThrow(() -> problem("geometry")).getValue().getAsJsonObject();
            JsonObject description = new JsonObject(); description.addProperty("identifier", "geometry.imported");
            description.addProperty("texture_width", number(legacy,"texturewidth",64)); description.addProperty("texture_height",number(legacy,"textureheight",64));
            JsonObject converted = new JsonObject(); converted.add("description",description); converted.add("bones",legacy.get("bones"));
            JsonArray models = new JsonArray(); models.add(converted); geometry = new JsonObject(); geometry.addProperty("format_version","1.12.0"); geometry.add("minecraft:geometry",models);
        }
        return new ModelDefinition(id, geometry, animations, textures, meta, false);
    }

    public static ModelDefinition source(String id, JsonObject geometry, JsonObject animations) {
        return new ModelDefinition(id, geometry, animations, Map.of(), new JsonObject(), true);
    }

    public String guess(State state) {
        return defaults.get(state);
    }

    private String chooseDefault(State state) {
        JsonObject explicit = object(meta, "animations");
        String key = state.name().toLowerCase(Locale.ROOT);
        String saved = string(explicit, key, "");
        if (animations.containsKey(saved)) return saved;
        if (!sourceEntity) return importedDefault(state);
        return ModelClipNames.choose(state, animations.keySet());
    }

    /** Imported model packs retain their published, file-ordered defaults when model.json omits a state. */
    private String importedDefault(State state) {
        String[] terms = switch (state) {
            case IDLE -> new String[]{"idle", "stand"};
            case WALK -> new String[]{"walk", "move"};
            case RUN -> new String[]{"run", "sprint", "walk", "move"};
            case ATTACK -> new String[]{"attack", "melee", "bite", "swing", "slam"};
            case RANGED -> new String[]{"shoot", "cast", "ranged", "range", "attack"};
            case HURT -> new String[]{"hurt", "damage"};
            case DEATH -> new String[]{"death", "die"};
            case SWIM -> new String[]{"swim", "walk", "move"};
            case FLY -> new String[]{"fly", "flight", "move"};
        };
        for (String term : terms) for (String name : animations.keySet()) {
            if (Arrays.asList(name.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")).contains(term)) return name;
        }
        return "";
    }

    public String textureName() {
        JsonElement values = meta.get("textures");
        if (values != null && values.isJsonArray() && !values.getAsJsonArray().isEmpty()) {
            String chosen = values.getAsJsonArray().get(0).getAsString();
            if (textures.containsKey(chosen)) return chosen;
        }
        return textures.keySet().stream().sorted().findFirst().orElse("");
    }

    public static JsonObject json(byte[] bytes) {
        if (bytes.length > 3 * 1024 * 1024) throw problem("size");
        String source = new String(bytes, StandardCharsets.UTF_8);
        int depth = 0; boolean quoted = false, escaped = false;
        for (char c : source.toCharArray()) {
            if (escaped) { escaped = false; continue; }
            if (c == '\\' && quoted) { escaped = true; continue; }
            if (c == '"') quoted = !quoted;
            if (!quoted) { if (c == '{' || c == '[') depth++; else if (c == '}' || c == ']') depth--; }
            if (depth > 128) throw problem("depth");
        }
        try { return JsonParser.parseString(source).getAsJsonObject(); }
        catch (RuntimeException exception) { throw problem("json"); }
    }

    public static void validatePng(byte[] data) {
        if (data.length < 24 || data[0] != (byte)137 || data[1] != 80 || data[2] != 78 || data[3] != 71) throw problem("texture");
        java.nio.ByteBuffer header = java.nio.ByteBuffer.wrap(data);
        int w = header.getInt(16), h = header.getInt(20);
        if (w < 1 || h < 1 || w > 4096 || h > 4096 || (long) w * h > 16_777_216) throw problem("texture_size");
        var image = new javax.imageio.stream.MemoryCacheImageInputStream(new java.io.ByteArrayInputStream(data));
        try {
            if (javax.imageio.ImageIO.read(image) == null) throw problem("texture");
        } catch (java.io.IOException exception) { throw problem("texture"); }
        finally { try { image.close(); } catch (java.io.IOException alreadyClosedByImageIO) { } }
    }

    public static JsonObject object(JsonObject parent, String key) { return parent.has(key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : new JsonObject(); }
    public static String string(JsonObject parent, String key, String fallback) { return parent.has(key) && parent.get(key).isJsonPrimitive() ? parent.get(key).getAsString() : fallback; }
    public static double number(JsonObject parent, String key, double fallback) {
        try { double result = parent.get(key).getAsDouble(); return Double.isFinite(result) ? result : fallback; }
        catch (RuntimeException exception) { return fallback; }
    }
    public static IllegalArgumentException problem(String code) { return new IllegalArgumentException("models.error." + code); }

    private static double lastKeyframe(JsonObject animation) {
        double max = 1;
        for (var bone : object(animation, "bones").entrySet()) {
            for (var channel : bone.getValue().getAsJsonObject().entrySet()) if (channel.getValue().isJsonObject()) {
                for (String time : channel.getValue().getAsJsonObject().keySet()) try { max = Math.max(max, Double.parseDouble(time)); } catch (NumberFormatException ignored) { }
            }
        }
        return max;
    }

    private static double marker(JsonObject animation, double fallback) {
        double earliest = Double.POSITIVE_INFINITY;
        for (String channel : List.of("timeline", "sound_effects", "particle_effects")) {
            for (var key : object(animation, channel).entrySet()) {
                String text = key.getValue().toString().toLowerCase(Locale.ROOT);
                if (text.matches(".*(hit|damage|impact|strike).*")) try { earliest = Math.min(earliest, Math.max(0, Double.parseDouble(key.getKey()))); } catch (NumberFormatException ignored) { }
            }
        }
        return Double.isFinite(earliest) ? earliest : fallback;
    }
}
