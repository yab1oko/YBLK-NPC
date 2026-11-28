package com.ksorgh.yblknpc.compat.geckolib;

import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.model.ModelDefinition;
import com.mojang.logging.LogUtils;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraftforge.fml.ModList;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import java.nio.file.*;
import java.util.*;

/** Server owns hit timing. A source dummy registers goals/controllers but is NEVER added or ticked. */
public final class GeckoServerProfiles {
    private static final Map<String,ModelAnimationProfile> FALLBACK=new java.util.concurrent.ConcurrentHashMap<>();
    private GeckoServerProfiles(){ }

    public static void capture(NpcEntity npc,AppearanceData data){
        if(data.model!=AppearanceData.Model.ENTITY||data.disguiseType()==null||data.entityType.startsWith("minecraft:"))return;
        LivingEntity dummy=null;
        try{
            if(!(data.disguiseType().create(npc.level()) instanceof LivingEntity created)||!(created instanceof GeoAnimatable geo))return;
            dummy=created;if(!data.entityNbt.isBlank()){var tag=dummy.saveWithoutId(new CompoundTag());tag.merge(TagParser.parseTag(data.entityNbt));dummy.load(tag);}
            boolean legacy=!data.profile.hasClips(data);
            if(legacy){
                String key=data.entityType+"|"+data.entityNbt;var cached=FALLBACK.get(key);
                if(cached==null){cached=resources(data,dummy,geo);FALLBACK.put(key,cached);}
                data.profile.load(cached.toTag());
            }
            if(!data.profile.hasClips(data))return;
            var serverAnimations=animationResources(data);
            // Older saved profiles stopped collecting names after discovering the first native
            // controller. Fill the remaining real attack clips, preserving registered metadata.
            for (var name : data.profile.animations) {
                if (data.profile.attacks.size() >= 512) break;
                if (!GeckoProfileNames.attack(name) || data.profile.attacks.stream().anyMatch(a -> a.animation().equals(name))) continue;
                var clip = serverAnimations.get(name);
                if (clip == null) continue;
                int duration = Math.max(1, Math.min(1200, (int)Math.ceil(clip.seconds()*20)));
                int hit = Math.max(0, Math.min(duration-1, (int)Math.round(clip.hitSeconds()*20)));
                data.profile.attacks.add(new ModelAnimationProfile.Attack(name, "", "", "nameFallback", duration, hit, List.of()));
            }
            reconcileTriggers(data.profile, geo, dummy.getId());
            var attacks=new ArrayList<ModelAnimationProfile.Attack>();
            for(var attack:data.profile.attacks){
                var animation=serverAnimations.get(attack.animation());
                int sourceDuration=animation==null?attack.duration():Math.max(1,Math.min(1200,(int)Math.ceil(animation.seconds()*20)));
                int marker=animation==null?attack.hit():(int)Math.round(animation.hitSeconds()*20);
                var timing=GeckoSourceTiming.inspect(dummy,sourceDuration);
                int hit=timing.hit()<0?Math.min(timing.duration()-1,marker):timing.hit();int duration=Math.max(timing.duration(),hit+1);
                String mechanism=attack.mechanism().split("/",2)[0]+"/"+timing.evidence();
                attacks.add(new ModelAnimationProfile.Attack(attack.animation(),attack.controller(),attack.trigger(),mechanism,duration,hit,attack.signals()));
            }
            data.profile.attacks.clear();data.profile.attacks.addAll(attacks);
            // Bugfix 6/7 autoMap enabled timedAttacks as a derived default. Migrate only that exact
            // auto-generated combination; explicit hit ticks, overrides and MAPPED mode remain untouched.
            if(legacy&&!attacks.isEmpty()&&data.animations.mode==ModelAnimationData.Mode.AUTO&&data.animations.timedAttacks
                    &&data.animations.hitTick<0&&!data.animations.overrides.contains(ModelAnimationData.State.ATTACK)){
                var original=serverAnimations.get(attacks.get(0).animation());
                if(original!=null&&data.animations.attackTicks==(int)Math.ceil(original.seconds()*20)
                        &&data.animations.discoveredHitTick==Math.min(data.animations.attackTicks-1,(int)Math.round(original.hitSeconds()*20)))data.animations.timedAttacks=false;
            }
            if(Boolean.getBoolean("yblk_npc.animationDiagnostics"))LogUtils.getLogger().info("[NPC-GEO-SERVER] type={} attacks={}",data.entityType,attacks);
            var physical=GeckoSourcePhysics.capture(dummy);physical.cooldown=Math.max(20,attacks.stream().mapToInt(ModelAnimationProfile.Attack::duration).max().orElse(20));data.profile.physical=physical.toTag();
        }catch(Exception failure){LogUtils.getLogger().warn("Server Geo profile capture failed for {}; keeping bounded animation fallback",data.entityType,failure);}
        finally{if(dummy!=null)dummy.discard();}
    }

    /** A world can contain a pre-profile disguise or an old filename-only capture without a trigger name. */
    private static void reconcileTriggers(ModelAnimationProfile profile, GeoAnimatable entity, long instance) {
        var manager = entity.getAnimatableInstanceCache().getManagerForId(instance);
        var registrations = new HashMap<String, CompoundTag>();
        profile.triggers.clear();
        for (var controller : manager.getAnimationControllers().values()) {
            for (var registration : GeckoTriggers.registered(controller).entrySet()) {
                for (var stage : registration.getValue().getAnimationStages()) {
                    var trigger = GeckoTriggers.describe(controller.getName(), registration.getKey(), stage);
                    if (profile.triggers.size() < 128) profile.triggers.add(trigger);
                    registrations.merge(stage.animationName(), trigger, (a, b) ->
                            !a.getBoolean("PlayOnce") && b.getBoolean("PlayOnce") ? b : a);
                }
            }
        }
        profile.attacks.replaceAll(attack -> {
            var trigger = registrations.get(attack.animation());
            if (trigger == null || !attack.trigger().isEmpty()) return attack;
            return new ModelAnimationProfile.Attack(attack.animation(), trigger.getString("Controller"),
                    trigger.getString("Trigger"), "triggerAnim", attack.duration(), attack.hit(), attack.signals());
        });
        profile.orderAttacks();
    }

    /** Missing/legacy profile: inspect real mod assets; the client reconciles with its actual renderer resources. */
    private static ModelAnimationProfile resources(AppearanceData data,LivingEntity dummy,GeoAnimatable geo) throws java.io.IOException {
        var profile=new ModelAnimationProfile();profile.type=data.entityType;profile.variant=data.entityNbt;
        profile.controllers.addAll(geo.getAnimatableInstanceCache().getManagerForId(dummy.getId()).getAnimationControllers().keySet());
        var id=ResourceLocation.tryParse(data.entityType);if(id==null)return profile;
        var mod=ModList.get().getModFileById(id.getNamespace());if(mod==null)return profile;
        var root=mod.getFile().findResource("assets",id.getNamespace(),"animations");if(!Files.isDirectory(root))return profile;
        List<Path> candidates;try(var paths=Files.walk(root,6)){candidates=paths.filter(f->f.toString().endsWith(".json")).limit(4096).sorted(Comparator.comparingInt((Path p)->score(id.getPath(),root.relativize(p).toString())).reversed()).toList();}
        for(var file:candidates){
            if(score(id.getPath(),root.relativize(file).toString())<=0)continue;
            if(Files.size(file)>3*1024*1024)continue;var json=ModelDefinition.json(Files.readAllBytes(file));var entries=ModelDefinition.object(json,"animations");
            for(var entry:entries.entrySet()){
                if(profile.animations.size()<512)profile.animations.add(entry.getKey());
                if(!GeckoProfileNames.attack(entry.getKey())||profile.attacks.size()>=512)continue;
                var animation=ModelDefinition.describeAnimation(entry.getKey(),entry.getValue().getAsJsonObject());int duration=Math.max(1,Math.min(1200,(int)Math.ceil(animation.seconds()*20)));
                int hit=Math.max(0,Math.min(duration-1,(int)Math.round(animation.hitSeconds()*20)));
                profile.attacks.add(new ModelAnimationProfile.Attack(entry.getKey(),"","","nameFallback/animation-marker-or-midpoint",duration,hit,List.of()));
            }
            if(!profile.attacks.isEmpty()){profile.resource=id.getNamespace()+":animations/"+root.relativize(file).toString().replace('\\','/');break;}
            profile.animations.clear();
        }
        return profile;
    }
    private static Map<String,ModelDefinition.Animation> animationResources(AppearanceData data) throws java.io.IOException {
        var resource=ResourceLocation.tryParse(data.profile.resource);var type=ResourceLocation.tryParse(data.entityType);
        if(resource==null||type==null||!resource.getNamespace().equals(type.getNamespace())||!resource.getPath().matches("animations/[a-z0-9_./-]+\\.json")||resource.getPath().contains(".."))return Map.of();
        var mod=ModList.get().getModFileById(resource.getNamespace());if(mod==null)return Map.of();
        var path=mod.getFile().findResource("assets",resource.getNamespace(),resource.getPath());if(!Files.isRegularFile(path)||Files.size(path)>3*1024*1024)return Map.of();
        var result=new HashMap<String,ModelDefinition.Animation>();var entries=ModelDefinition.object(ModelDefinition.json(Files.readAllBytes(path)),"animations");
        for(var entry:entries.entrySet())if(result.size()<512)result.put(entry.getKey(),ModelDefinition.describeAnimation(entry.getKey(),entry.getValue().getAsJsonObject()));
        return result;
    }
    private static int score(String type,String path){String clean=path.toLowerCase(Locale.ROOT).replace('\\','/');int score=0;for(String word:type.split("_"))if(word.length()>2&&clean.contains(word))score+=word.length();return score;}
}
