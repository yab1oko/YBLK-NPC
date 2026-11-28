package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.model.*;
import net.minecraft.nbt.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

/** Only referenced user files are bundled. Resource IDs and URLs stay references. */
final class ExportAssets {
    static void collect(CompoundTag content)throws IOException{
        Set<String> names=new HashSet<>();strings(content,names,0);var assets=new ListTag();int total=0;
        for(var kind:FileKind.values())for(var name:names){String file=name.startsWith("file:")?name.substring(5):name;if(!kind.isSafeName(file))continue;var path=safe(SharedFiles.folder(kind),file);if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))continue;long size=Files.size(path);if(size>SharedFiles.maxBytes(kind)||total+size>8*1024*1024)throw new IOException("Referenced assets exceed export limit");var bytes=Files.readAllBytes(path);if(!SharedFiles.valid(kind,bytes))continue;total+=bytes.length;var row=new CompoundTag();row.putString("Kind",kind.folder());row.putString("Name",file);row.putString("Base64",Base64.getEncoder().encodeToString(bytes));assets.add(row);}
        content.put("Assets",assets);String model=content.getCompound("Data").getCompound(com.ksorgh.yblknpc.entity.NpcEntity.TAG_NPC).getCompound("Appearance").getString("ImportedModel");
        if(!model.isBlank()){var pack=ModelLibrary.scan(ModelLibrary.folder(),ModelLibrary.HARD_LIMIT).models().get(model);if(pack!=null){var tag=new CompoundTag();tag.putString("Id",model);var files=new ListTag();pack.files().forEach((name,bytes)->{var row=new CompoundTag();row.putString("Name",name);row.putString("Base64",Base64.getEncoder().encodeToString(bytes));files.add(row);});tag.put("Files",files);content.put("ModelPack",tag);}}
    }
    private static void strings(Tag value,Set<String> names,int depth){if(depth>64)return;if(value instanceof StringTag text&&text.getAsString().length()<=512)names.add(text.getAsString());else if(value instanceof CompoundTag tag)for(var key:tag.getAllKeys())strings(tag.get(key),names,depth+1);else if(value instanceof ListTag list)for(var child:list)strings(child,names,depth+1);}
    static void validate(CompoundTag content){int total=0;if(content.getList("Assets",10).size()>128)throw new IllegalArgumentException("Too many assets");for(var row:NbtUtil.getCompounds(content,"Assets",128)){var kind=kind(row.getString("Kind"));var bytes=decode(row);total+=bytes.length;if(!kind.isSafeName(row.getString("Name"))||bytes.length>SharedFiles.maxBytes(kind)||!SharedFiles.valid(kind,bytes)||total>8*1024*1024)throw new IllegalArgumentException("Invalid bundled asset");}model(content);}
    static void install(CompoundTag content)throws IOException{for(var row:NbtUtil.getCompounds(content,"Assets",128)){var path=safe(SharedFiles.folder(kind(row.getString("Kind"))),row.getString("Name"));Files.createDirectories(path.getParent());Files.write(path,decode(row));}var pack=model(content);if(pack!=null){for(var entry:pack.files().entrySet()){var path=safe(ModelLibrary.folder().resolve(pack.id()),entry.getKey());Files.createDirectories(path.getParent());Files.write(path,entry.getValue());}ModelSharing.reload();}}
    private static ModelLibrary.Pack model(CompoundTag content){if(!content.contains("ModelPack"))return null;var tag=content.getCompound("ModelPack");String id=tag.getString("Id");if(!id.matches("[a-z0-9_-]{1,64}")||tag.getList("Files",10).size()>128)throw new IllegalArgumentException("Invalid model package");Map<String,byte[]> files=new TreeMap<>();for(var row:NbtUtil.getCompounds(tag,"Files",128)){String name=row.getString("Name");if(!ModelLibrary.allowed(name)||files.put(name,decode(row))!=null)throw new IllegalArgumentException("Invalid model file");}return ModelLibrary.pack(id,files,ModelLibrary.HARD_LIMIT);}
    private static byte[] decode(CompoundTag tag){String text=tag.getString("Base64");if(text.length()>12*1024*1024)throw new IllegalArgumentException("Oversized asset");return Base64.getDecoder().decode(text);}
    private static FileKind kind(String id){for(var kind:FileKind.values())if(kind.folder().equals(id))return kind;throw new IllegalArgumentException("Unknown asset kind");}
    private static Path safe(Path root,String name)throws IOException{var folder=root.toAbsolutePath().normalize();var path=folder.resolve(name).normalize();if(!path.startsWith(folder)||path.equals(folder))throw new IOException("Invalid asset path");for(var part=path;part!=null;part=part.getParent())if(Files.isSymbolicLink(part))throw new IOException("Symbolic asset paths are not supported");return path;}
}
