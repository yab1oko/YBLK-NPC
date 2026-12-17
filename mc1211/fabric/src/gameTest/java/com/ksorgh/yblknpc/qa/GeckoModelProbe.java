package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.model.ModelLibrary;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.loading.json.typeadapter.KeyFramesAdapter;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;

final class GeckoModelProbe {
    static void check() {
        var files = new HashMap<String, byte[]>();
        for (String name : List.of("test.bbmodel", "model.json")) {
            try (var stream = GeckoModelProbe.class.getResourceAsStream("/model-fixture/" + name)) {
                if (stream == null) throw new AssertionError("Missing model fixture " + name);
                files.put(name, stream.readAllBytes());
            } catch (IOException e) {
                throw new AssertionError("Cannot load model fixture", e);
            }
        }
        var pack = ModelLibrary.pack("bb_test", files, ModelLibrary.HARD_LIMIT);
        var model = pack.model();
        var raw = KeyFramesAdapter.GEO_GSON.fromJson(model.geometry, Model.class);
        var baked = BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
        if (baked.topLevelBones().isEmpty()) throw new AssertionError("No baked geometry");
        var animations = KeyFramesAdapter.GEO_GSON.fromJson(model.animationJson.getAsJsonObject("animations"), BakedAnimations.class);
        for (String clip : model.animations.keySet()) {
            if (animations.getAnimation(clip) == null) throw new AssertionError("Missing GeckoLib clip " + clip);
        }
        var client = net.minecraft.client.Minecraft.getInstance();
        var npc = com.ksorgh.yblknpc.fabric.FabricNpcRegistry.NPC.create(client.level);
        if (npc == null) throw new AssertionError("NPC missing");
        var appearance = npc.appearance().copy();
        appearance.model = com.ksorgh.yblknpc.data.AppearanceData.Model.IMPORTED;
        appearance.importedModel = pack.id();
        npc.setAppearance(appearance);
        com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.preview(npc, com.ksorgh.yblknpc.data.ModelAnimationData.State.ATTACK);
        frame(npc, pack);
        npc.tickCount++;
        var first = frame(npc, pack);
        npc.tickCount += 8;
        var second = frame(npc, pack);
        if (first.isEmpty() || first.size() != second.size() || first.equals(second)) {
            throw new AssertionError("GeckoLib NPC attack did not move rendered vertices (" + first.size() + ")");
        }
        com.ksorgh.yblknpc.client.model.ModelAnimationPlayer.clearPreview(npc);
        System.out.println("PASS: GeckoLib NPC attack moved rendered vertices across frames");
        System.out.println("PASS: GeckoLib baked NPC fixture and " + model.animations.size() + " clips");
    }

    static java.util.List<Float> frame(com.ksorgh.yblknpc.entity.NpcEntity npc, ModelLibrary.Pack pack) {
        var format = com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY;
        try (var memory = new com.mojang.blaze3d.vertex.ByteBufferBuilder(4096)) {
            var buffer = new com.mojang.blaze3d.vertex.BufferBuilder(memory, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, format);
            com.ksorgh.yblknpc.compat.geckolib.GeckoImportedRenderer.render(npc, pack, 0, 0,
                    new com.mojang.blaze3d.vertex.PoseStack(), type -> buffer, 15728880);
            try (var rendered = buffer.buildOrThrow()) {
                var bytes = rendered.vertexBuffer().order(java.nio.ByteOrder.nativeOrder());
                var result = new java.util.ArrayList<Float>();
                for (int i = 0; i < rendered.drawState().vertexCount(); i++) {
                    int start = i * format.getVertexSize();
                    for (int xyz = 0; xyz < 3; xyz++) result.add(bytes.getFloat(start + xyz * Float.BYTES));
                }
                return result;
            }
        }
    }
}
