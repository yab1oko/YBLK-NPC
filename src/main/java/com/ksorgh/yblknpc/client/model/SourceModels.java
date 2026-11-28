package com.ksorgh.yblknpc.client.model;

import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.data.AppearanceData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.client.render.DisguiseRenderer;
import com.ksorgh.yblknpc.model.ModelDefinition;
import net.minecraft.client.Minecraft;
import java.util.*;

/** Source mob model inspection is isolated behind the optional GeckoLib entry point. */
public final class SourceModels {
    public record Source(ModelDefinition model, List<String> controllers, String geometry, String texture, String animations) { }
    private static final Map<String,Source> SOURCES=new HashMap<>();
    private static final Set<String> FAILED=new HashSet<>();
    private SourceModels() { }
    public static void clear(){SOURCES.clear();FAILED.clear();if(CompatHooks.isLoaded(CompatHooks.GECKOLIB))com.ksorgh.yblknpc.compat.geckolib.GeckoProfileCapture.clear();}
    public static Source get(NpcEntity npc,AppearanceData data) {
        if(data.model==AppearanceData.Model.IMPORTED) {var pack=ClientModels.pack(data.importedModel);return pack==null?null:new Source(pack.model(),List.of(),"","","");}
        if(data.disguiseType()==null||!CompatHooks.isLoaded(CompatHooks.GECKOLIB))return null;
        String key=data.entityType+"|"+data.entityNbt;
        if(SOURCES.containsKey(key))return SOURCES.get(key);if(FAILED.contains(key))return null;
        try {
            var dummy=DisguiseRenderer.dummyFor(npc,data.disguiseType(),data.entityNbt);
            Source source=com.ksorgh.yblknpc.compat.geckolib.GeckoModelBridge.inspect(dummy);
            if(source!=null)SOURCES.put(key,source);else FAILED.add(key);
            return source;
        }catch(RuntimeException exception){FAILED.add(key);com.mojang.logging.LogUtils.getLogger().warn("Cannot inspect NPC Geo model {}",key,exception);return null;}
    }
}
