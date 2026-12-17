package com.ksorgh.yblknpc.client.model;

import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import java.util.*;

/** Optional GeckoLib renderer with a built-in fallback; broken external assets never crash the NPC renderer. */
public final class ImportedModelRenderer {
    private static final Set<String> FAILED=new HashSet<>();
    private static long generation=-1;
    private ImportedModelRenderer(){ }
    public static boolean render(NpcEntity npc,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var pack=ClientModels.pack(npc.appearance().importedModel);if(pack==null)return false;
        if(generation!=ClientModels.generation()){FAILED.clear();generation=ClientModels.generation();}
        if(CompatHooks.isLoaded(CompatHooks.GECKOLIB)&&!FAILED.contains(pack.hash())) {
            PoseStack local=new PoseStack();local.last().pose().set(pose.last().pose());local.last().normal().set(pose.last().normal());
            try{com.ksorgh.yblknpc.compat.geckolib.GeckoImportedRenderer.render(npc,pack,yaw,partial,local,buffers,light);return true;}
            catch(RuntimeException exception){FAILED.add(pack.hash());com.mojang.logging.LogUtils.getLogger().warn("GeckoLib rejected imported model {}; using built-in Bedrock renderer",pack.id(),exception);}
        }
        try{BedrockRenderer.render(npc,pack,yaw,partial,pose,buffers,light);return true;}
        catch(RuntimeException exception){if(FAILED.add("builtin:"+pack.hash()))com.mojang.logging.LogUtils.getLogger().warn("Invalid imported model {}",pack.id(),exception);return false;}
    }
}
