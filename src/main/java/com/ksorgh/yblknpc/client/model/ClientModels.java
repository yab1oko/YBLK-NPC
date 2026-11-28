package com.ksorgh.yblknpc.client.model;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.model.*;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.util.Lang;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Local packages and content-addressed copies received from the currently connected server. */
public final class ClientModels {
    private static ModelLibrary.Scan local = new ModelLibrary.Scan(Map.of(), Map.of());
    private static final Map<String, ModelLibrary.Pack> downloaded = new HashMap<>();
    private static final Map<String, String> catalog = new TreeMap<>(), requested = new HashMap<>(), remoteNames = new HashMap<>();
    private static final Set<String> sent=new HashSet<>();
    private static long nextRequest;
    private static final Map<String, ResourceLocation> textures = new HashMap<>();
    private static final Set<String> missing = new HashSet<>();
    private static boolean initialized, share;
    private static long generation;
    private ClientModels() { }

    public static long generation() { return generation; }
    public static void init() {
        NbtTransfer.registerClient(ModelSharing.CATALOG, ClientModels::catalog);
        NbtTransfer.registerClient(ModelSharing.DATA, ClientModels::receive);
    }

    public static void reload() {
        local = ModelLibrary.scan(ModelLibrary.folder(), ModelLibrary.HARD_LIMIT);
        initialized = true; generation++;
        textures.values().forEach(id -> Minecraft.getInstance().getTextureManager().release(id)); textures.clear();
        SourceModels.clear(); missing.clear();
        BedrockRenderer.clear();requested.clear();sent.clear();
    }

    public static void reloadAll() {
        reload();
        if (Minecraft.getInstance().getConnection()!=null) NbtTransfer.sendToServer(ModelSharing.RELOAD,new CompoundTag());
    }

    public static List<String> ids() {
        if (!initialized) reload();
        TreeSet<String> ids = new TreeSet<>(local.models().keySet()); ids.addAll(catalog.keySet()); return List.copyOf(ids);
    }
    public static String name(String id) {
        var pack = local.models().get(id); if(pack==null)pack=downloaded.get(id);
        return pack!=null?pack.model().displayName:remoteNames.getOrDefault(id,id);
    }
    public static Map<String,String> errors() { if(!initialized)reload();return local.errors(); }
    public static ModelLibrary.Pack pack(String id) {
        if(!initialized)reload();
        var pack=local.models().get(id); String hash=catalog.get(id);
        if(pack!=null && (hash==null || hash.equals(pack.hash()))) return pack;
        var remote=downloaded.get(id); if(remote!=null && (hash==null || hash.equals(remote.hash())))return remote;
        if(hash!=null && share && !requested.containsKey(id) && Minecraft.getInstance().getConnection()!=null) {
            requested.put(id,hash);
        }
        if(missing.add(id)) LogUtils.getLogger().warn("Imported NPC model '{}' is missing on this client; using player fallback",id);
        return null;
    }

    public static void tickRequests(){
        var mc=Minecraft.getInstance();if(mc.level==null||mc.getConnection()==null)return;
        long now=mc.level.getGameTime();if(now<nextRequest)return;
        for(String id:List.copyOf(requested.keySet()))if(sent.add(id)){CompoundTag tag=new CompoundTag();tag.putString("Id",id);NbtTransfer.sendToServer(ModelSharing.REQUEST,tag);nextRequest=now+3;break;}
    }

    public static ResourceLocation texture(ModelLibrary.Pack pack, String choice) {
        String name=pack.model().textures.containsKey(choice)?choice:pack.model().textureName(); String key=pack.hash()+"/"+name;
        return textures.computeIfAbsent(key,ignored->{
            try {
                NativeImage image=NativeImage.read(new ByteArrayInputStream(pack.model().textures.get(name)));
                return Minecraft.getInstance().getTextureManager().register("yblk_model_"+pack.id(),new DynamicTexture(image));
            }catch(IOException exception){throw ModelDefinition.problem("texture");}
        });
    }

    private static void catalog(CompoundTag tag) {
        Map<String,String> next=new TreeMap<>();remoteNames.clear(); share=tag.getBoolean("Share");
        for(Tag entry:tag.getList("Models",Tag.TAG_COMPOUND)) {
            CompoundTag value=(CompoundTag)entry;String id=value.getString("Id"),hash=value.getString("Hash");
            if(id.matches("[a-z0-9_-]{1,64}")&&hash.matches("[0-9a-f]{64}")) {next.put(id,hash);remoteNames.put(id,value.getString("Name"));}
            if(next.size()>=128)break;
        }
        if(!catalog.equals(next)) {requested.clear();sent.clear();nextRequest=0;generation++;}
        catalog.clear();catalog.putAll(next);
        if(Minecraft.getInstance().screen instanceof NpcEditorScreen editor)editor.rebuildTab();
    }

    private static void receive(CompoundTag tag) {
        String id=tag.getString("Id"),hash=tag.getString("Hash");
        if(!hash.equals(requested.get(id)) || !hash.equals(catalog.get(id)))return;
        try {
            Map<String,byte[]> files=new TreeMap<>();long bytes=0;
            ListTag entries=tag.getList("Files",Tag.TAG_COMPOUND);if(entries.size()>128)throw ModelDefinition.problem("size");
            for(Tag entry:entries) {
                CompoundTag file=(CompoundTag)entry;String name=file.getString("Name");byte[] data=file.getByteArray("Bytes");
                bytes+=data.length;if(!ModelLibrary.allowed(name)||bytes>ModelLibrary.HARD_LIMIT)throw ModelDefinition.problem("path");
                files.put(name,data);
            }
            var pack=ModelLibrary.pack(id,files,ModelLibrary.HARD_LIMIT);if(!pack.hash().equals(hash))throw ModelDefinition.problem("hash");
            Path root=ModelLibrary.folder().resolve(".server").resolve(hash).resolve(id).toAbsolutePath().normalize();
            for(var file:files.entrySet()) {
                Path target=root.resolve(file.getKey()).normalize();if(!target.startsWith(root))throw ModelDefinition.problem("path");
                Files.createDirectories(target.getParent());Files.write(target,file.getValue());
            }
            downloaded.put(id,pack);missing.remove(id);generation++;
            if(Minecraft.getInstance().screen instanceof NpcEditorScreen editor) {editor.ui().toast(Lang.gui("models.received",name(id)),Theme.SUCCESS);editor.rebuildTab();}
        }catch(RuntimeException|IOException exception){LogUtils.getLogger().warn("Rejected imported model {} from server: {}",id,exception.getMessage());}
    }

    public static void disconnect() {downloaded.clear();catalog.clear();requested.clear();sent.clear();nextRequest=0;remoteNames.clear();share=false;reload();}
}
