package com.ksorgh.yblknpc.dialog;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.ksorgh.yblknpc.data.NbtJson;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** A client library of independent style snapshots. Names are never used as file paths. */
public final class DialogPresets {
    public record Entry(UUID id,String name,DialogStyle style) {}
    private final Path folder;

    public DialogPresets(Path folder) { this.folder=folder; }
    private Path file(UUID id) { return folder.resolve(id+".json"); }
    public List<Entry> list() throws IOException {
        List<Entry> result=new ArrayList<>();
        if(!Files.exists(folder)) return result;
        try (var files=Files.newDirectoryStream(folder,"*.json")) {
            for(Path path:files) {
                try {
                    String filename=path.getFileName().toString();
                    UUID id=UUID.fromString(filename.substring(0,filename.length()-5));
                    if(!file(id).equals(path) || !Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)
                            || Files.size(path)>131072) continue;
                    JsonObject root=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                    String name=root.get("name").getAsString().strip();
                    if(name.isEmpty() || name.length()>48 || !root.has("style")) continue;
                    DialogStyle style=new DialogStyle();
                    style.load(NbtJson.toNbt(root.getAsJsonObject("style")));
                    result.add(new Entry(id,name,style));
                } catch(RuntimeException | IOException ignored) {
                    // A broken or newer file must not prevent opening the remaining presets.
                }
            }
        }
        result.sort(Comparator.comparing(Entry::name,String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    public Entry save(String name,DialogStyle style,UUID overwrite) throws IOException {
        String clean=name.strip();
        if(clean.isEmpty() || clean.length()>48 || clean.chars().anyMatch(Character::isISOControl))
            throw new IOException("Invalid preset name");
        Files.createDirectories(folder);
        var existing=list().stream().filter(e->e.name.equalsIgnoreCase(clean)).findFirst();
        if(existing.isPresent() && !existing.get().id.equals(overwrite)) throw new FileAlreadyExistsException(clean);
        if(overwrite!=null && existing.isEmpty()) throw new NoSuchFileException(clean);
        UUID id=overwrite==null?UUID.randomUUID():overwrite;
        var snapshot=new DialogStyle();
        snapshot.load(style.toTag());
        JsonObject json=new JsonObject();
        json.addProperty("name",clean);
        json.add("style",NbtJson.toJson(snapshot.toTag()));
        Path tmp=Files.createTempFile(folder,"style-",".tmp");
        try {
            Files.writeString(tmp,new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json));
            try { Files.move(tmp,file(id),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch(AtomicMoveNotSupportedException unsupported) { Files.move(tmp,file(id),StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
        return new Entry(id,clean,snapshot);
    }

    public void delete(Entry entry) throws IOException { Files.delete(file(entry.id)); }
}
