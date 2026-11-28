package com.ksorgh.yblknpc.model;

import com.google.gson.*;
import com.ksorgh.yblknpc.data.ModelAnimationData.State;
import java.nio.file.*;
import java.util.*;

/** Format, keyframe, migration and package-validation regressions without starting the game. */
public final class ModelsTest {
    private static int checks;
    public static void main(String[] args)throws Exception{
        AttackAnimationsTest.run();
        Map<String,byte[]> files=new TreeMap<>();
        try(var paths=Files.list(Path.of("src/test/resources/model-fixture"))){for(Path p:paths.filter(Files::isRegularFile).toList())files.put(p.getFileName().toString(),Files.readAllBytes(p));}
        var model=ModelLibrary.pack("bb_test",files,ModelLibrary.HARD_LIMIT).model();
        check(model.bones.size()==3,"BB hierarchy");check(model.animations.size()==9,"BB animations");
        check(model.textureWidth==32&&model.textureHeight==16,"embedded texture atlas");
        check(model.guess(State.ATTACK).equals("animation.test.attack"),"attack mapping");check(model.guess(State.RUN).equals("animation.test.run"),"run mapping");
        sourceClips(model);
        check(model.textures.size()==1,"single atlas");ModelDefinition.validatePng(model.textures.values().iterator().next());checks++;
        Map<String,byte[]> geo=new TreeMap<>();geo.put("test.geo.json",model.geometry.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));geo.put("test.animation.json",model.animationJson.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));geo.putAll(model.textures);
        var imported=ModelLibrary.pack("geo_test",geo,ModelLibrary.HARD_LIMIT);check(imported.model().animations.size()==9,"geo import");
        JsonObject legacyRoot=new JsonObject(),legacyGeometry=new JsonObject();legacyGeometry.addProperty("texturewidth",32);legacyGeometry.addProperty("textureheight",16);legacyGeometry.add("bones",model.geometry.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().get("bones"));legacyRoot.add("geometry.legacy",legacyGeometry);
        var legacyFiles=new TreeMap<>(geo);legacyFiles.put("test.geo.json",legacyRoot.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));check(ModelLibrary.pack("legacy",legacyFiles,ModelLibrary.HARD_LIMIT).model().bones.size()==3,"legacy Bedrock geometry");
        check(ModelLibrary.pack("geo_test",geo,ModelLibrary.HARD_LIMIT).hash().equals(imported.hash()),"stable checksum");
        geo.put("../bad.png",new byte[1]);reject(()->ModelLibrary.pack("geo_test",geo,ModelLibrary.HARD_LIMIT),"unsafe path");geo.remove("../bad.png");
        reject(()->ModelLibrary.pack("UPPER",geo,ModelLibrary.HARD_LIMIT),"invalid ID");reject(()->ModelLibrary.pack("geo_test",geo,10),"size limit");
        reject(()->ModelDefinition.json("{bad".getBytes()),"invalid JSON");reject(()->ModelDefinition.validatePng(new byte[24]),"invalid PNG");
        reject(()->ModelDefinition.validatePng(Arrays.copyOf(model.textures.values().iterator().next(),24)),"truncated PNG with valid header");
        check(model.guess(State.RANGED).equals("animation.test.ranged"),"ranged mapping");
        JsonObject cyclic=model.geometry.deepCopy();cyclic.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones").get(0).getAsJsonObject().addProperty("parent","body");
        reject(()->ModelDefinition.source("cycle",cyclic,model.animationJson),"bone cycle");
        var context=new AnimationCurves.Context(.25,2,5);
        check(close(AnimationCurves.evaluate("math.sin(query.anim_time * 360) * query.modified_move_speed",context),2),"Molang math");
        check(close(AnimationCurves.evaluate("math.clamp(5,0,2)",context),2),"Molang clamp");
        var linear=new AnimationCurves.Curve(JsonParser.parseString("{\"0\":[0,0,0],\"1\":[2,4,6]}"),0);check(close(linear.sample(.5,context)[1],2),"linear");
        var smooth=new AnimationCurves.Curve(JsonParser.parseString("{\"0\":[0,0,0],\"1\":{\"post\":[1,0,0],\"lerp_mode\":\"catmullrom\"},\"2\":[4,0,0],\"3\":[9,0,0]}"),0);check(close(smooth.sample(1.5,context)[0],2.25),"Catmull-Rom");
        var split=new AnimationCurves.Curve(JsonParser.parseString("{\"0\":{\"pre\":[0,0,0],\"post\":[2,0,0]},\"1\":{\"pre\":[4,0,0],\"post\":[6,0,0]}}"),0);check(close(split.sample(.5,context)[0],3),"pre/post");
        JsonObject animations=model.animationJson.deepCopy(),timeline=new JsonObject();timeline.addProperty("0.2","hit");animations.getAsJsonObject("animations").getAsJsonObject("animation.test.attack").add("timeline",timeline);
        check(close(ModelDefinition.source("marker",model.geometry,animations).animations.get("animation.test.attack").hitSeconds(),.2),"hit marker");
        check(close(model.animations.get("animation.test.attack").hitSeconds(),.5),"half-duration default");
        var data=new com.ksorgh.yblknpc.data.AppearanceData();data.model=com.ksorgh.yblknpc.data.AppearanceData.Model.IMPORTED;data.importedModel="bb_test";data.animations.mappings.put(State.ATTACK,"animation.test.attack");data.animations.hitTick=4;
        data.animations.overrides.add(State.ATTACK);var loaded=data.copy();check(loaded.model==data.model&&loaded.importedModel.equals("bb_test")&&loaded.animations.hitTick==4&&loaded.animations.mappings.equals(data.animations.mappings)&&loaded.animations.overrides.equals(data.animations.overrides),"mapping NBT round trip");
        data.animations.nativeHitTick=8;data.animations.nativeAttackTicks=40;data.animations.wardenSonicBoom=true;
        loaded=data.copy();check(loaded.animations.nativeHitTick==8&&loaded.animations.nativeAttackTicks==40&&loaded.animations.wardenSonicBoom,"native animation settings NBT");
        var legacy=new com.ksorgh.yblknpc.data.AppearanceData();legacy.load(new net.minecraft.nbt.CompoundTag());check(!legacy.mob.enabled&&legacy.model==com.ksorgh.yblknpc.data.AppearanceData.Model.STEVE&&legacy.animations.nativeHitTick==-1&&legacy.animations.nativeAttackTicks==0&&!legacy.animations.wardenSonicBoom,"legacy migration");
        System.out.println("Model regression checks passed: "+checks);
    }
    private static boolean close(double a,double b){return Math.abs(a-b)<1E-6;}
    private static void sourceClips(ModelDefinition fixture) {
        var entries = new JsonObject();
        for (var name : List.of("move_backward", "move", "SM-MOVE-FORWARD", "move_forward", "attack_double",
                "attack_2", "attack1", "idle_combat", "sphere_mode_idle", "animation.attackmob.stand")) entries.add(name, new JsonObject());
        var animationFile = new JsonObject();
        animationFile.add("animations", entries);
        var source = ModelDefinition.source("test", fixture.geometry, animationFile);
        check(source.guess(State.WALK).equals("move_forward"), "forward wins over reverse and generic move regardless of JSON order");
        check(source.guess(State.RUN).equals("move_forward"), "run falls back to the selected walk");
        check(source.guess(State.ATTACK).equals("attack1"), "numbered primary attack wins over alternate");
        check(source.guess(State.IDLE).equals("idle_combat"), "compound idle");
        var settings = new com.ksorgh.yblknpc.data.ModelAnimationData();
        settings.mode = com.ksorgh.yblknpc.data.ModelAnimationData.Mode.ORIGINAL;
        settings.overrides.add(State.WALK);
        settings.mappings.put(State.WALK, "SM-MOVE-FORWARD");
        check(com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.mapped(settings, source, State.WALK).equals("SM-MOVE-FORWARD"), "explicit original-mode override");
        settings.mappings.put(State.WALK, "removed_clip");
        check(com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.mapped(settings, source, State.WALK).equals("move_forward"), "missing saved clip resolves to Auto");
        settings.mode = com.ksorgh.yblknpc.data.ModelAnimationData.Mode.AUTO;
        settings.overrides.clear();
        settings.mappings.put(State.WALK, "animation.test.attack");
        check(com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.mapped(settings, fixture, State.WALK).equals("animation.test.attack")
                && com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.hasOverride(settings, fixture, State.WALK), "imported legacy selection remains visible and active");
        settings.mappings.put(State.WALK, "-");
        check(com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.mapped(settings, fixture, State.WALK).isEmpty()
                && com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.hasOverride(settings, fixture, State.WALK), "imported legacy None remains selected");
    }
    private static void check(boolean value,String label){if(!value)throw new AssertionError(label);checks++;}
    private static void reject(Runnable action,String label){try{action.run();throw new AssertionError(label);}catch(IllegalArgumentException expected){checks++;}}
}
