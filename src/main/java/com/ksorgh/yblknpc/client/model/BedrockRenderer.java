package com.ksorgh.yblknpc.client.model;

import com.google.gson.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import java.util.*;
import static com.ksorgh.yblknpc.model.ModelDefinition.*;

/** Built-in cube/bone renderer: independent from GeckoLib, using the same source keyframes and NPC timeline. */
public final class BedrockRenderer {
    private record Channels(AnimationCurves.Curve rotation,AnimationCurves.Curve position,AnimationCurves.Curve scale) { }
    private static final Map<String,Map<String,Map<String,Channels>>> CURVES=new HashMap<>();
    private BedrockRenderer(){ }
    public static void clear(){CURVES.clear();}

    public static void render(NpcEntity npc,ModelLibrary.Pack pack,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var definition=pack.model();var selection=ModelAnimationPlayer.select(npc,definition,partial);
        var animations=CURVES.computeIfAbsent(pack.hash(),ignored->bake(definition));
        var channels=animations.getOrDefault(selection.name(),Map.of());
        VertexConsumer vertices=buffers.getBuffer(RenderType.entityCutoutNoCull(ClientModels.texture(pack,npc.appearance().texture)));
        int overlay=OverlayTexture.pack(OverlayTexture.u(0),OverlayTexture.v(npc.hurtTime>0||npc.deathTime>0));
        pose.pushPose();pose.mulPose(Axis.YP.rotationDegrees(180-net.minecraft.util.Mth.rotLerp(partial,npc.yBodyRotO,npc.yBodyRot)));
        float scale=npc.appearance().scale*(float)number(definition.meta,"scale",1);pose.scale(scale,scale,scale);
        AnimationCurves.Context context=new AnimationCurves.Context(selection.seconds(),selection.speed(),(npc.tickCount+partial)/20.0);
        for(JsonObject bone:definition.bones)if(string(bone,"parent","").isEmpty())bone(bone,new double[3],definition,channels,context,selection.seconds(),pose,vertices,light,overlay,0);
        pose.popPose();
    }

    private static Map<String,Map<String,Channels>> bake(ModelDefinition definition){
        Map<String,Map<String,Channels>> result=new HashMap<>();
        definition.animations.forEach((name,animation)->{
            Map<String,Channels> bones=new HashMap<>();
            object(animation.json(),"bones").entrySet().forEach(entry->{JsonObject value=entry.getValue().getAsJsonObject();bones.put(entry.getKey(),new Channels(new AnimationCurves.Curve(value.get("rotation"),0),new AnimationCurves.Curve(value.get("position"),0),new AnimationCurves.Curve(value.get("scale"),1)));});
            result.put(name,bones);
        });return result;
    }

    private static void bone(JsonObject bone,double[] parent,ModelDefinition model,Map<String,Channels> animation,AnimationCurves.Context context,double time,PoseStack pose,VertexConsumer vertices,int light,int overlay,int depth){
        if(depth>64)return;String name=string(bone,"name","");double[] pivot=vec(bone.get("pivot"),0);Channels channels=animation.get(name);
        double[] move=channels==null?new double[3]:channels.position.sample(time,context);
        double[] rotation=vec(bone.get("rotation"),0),animated=channels==null?new double[3]:channels.rotation.sample(time,context);
        double[] scale=channels==null?new double[]{1,1,1}:channels.scale.sample(time,context);
        pose.pushPose();pose.translate((-pivot[0]+parent[0]-move[0])/16,(pivot[1]-parent[1]+move[1])/16,(pivot[2]-parent[2]+move[2])/16);
        rotate(pose,new double[]{rotation[0]+animated[0],rotation[1]+animated[1],rotation[2]+animated[2]});
        pose.scale((float)scale[0],(float)scale[1],(float)scale[2]);
        if(bone.has("cubes"))for(JsonElement element:bone.getAsJsonArray("cubes"))cube(element.getAsJsonObject(),bone,pivot,model,pose,vertices,light,overlay);
        for(JsonObject child:model.bones)if(string(child,"parent","").equals(name))bone(child,pivot,model,animation,context,time,pose,vertices,light,overlay,depth+1);
        pose.popPose();
    }

    private static void cube(JsonObject cube,JsonObject bone,double[] pivot,ModelDefinition model,PoseStack pose,VertexConsumer vertices,int light,int overlay){
        double[] origin=vec(cube.get("origin"),0),size=vec(cube.get("size"),0),cp=cube.has("pivot")?vec(cube.get("pivot"),0):pivot;
        double inflate=number(cube,"inflate",number(bone,"inflate",0));
        pose.pushPose();pose.translate((-cp[0]+pivot[0])/16,(cp[1]-pivot[1])/16,(cp[2]-pivot[2])/16);rotate(pose,vec(cube.get("rotation"),0));
        float x0=(float)(-origin[0]-size[0]+cp[0]-inflate)/16,x1=(float)(-origin[0]+cp[0]+inflate)/16;
        float y0=(float)(origin[1]-cp[1]-inflate)/16,y1=(float)(origin[1]+size[1]-cp[1]+inflate)/16;
        float z0=(float)(origin[2]-cp[2]-inflate)/16,z1=(float)(origin[2]+size[2]-cp[2]+inflate)/16;
        Map<String,float[][]> faces=new LinkedHashMap<>();
        faces.put("north",new float[][]{{x1,y0,z0},{x0,y0,z0},{x0,y1,z0},{x1,y1,z0}});
        faces.put("south",new float[][]{{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}});
        faces.put("east",new float[][]{{x0,y0,z0},{x0,y0,z1},{x0,y1,z1},{x0,y1,z0}});
        faces.put("west",new float[][]{{x1,y0,z1},{x1,y0,z0},{x1,y1,z0},{x1,y1,z1}});
        faces.put("up",new float[][]{{x0,y1,z0},{x0,y1,z1},{x1,y1,z1},{x1,y1,z0}});
        faces.put("down",new float[][]{{x0,y0,z1},{x0,y0,z0},{x1,y0,z0},{x1,y0,z1}});
        JsonElement uv=cube.get("uv");boolean mirror=cube.has("mirror")?cube.get("mirror").getAsBoolean():bone.has("mirror")&&bone.get("mirror").getAsBoolean();
        for(var face:faces.entrySet()){
            float[] box;int turns=0;
            if(uv!=null&&uv.isJsonObject()) {
                JsonObject entry=object(uv.getAsJsonObject(),face.getKey());if(entry.size()==0)continue;
                double[] start=vec(entry.get("uv"),0),extent=entry.has("uv_size")?vec(entry.get("uv_size"),0):faceSize(face.getKey(),size);
                box=new float[]{(float)start[0],(float)start[1],(float)(start[0]+extent[0]),(float)(start[1]+extent[1])};turns=(int)number(entry,"uv_rotation",0)/90;
            }else box=boxUv(uv,face.getKey(),size);
            if(mirror){float tmp=box[0];box[0]=box[2];box[2]=tmp;}
            quad(pose,vertices,face.getValue(),box,model.textureWidth,model.textureHeight,turns,light,overlay);
        }
        pose.popPose();
    }

    private static void quad(PoseStack pose,VertexConsumer out,float[][] p,float[] uv,int tw,int th,int turns,int light,int overlay){
        float ax=p[1][0]-p[0][0],ay=p[1][1]-p[0][1],az=p[1][2]-p[0][2],bx=p[2][0]-p[1][0],by=p[2][1]-p[1][1],bz=p[2][2]-p[1][2];
        org.joml.Vector3f normal=new org.joml.Vector3f(ay*bz-az*by,az*bx-ax*bz,ax*by-ay*bx);if(normal.lengthSquared()>0)normal.normalize();
        float[][] coords={{uv[0]/tw,uv[3]/th},{uv[2]/tw,uv[3]/th},{uv[2]/tw,uv[1]/th},{uv[0]/tw,uv[1]/th}};
        for(int i=0;i<4;i++){float[] tex=coords[Math.floorMod(i+turns,4)];out.vertex(pose.last().pose(),p[i][0],p[i][1],p[i][2]).color(255,255,255,255).uv(tex[0],tex[1]).overlayCoords(overlay).uv2(light).normal(pose.last().normal(),normal.x,normal.y,normal.z).endVertex();}
    }
    private static double[] faceSize(String face,double[] size){return switch(face){case "up","down"->new double[]{size[0],size[2],0};case "east","west"->new double[]{size[2],size[1],0};default->new double[]{size[0],size[1],0};};}
    private static float[] boxUv(JsonElement uv,String face,double[] size){
        double[] at=vec(uv,0);float u=(float)at[0],v=(float)at[1],x=(float)size[0],y=(float)size[1],z=(float)size[2];
        return switch(face){case "west"->new float[]{u,v+z,u+z,v+z+y};case "north"->new float[]{u+z,v+z,u+z+x,v+z+y};case "east"->new float[]{u+z+x,v+z,u+z+x+z,v+z+y};case "south"->new float[]{u+z+x+z,v+z,u+z+x+z+x,v+z+y};case "up"->new float[]{u+z,v,u+z+x,v+z};default->new float[]{u+z+x,v,u+z+2*x,v+z};};
    }
    private static void rotate(PoseStack pose,double[] rotation){pose.mulPose(Axis.ZP.rotationDegrees((float)rotation[2]));pose.mulPose(Axis.YP.rotationDegrees((float)-rotation[1]));pose.mulPose(Axis.XP.rotationDegrees((float)-rotation[0]));}
    private static double[] vec(JsonElement array,double fallback){return AnimationCurves.vector(array,new AnimationCurves.Context(0,0,0),fallback);}
}
