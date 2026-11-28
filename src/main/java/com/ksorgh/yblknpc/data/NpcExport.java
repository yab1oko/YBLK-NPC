package com.ksorgh.yblknpc.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * JSON/SNBT files in {@code config/yblk_npc/export}: NPCs, templates, quests and scripts written by {@code /npc export}
 * and read by {@code /npc import}, for moving content between worlds. Every file has a "Type" and the content.
 */
public final class NpcExport {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private NpcExport() {
    }

    public static boolean isValidName(String name) {
        return name.matches("[A-Za-z0-9_\\-]{1,64}(\\.json|\\.snbt)?");
    }

    public static Path folder(MinecraftServer server) {
        return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("yblk_npc/export").toAbsolutePath().normalize();
    }

    public static Path write(MinecraftServer server, String name, String type, CompoundTag content) throws IOException {
        CompoundTag tag = content.copy();
        tag.putString("Type", type);
        tag.putInt("Format",2);
        if(type.equals("npc")||type.equals("template"))tag.put("Dependencies",NpcTransfer.dependencies(server));
        if(type.equals("npc")||type.equals("template"))ExportAssets.collect(tag);
        if(type.equals("npc")||type.equals("template"))tag.putString("NpcSNBT",tag.getCompound("Data").toString());
        Path file = safe(folder(server),name);
        Files.createDirectories(file.getParent());
        String encoded=file.toString().endsWith(".snbt")?tag.toString():GSON.toJson(NbtJson.toJson(tag));
        if(encoded.getBytes(StandardCharsets.UTF_8).length>NpcTransfer.MAX_BYTES)throw new IOException("Export exceeds 16 MiB");
        Files.writeString(file,encoded,StandardCharsets.UTF_8);
        return file;
    }

    public static CompoundTag read(MinecraftServer server, String name) throws IOException {
        Path file = safe(folder(server),name);
        if(!Files.exists(file))file=safe(server.getWorldPath(LevelResource.ROOT).resolve("npc_data/exports"),name);
        if(!Files.isRegularFile(file,java.nio.file.LinkOption.NOFOLLOW_LINKS)||Files.size(file)>NpcTransfer.MAX_BYTES)throw new IOException("Missing or oversized export");
        String text=Files.readString(file,StandardCharsets.UTF_8);
        checkDepth(text,file.toString().endsWith(".snbt"));
        try{var tag=file.toString().endsWith(".snbt")?net.minecraft.nbt.TagParser.parseTag(text):NbtJson.toNbt(JsonParser.parseString(text).getAsJsonObject());if(tag.contains("NpcSNBT",net.minecraft.nbt.Tag.TAG_STRING)){checkDepth(tag.getString("NpcSNBT"),true);tag.put("Data",net.minecraft.nbt.TagParser.parseTag(tag.getString("NpcSNBT")));}NpcTransfer.validate(tag);return tag;}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException|IllegalArgumentException e){throw new IOException("Invalid export",e);}
    }

    /** Names of the export files, for command suggestions. */
    public static List<String> names(MinecraftServer server) {
        List<String> names = new ArrayList<>();
        Path folder = folder(server);
        if (Files.isDirectory(folder)) {
            try (Stream<Path> files = Files.list(folder)) {
                files.filter(path->Files.isRegularFile(path,java.nio.file.LinkOption.NOFOLLOW_LINKS)).map(path -> path.getFileName().toString()).filter(file -> file.endsWith(".json")||file.endsWith(".snbt"))
                        .filter(NpcExport::isValidName).sorted().limit(1024).forEach(names::add);
            } catch (IOException ignored) {
                // No suggestions then.
            }
        }
        return names;
    }

    private static Path safe(Path root,String name)throws IOException{
        if(!isValidName(name))throw new IOException("Invalid export filename");
        if(!name.endsWith(".json")&&!name.endsWith(".snbt"))name+=".json";
        Path folder=root.toAbsolutePath().normalize(),file=folder.resolve(name).normalize();
        if(!file.getParent().equals(folder))throw new IOException("Invalid export path");
        for(Path part=folder;part!=null;part=part.getParent())if(Files.isSymbolicLink(part))throw new IOException("Symbolic export folders are not supported");
        if(Files.isSymbolicLink(file))throw new IOException("Symbolic export files are not supported");return file;
    }
    private static void checkDepth(String text,boolean snbt)throws IOException{int depth=0;char quote=0;boolean escape=false;for(int i=0;i<text.length();i++){char c=text.charAt(i);if(escape){escape=false;continue;}if(quote!=0){if(c=='\\')escape=true;else if(c==quote)quote=0;continue;}if(c=='"'||snbt&&c=='\''){quote=c;continue;}if((c=='{'||c=='[')&&++depth>64)throw new IOException("Export nesting exceeds 64 levels");if(c=='}'||c==']')depth--;}}
}
