package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.client.model.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.ModelLibrary;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.loading.object.*;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.*;
import java.lang.ref.WeakReference;
import java.util.*;

/** Imports are baked through GeckoLib's real JSON adapters/factory, without a resource-pack reload or source mod. */
public final class GeckoImportedRenderer {
    private static final Map<String,GeoObjectRenderer<Scene>> RENDERERS=new HashMap<>();
    private static final Map<NpcEntity,Scene> SCENES=new WeakHashMap<>();
    private static long generation=-1;
    private GeckoImportedRenderer(){ }

    public static void render(NpcEntity npc,ModelLibrary.Pack pack,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        if(generation!=ClientModels.generation()){RENDERERS.clear();SCENES.clear();generation=ClientModels.generation();}
        var renderer=RENDERERS.computeIfAbsent(pack.hash(),ignored->new ImportedRenderer(new ImportedModel(pack)));
        Scene scene=SCENES.get(npc);
        if(scene==null||!scene.hash.equals(pack.hash())) {scene=new Scene(npc,pack.hash());SCENES.put(npc,scene);}
        scene.selection=ModelAnimationPlayer.select(npc,pack.model(),partial);scene.controller.selectionChanged();
        scene.texture=ClientModels.texture(pack,npc.appearance().texture);
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180-net.minecraft.util.Mth.rotLerp(partial,npc.yBodyRotO,npc.yBodyRot)));
        float scale=npc.appearance().scale*(float)com.ksorgh.yblknpc.model.ModelDefinition.number(pack.model().meta,"scale",1);
        pose.scale(scale,scale,scale);
        RenderType type=RenderType.entityCutoutNoCull(scene.texture);
        renderer.render(pose,scene,buffers,type,buffers.getBuffer(type),light);
        pose.popPose();
    }

    private static final class ImportedRenderer extends GeoObjectRenderer<Scene> {
        ImportedRenderer(ImportedModel model){super(model);}
        @Override public void preRender(PoseStack pose,Scene scene,BakedGeoModel model,MultiBufferSource buffers,
                VertexConsumer vertices,boolean rerender,float partial,int light,int overlay,float red,float green,float blue,float alpha){
            super.preRender(pose,scene,model,buffers,vertices,rerender,partial,light,overlay,red,green,blue,alpha);
            // GeoObjectRenderer centers block/item objects at (0.5, 0.51, 0.5). Entity geometry is already
            // relative to its feet; retaining that offset shifts the model outside the NPC hitbox and preview.
            pose.translate(-.5F,-.51F,-.5F);
        }
    }

    private static final class Scene implements GeoAnimatable {
        final WeakReference<NpcEntity> npc;final String hash;
        final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
        final GeckoModelBridge.SyncedController<Scene> controller;
        ModelAnimationPlayer.Selection selection;ResourceLocation texture;
        Scene(NpcEntity npc,String hash){this.npc=new WeakReference<>(npc);this.hash=hash;controller=new GeckoModelBridge.SyncedController<>(this,()->selection);}
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar registrar){registrar.add(controller);}
        @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
        @Override public double getTick(Object ignored){var entity=npc.get();return entity==null?0:entity.tickCount;}
    }

    private static final class ImportedModel extends GeoModel<Scene> {
        final BakedGeoModel baked;final BakedAnimations animations;final ResourceLocation geometry,animation;
        ImportedModel(ModelLibrary.Pack pack){
            Model raw=JsonUtil.GEO_GSON.fromJson(pack.model().geometry,Model.class);
            baked=BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(raw));
            // GeoModel.getBakedModel normally registers bones when switching cached models. Our in-memory
            // override must perform that step explicitly; returning geometry alone leaves the model motionless.
            getAnimationProcessor().setActiveModel(baked);
            // GeckoLib's BakedAnimationsAdapter consumes the inner animation-name map, not the file wrapper.
            animations=JsonUtil.GEO_GSON.fromJson(pack.model().animationJson.getAsJsonObject("animations"),BakedAnimations.class);
            geometry=ResourceLocation.fromNamespaceAndPath("yblk_npc","geo/imported/"+pack.id()+".geo.json");
            animation=ResourceLocation.fromNamespaceAndPath("yblk_npc","animations/imported/"+pack.id()+".animation.json");
        }
        @Override public ResourceLocation getModelResource(Scene scene){return geometry;}
        @Override public ResourceLocation getTextureResource(Scene scene){return scene.texture;}
        @Override public ResourceLocation getAnimationResource(Scene scene){return animation;}
        @Override public BakedGeoModel getBakedModel(ResourceLocation ignored){return baked;}
        @Override public software.bernie.geckolib.core.animation.Animation getAnimation(Scene scene,String name){return animations.getAnimation(name);}
    }
}
