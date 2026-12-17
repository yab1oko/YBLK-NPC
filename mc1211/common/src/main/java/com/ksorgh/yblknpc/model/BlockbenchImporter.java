package com.ksorgh.yblknpc.model;

import com.google.gson.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import static com.ksorgh.yblknpc.model.ModelDefinition.*;

/** Converts cube-based Blockbench projects to standard Bedrock geometry/animation JSON, without source mods. */
public final class BlockbenchImporter {
    public record Converted(JsonObject geometry, JsonObject animations, Map<String, byte[]> textures) { }
    private record Texture(BufferedImage image, double uvWidth, double uvHeight, int offset) { }
    private final Map<String, JsonObject> elements = new LinkedHashMap<>(), groups = new HashMap<>();
    private final Map<String, String> boneNames = new HashMap<>();
    private final JsonArray bones = new JsonArray();
    private final List<Texture> textures = new ArrayList<>();
    private final Map<String, Integer> textureIds = new HashMap<>();
    private int atlasWidth, atlasHeight;

    private BlockbenchImporter() { }

    public static Converted convert(JsonObject project, Map<String, byte[]> external) {
        return new BlockbenchImporter().read(project, external);
    }

    private Converted read(JsonObject project, Map<String, byte[]> external) {
        JsonArray list = project.getAsJsonArray("elements");
        if (list == null || list.size() > 8192) throw problem("format");
        for (JsonElement entry : list) {
            JsonObject cube = entry.getAsJsonObject();
            if (!string(cube, "type", "cube").equals("cube")) throw problem("mesh");
            elements.put(string(cube, "uuid", ""), cube);
        }
        if (project.has("groups")) for (JsonElement entry : project.getAsJsonArray("groups")) {
            JsonObject group = entry.getAsJsonObject(); groups.put(string(group, "uuid", ""), group);
        }
        loadTextures(project, external);
        JsonObject root = new JsonObject(); root.addProperty("name", "yblk_root"); root.add("pivot", vector(0, 0, 0)); root.add("cubes", new JsonArray());
        bones.add(root);
        Set<String> used = new HashSet<>();
        if (project.has("outliner")) for (JsonElement entry : project.getAsJsonArray("outliner")) visit(entry, "yblk_root", root, used, 0);
        for (var entry : elements.entrySet()) if (!used.contains(entry.getKey())) root.getAsJsonArray("cubes").add(cube(entry.getValue()));
        JsonObject description = new JsonObject();
        description.addProperty("identifier", "geometry.yblk_import");
        description.addProperty("texture_width", atlasWidth); description.addProperty("texture_height", atlasHeight);
        JsonObject model = new JsonObject(); model.add("description", description); model.add("bones", bones);
        JsonObject geometry = new JsonObject(); geometry.addProperty("format_version", "1.12.0");
        JsonArray models = new JsonArray(); models.add(model); geometry.add("minecraft:geometry", models);
        JsonObject allAnimations = new JsonObject();
        if (project.has("animations")) for (JsonElement entry : project.getAsJsonArray("animations")) {
            JsonObject source = entry.getAsJsonObject(), animation = new JsonObject(), animatedBones = new JsonObject();
            String loop = string(source, "loop", "once");
            if (loop.equals("loop")) animation.addProperty("loop", true);
            else if (loop.equals("hold")) animation.addProperty("loop", "hold_on_last_frame");
            animation.addProperty("animation_length", number(source, "length", 1));
            for (var animator : object(source, "animators").entrySet()) {
                if (animator.getKey().equals("effects")) continue;
                JsonObject value = animator.getValue().getAsJsonObject();
                String name = boneNames.getOrDefault(animator.getKey(), string(value, "name", ""));
                if (name.isEmpty()) continue;
                JsonObject channels = new JsonObject();
                if (value.has("keyframes")) for (JsonElement frame : value.getAsJsonArray("keyframes")) {
                    JsonObject key = frame.getAsJsonObject(); String channel = string(key, "channel", "");
                    if (!List.of("rotation", "position", "scale").contains(channel)) continue;
                    JsonObject timeline = object(channels, channel);
                    JsonArray points = key.getAsJsonArray("data_points");
                    if (points == null || points.isEmpty()) continue;
                    JsonObject sample = new JsonObject();
                    sample.add("pre", point(points.get(0).getAsJsonObject(), channel.equals("scale") ? 1 : 0));
                    sample.add("post", point(points.get(points.size() - 1).getAsJsonObject(), channel.equals("scale") ? 1 : 0));
                    sample.addProperty("lerp_mode", string(key, "interpolation", "linear").equals("catmullrom") ? "catmullrom" : "linear");
                    timeline.add(Double.toString(number(key, "time", 0)), sample); channels.add(channel, timeline);
                }
                animatedBones.add(name, channels);
            }
            animation.add("bones", animatedBones); allAnimations.add(string(source, "name", "animation"), animation);
        }
        JsonObject animations = new JsonObject(); animations.addProperty("format_version", "1.8.0"); animations.add("animations", allAnimations);
        try {
            BufferedImage atlas = new BufferedImage(atlasWidth, atlasHeight, BufferedImage.TYPE_INT_ARGB);
            for (Texture texture : textures) atlas.setRGB(texture.offset, 0, texture.image.getWidth(), texture.image.getHeight(),
                    texture.image.getRGB(0, 0, texture.image.getWidth(), texture.image.getHeight(), null, 0, texture.image.getWidth()), 0, texture.image.getWidth());
            ByteArrayOutputStream out = new ByteArrayOutputStream(); ImageIO.write(atlas, "png", out);
            return new Converted(geometry, animations, Map.of("bb_atlas.png", out.toByteArray()));
        } catch (IOException exception) { throw problem("texture"); }
    }

    private void visit(JsonElement node, String parent, JsonObject parentBone, Set<String> used, int depth) {
        if (depth > 64) throw problem("depth");
        if (node.isJsonPrimitive()) {
            String uuid = node.getAsString();
            if (elements.containsKey(uuid)) { parentBone.getAsJsonArray("cubes").add(cube(elements.get(uuid))); used.add(uuid); }
            else if (groups.containsKey(uuid)) visit(groups.get(uuid), parent, parentBone, used, depth + 1);
            return;
        }
        JsonObject raw = node.getAsJsonObject(); String uuid = string(raw, "uuid", "");
        JsonObject group = groups.containsKey(uuid) ? groups.get(uuid).deepCopy() : raw.deepCopy();
        if (raw.has("children")) group.add("children", raw.get("children"));
        String baseName = string(group, "name", "bone"), name = baseName;
        for (int suffix = 1; boneNames.containsValue(name); suffix++) name = baseName + "_" + suffix;
        boneNames.put(uuid, name);
        JsonObject bone = new JsonObject(); bone.addProperty("name", name); bone.addProperty("parent", parent);
        bone.add("pivot", group.has("origin") ? group.get("origin").deepCopy() : vector(0, 0, 0));
        if (group.has("rotation")) bone.add("rotation", group.get("rotation").deepCopy());
        bone.add("cubes", new JsonArray()); bones.add(bone);
        if (group.has("children")) for (JsonElement child : group.getAsJsonArray("children")) visit(child, name, bone, used, depth + 1);
    }

    private JsonObject cube(JsonObject element) {
        JsonArray from = element.getAsJsonArray("from"), to = element.getAsJsonArray("to");
        if (from == null || to == null || from.size() != 3 || to.size() != 3) throw problem("geometry");
        JsonObject cube = new JsonObject(); cube.add("origin", from.deepCopy());
        cube.add("size", vector(to.get(0).getAsDouble()-from.get(0).getAsDouble(), to.get(1).getAsDouble()-from.get(1).getAsDouble(), to.get(2).getAsDouble()-from.get(2).getAsDouble()));
        cube.add("pivot", element.has("origin") ? element.get("origin").deepCopy() : vector(0,0,0));
        if (element.has("rotation")) cube.add("rotation", element.get("rotation").deepCopy());
        cube.addProperty("inflate", number(element,"inflate",0));
        JsonObject uv = new JsonObject();
        for (var entry : object(element, "faces").entrySet()) {
            JsonObject face = entry.getValue().getAsJsonObject();
            if (!face.has("texture") || face.get("texture").isJsonNull()) continue;
            String textureId = face.get("texture").getAsString();
            int index = textureIds.getOrDefault(textureId, 0);
            if (index < 0 || index >= textures.size()) throw problem("texture");
            Texture texture = textures.get(index);
            JsonArray box = face.getAsJsonArray("uv");
            if (box == null || box.size() != 4) continue;
            double sx = texture.image.getWidth()/texture.uvWidth, sy = texture.image.getHeight()/texture.uvHeight;
            JsonObject mapping = new JsonObject();
            JsonArray start = new JsonArray(); start.add(box.get(0).getAsDouble()*sx+texture.offset); start.add(box.get(1).getAsDouble()*sy);
            JsonArray size = new JsonArray(); size.add((box.get(2).getAsDouble()-box.get(0).getAsDouble())*sx); size.add((box.get(3).getAsDouble()-box.get(1).getAsDouble())*sy);
            mapping.add("uv", start); mapping.add("uv_size", size); mapping.addProperty("uv_rotation", number(face,"rotation",0));
            uv.add(entry.getKey(), mapping);
        }
        if (uv.size() == 0) {
            JsonArray offset = element.getAsJsonArray("uv_offset"); cube.add("uv", offset != null ? offset.deepCopy() : vector2(0,0));
        } else cube.add("uv", uv);
        return cube;
    }

    private void loadTextures(JsonObject project, Map<String, byte[]> external) {
        JsonObject resolution = object(project, "resolution");
        JsonArray source = project.getAsJsonArray("textures");
        if (source == null || source.isEmpty()) throw problem("texture");
        if (source.size() > 32) throw problem("texture_size");
        for (int i=0;i<source.size();i++) {
            JsonObject texture = source.get(i).getAsJsonObject(); String data = string(texture,"source","");
            byte[] bytes;
            try {
                if (data.startsWith("data:image/png;base64,")) bytes = Base64.getDecoder().decode(data.substring(data.indexOf(',')+1));
                else bytes = external.get(string(texture,"name",""));
                if (bytes == null) throw problem("texture");
                validatePng(bytes);
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                if (image == null) throw problem("texture");
                textures.add(new Texture(image,number(texture,"uv_width",number(resolution,"width",image.getWidth())),
                        number(texture,"uv_height",number(resolution,"height",image.getHeight())),atlasWidth));
                textureIds.put(Integer.toString(i), i); textureIds.put(string(texture,"uuid",Integer.toString(i)), i); textureIds.put(string(texture,"id",Integer.toString(i)),i);
                atlasWidth += image.getWidth(); atlasHeight = Math.max(atlasHeight,image.getHeight());
                if (atlasWidth > 4096 || (long)atlasWidth*atlasHeight>16_777_216) throw problem("texture_size");
            } catch (IOException | IllegalArgumentException exception) { if (exception.getMessage()!=null && exception.getMessage().startsWith("models.error.")) throw (IllegalArgumentException)exception; throw problem("texture"); }
        }
    }

    private static JsonArray point(JsonObject point, int fallback) {
        JsonArray result = new JsonArray(); for (String axis : List.of("x","y","z")) result.add(point.has(axis)?point.get(axis).deepCopy():new JsonPrimitive(fallback)); return result;
    }
    public static JsonArray vector(double x,double y,double z) { JsonArray v = vector2(x,y); v.add(z); return v; }
    private static JsonArray vector2(double x,double y) { JsonArray v=new JsonArray(); v.add(x); v.add(y); return v; }
}
