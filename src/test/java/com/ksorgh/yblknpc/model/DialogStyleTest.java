package com.ksorgh.yblknpc.model;

import com.ksorgh.yblknpc.data.NbtJson;
import com.ksorgh.yblknpc.dialog.DialogStyle;
import com.ksorgh.yblknpc.dialog.DialogTree;
import net.minecraft.nbt.CompoundTag;
import com.ksorgh.yblknpc.dialog.DialogLayout;
import com.ksorgh.yblknpc.dialog.DialogLayout.Rect;
import com.ksorgh.yblknpc.dialog.DialogPresets;
import java.nio.file.Files;
import java.io.IOException;

final class DialogStyleTest {
    private static void check(boolean value, String test) {
        if (!value) throw new AssertionError(test);
    }

    static void run() {
        var tree = new DialogTree("harbor","Harbor");
        tree.start = "welcome";
        tree.nodes.put(tree.start, new DialogTree.Node(tree.start));
        tree.display = DialogTree.Display.IMAGE;
        tree.image = "file:sailor.png";
        var legacy = tree.save();
        legacy.remove("Style");
        var old = DialogTree.load(legacy);
        check(old.style.preset == DialogStyle.Preset.CLASSIC && old.style.width == 440 && old.style.speed == 70,
                "old dialogue defaults");
        for (var preset : DialogStyle.Preset.values()) {
            var s=tree.style;
            s.reset(preset);
            s.partner = "file:merchant.png";
            s.panel.texture="file:panel.png";
            s.reply.texture="file:button.png";
            s.portrait.texture="file:frame.png";
            s.scale=115;
            s.layout.place(DialogLayout.PANEL,new Rect(60,40,440,140),new Rect(10,10,620,340),0);
            s.layout.place(0,new Rect(60,119,145,30),new Rect(45,105,400,80),114);
            s.speed=0;
            s.offsetX=-45;
            s.portraitY=30;
            s.name=false;
            s.shadow=true;
            var saved=NbtJson.toJson(tree.save()).getAsJsonObject();
            var restored=DialogTree.load(NbtJson.toNbt(saved));
            check(restored.style.toTag().equals(s.toTag()),"JSON round trip "+preset);
            var first=restored.startNode();
            check(restored.displayOf(first)==DialogTree.Display.IMAGE && restored.imageOf(first).equals(tree.image),
                    "line inherits a PNG");
            first.display=DialogTree.Display.IMAGE;
            first.image="file:smile.png";
            check(restored.imageOf(first).equals(first.image),"line overrides a PNG");
            first.display=DialogTree.Display.NONE;
            check(restored.displayOf(first)==DialogTree.Display.NONE,"line can hide portraits");
            restored.style.width=700;
            check(s.width!=700 && old.style.width==440,"tree isolation");
        }
        var invalid=new CompoundTag();
        invalid.putString("Preset","unknown");
        invalid.putInt("Scale",-500);
        invalid.putInt("Speed",Integer.MAX_VALUE);
        invalid.putInt("ButtonWidth",0);
        invalid.putString("Partner","a".repeat(900));
        invalid.put("Panel",new CompoundTag());
        invalid.getCompound("Panel").putInt("Opacity",355);
        tree.style.load(invalid);
        check(tree.style.preset==DialogStyle.Preset.CLASSIC && tree.style.scale==80 && tree.style.speed==200
                && tree.style.buttonWidth==50 && tree.style.partner.length()==256
                && tree.style.panel.opacity==100,"bounds for untrusted settings");
        try { library(); } catch(IOException ex) { throw new AssertionError(ex); }
        System.out.println("Dialogue styles passed: migration, five JSON round trips, portrait priority and limits");
    }

    private static void library() throws IOException {
        var dir=Files.createTempDirectory("dialog-library-test-");
        try {
            var lib=new DialogPresets(dir);
            var original=new DialogStyle();
            original.reset(DialogStyle.Preset.NOVEL);
            var area=new Rect(10,10,620,340);
            var start=new Rect(50,60,220,110);
            var moved=DialogLayout.drag(start,area,82,-34,false,24,24);
            check(moved.equals(new Rect(132,26,220,110)), "drag precision");
            check(DialogLayout.resizeFromStart(moved,area,-15,-6,24,24).equals(new Rect(117,20,235,116)),"opposite corner resize");
            var larger=DialogLayout.drag(moved,area,500,700,true,24,24);
            check(larger.equals(new Rect(132,26,498,324)), "resize bounded by viewport");
            for(int i=-3;i<4;i++) original.layout.place(i,moved,area,start.y());
            var snapshot=original.toTag();
            var e=lib.save("Таверна №1",original,null);
            original.reset(DialogStyle.Preset.NORTH);
            check(original.layout.isEmpty() && e.style().toTag().equals(snapshot),"independent preset");
            var other=new DialogTree("other","Other");
            other.image="file:witch.png";
            other.style.load(new DialogPresets(dir).list().get(0).style().toTag());
            check(other.style.toTag().equals(snapshot) && other.image.equals("file:witch.png"),"reopen and apply");
            for(int i=-3;i<4;i++) check(moved.equals(other.style.layout.resolve(i,start,area,24,24)),"geometry "+i);
            check(other.style.layout.resolve(1,start.translate(0,12),area,24,24).equals(moved.translate(0,12)),"wrapped response tracks row");
            var small=new Rect(3,3,155,90);
            check(other.style.layout.resolve(-2,start,small,24,24).equals(small),"position on smaller gui");
            try {lib.save("ТАВЕРНА №1",original,null);throw new AssertionError("implicit overwrite");}
            catch(java.nio.file.FileAlreadyExistsException expected) {}
            lib.save(e.name(),original,e.id());
            Files.writeString(dir.resolve(java.util.UUID.randomUUID()+".json"),"{");
            check(lib.list().size()==1 && lib.list().get(0).style().preset==DialogStyle.Preset.NORTH,"replace + malformed neighbor");
            lib.delete(e);
            check(lib.list().isEmpty() && other.style.toTag().equals(snapshot),"delete preserves dialog");
            System.out.println("Dialog library passed: drag, resize, bounds, 7 placements, reopen, reuse, replace, delete");
        } finally {
            try(var files=Files.list(dir)) {
                for(var file:files.toList()) Files.delete(file);
            }
            Files.delete(dir);
        }
    }
}
