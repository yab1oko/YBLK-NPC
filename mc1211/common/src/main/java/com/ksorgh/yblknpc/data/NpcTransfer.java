package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.dialog.*;
import com.ksorgh.yblknpc.entity.*;
import com.ksorgh.yblknpc.faction.*;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.quest.*;
import com.ksorgh.yblknpc.script.ScriptLibrary;
import com.ksorgh.yblknpc.spawn.NpcTemplates;
import com.ksorgh.yblknpc.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import java.io.IOException;
import java.util.*;

/** Portable creator bundles. IDs are preserved; importing explicitly replaces definitions with matching IDs. */
public final class NpcTransfer {
    public static final int MAX_BYTES=16*1024*1024;
    public static final String REQUEST="export_request",LIST="export_list";
    private NpcTransfer(){ }
    public static CompoundTag dependencies(MinecraftServer server){
        var tag=new CompoundTag();var dialogs=new ListTag();DialogManager.all(server).forEach(tree->dialogs.add(tree.save()));tag.put("Dialogs",dialogs);tag.put("Quests",QuestManager.get(server).save(new CompoundTag()).getList("Quests",Tag.TAG_COMPOUND));tag.put("Scripts",ScriptLibrary.get(server).save(new CompoundTag()).getList("Scripts",Tag.TAG_COMPOUND));tag.put("Factions",FactionManager.get(server).save(new CompoundTag()));return tag;
    }
    public static void validate(CompoundTag tag){
        String type=tag.getString("Type");if(!Set.of("npc","template","quests","scripts","factions").contains(type))throw new IllegalArgumentException("Unknown export type");
        ExportAssets.validate(tag);
        if(tag.getInt("Format")>2)throw new IllegalArgumentException("Unsupported export version");
        if((type.equals("npc")||type.equals("template"))&&!tag.getCompound("Data").contains(NpcEntity.TAG_NPC,Tag.TAG_COMPOUND))throw new IllegalArgumentException("Missing NPC data");
        validateDefinitions(tag.getCompound("Dependencies"));if(type.equals("quests")||type.equals("scripts"))validateDefinitions(tag);
        validateFactions(type.equals("factions")?tag:tag.getCompound("Dependencies").getCompound("Factions"));
    }
    private static void validateDefinitions(CompoundTag tag){
        if(tag.getList("Quests",10).size()>QuestManager.MAX_QUESTS||tag.getList("Scripts",10).size()>ScriptLibrary.MAX_SCRIPTS||tag.getList("Dialogs",10).size()>1024)throw new IllegalArgumentException("Too many definitions");
        for(var row:NbtUtil.getCompounds(tag,"Quests",QuestManager.MAX_QUESTS))if(!Quest.isValidId(Quest.load(row).id))throw new IllegalArgumentException("Invalid quest ID");
        for(var row:NbtUtil.getCompounds(tag,"Scripts",ScriptLibrary.MAX_SCRIPTS))if(!ScriptLibrary.isValidId(ScriptLibrary.Entry.load(row).id))throw new IllegalArgumentException("Invalid script ID");
        for(var row:NbtUtil.getCompounds(tag,"Dialogs",1024))if(!DialogTree.load(row).id.matches("[a-z0-9_\\-]{1,64}"))throw new IllegalArgumentException("Invalid dialog ID");
    }
    private static void validateFactions(CompoundTag tag){if(tag.getList("Factions",10).size()>512)throw new IllegalArgumentException("Too many factions");for(var row:NbtUtil.getCompounds(tag,"Factions",512))if(Faction.load(row)==null)throw new IllegalArgumentException("Invalid faction");}
    public static void install(MinecraftServer server,CompoundTag content){
        try{ExportAssets.install(content);}catch(IOException e){throw new IllegalArgumentException("Cannot install bundled assets",e);}
        if(content.contains("ModelPack"))server.getPlayerList().getPlayers().forEach(com.ksorgh.yblknpc.model.ModelSharing::sendCatalog);
        var tag=content.getCompound("Dependencies");for(var row:NbtUtil.getCompounds(tag,"Dialogs",1024))DialogManager.save(server,DialogTree.load(row));
        for(var row:NbtUtil.getCompounds(tag,"Quests",QuestManager.MAX_QUESTS))QuestManager.get(server).put(Quest.load(row));for(var row:NbtUtil.getCompounds(tag,"Scripts",ScriptLibrary.MAX_SCRIPTS))ScriptLibrary.get(server).put(ScriptLibrary.Entry.load(row));
        if(tag.contains("Factions"))FactionManager.get(server).importBundle(tag.getCompound("Factions"));
    }
    public static List<String> warnings(CompoundTag content){
        List<String> warnings=new ArrayList<>();var npc=content.getCompound("Data").getCompound(NpcEntity.TAG_NPC);var appearance=npc.getCompound("Appearance");
        if("ENTITY".equals(appearance.getString("Model"))){var id=ResourceLocation.tryParse(appearance.getString("EntityType"));if(id==null||!BuiltInRegistries.ENTITY_TYPE.containsKey(id))warnings.add("Entity: "+appearance.getString("EntityType"));}
        if(npc.getCompound("Magic").getBoolean("Enabled")&&!com.ksorgh.yblknpc.compat.CompatHooks.isLoaded("irons_spellbooks"))warnings.add("Iron's Spells 'n Spellbooks");
        if(com.ksorgh.yblknpc.compat.CompatHooks.isLoaded("irons_spellbooks"))warnings.addAll(com.ksorgh.yblknpc.compat.CompatHooks.missingSpells(npc.getCompound("Magic")));
        for(var phase:NbtUtil.getCompounds(npc.getCompound("Combat").getCompound("Boss"),"Phases",16))if(phase.getInt("MinionCount")>0){var id=ResourceLocation.tryParse(phase.getString("Minion"));if(id==null||!BuiltInRegistries.ENTITY_TYPE.containsKey(id))warnings.add("Entity: "+phase.getString("Minion"));}
        inspectItems(content,warnings,0);return warnings.stream().distinct().limit(32).toList();
    }
    private static void inspectItems(Tag value,List<String> warnings,int depth){if(depth>64||warnings.size()>64)return;if(value instanceof CompoundTag tag){if(tag.contains("id",Tag.TAG_STRING)&&(tag.contains("count",Tag.TAG_ANY_NUMERIC)||tag.contains("Count",Tag.TAG_ANY_NUMERIC))){var id=ResourceLocation.tryParse(tag.getString("id"));if(id==null||!BuiltInRegistries.ITEM.containsKey(id))warnings.add("Item: "+tag.getString("id"));}for(var key:tag.getAllKeys())if(!key.equals("NpcSNBT"))inspectItems(tag.get(key),warnings,depth+1);}else if(value instanceof ListTag list)for(var child:list)inspectItems(child,warnings,depth+1);else if(value instanceof StringTag string){String text=string.getAsString();if(text.length()<16384&&text.startsWith("{")&&text.contains("id:"))try{inspectItems(TagParser.parseTag(text),warnings,depth+1);}catch(com.mojang.brigadier.exceptions.CommandSyntaxException ignored){}}}
    public static int importFile(CommandSourceStack source,String name,boolean template){
        try{
            var content=NpcExport.read(source.getServer(),name);if(!NpcPermissions.canUseCommands(source,content)){source.sendFailure(Lang.msg("no_command_permission"));return 0;}String type=content.getString("Type");
            if(type.equals("npc")||type.equals("template")){
                var origin=NbtUtil.getPos(content,"Origin");if(origin==null)origin=BlockPos.ZERO;
                if(template){if(NpcTemplates.get(source.getServer()).add(content.getString("Name"),content.getString("Tab"),origin,content.getCompound("Data"))==null)throw new IOException("Template library is full");}
                else if(NpcTemplates.spawn(source.getLevel(),content.getCompound("Data"),origin,source.getPosition(),source.getRotation().y)==null)throw new IOException("NPC spawn was refused");
                install(source.getServer(),content);
            }else if(type.equals("factions"))FactionManager.get(source.getServer()).importBundle(content);
            else if(type.equals("quests"))for(var row:NbtUtil.getCompounds(content,"Quests",QuestManager.MAX_QUESTS))QuestManager.get(source.getServer()).put(Quest.load(row));
            else if(type.equals("scripts"))for(var row:NbtUtil.getCompounds(content,"Scripts",ScriptLibrary.MAX_SCRIPTS))ScriptLibrary.get(source.getServer()).put(ScriptLibrary.Entry.load(row));
            for(var warning:warnings(content))source.sendSuccess(()->Lang.gui("exports.missing",warning),false);source.sendSuccess(()->Lang.gui("exports.imported",name),true);return 1;
        }catch(IOException|RuntimeException e){source.sendFailure(Lang.gui("exports.failed",e.getMessage()));return 0;}
    }
    public static void init(){NbtTransfer.registerServer(REQUEST,(player,tag)->{
        if(!NpcPermissions.canEdit(player))return;
        try{String action=tag.getString("Action");String name=tag.getString("Name");
            if(action.equals("import")){importFile(player.createCommandSourceStack(),name,tag.getBoolean("Template"));}
            else if(action.equals("factions"))NpcExport.write(player.server,name,"factions",FactionManager.get(player.server).save(new CompoundTag()));
            else if(action.equals("npc")&&tag.hasUUID("Npc")){var entity=player.serverLevel().getEntity(tag.getUUID("Npc"));if(entity instanceof NpcEntity npc&&npc.distanceToSqr(player)<=16384){var content=new CompoundTag();content.putString("Name",npc.getName().getString());NbtUtil.putPos(content,"Origin",npc.blockPosition());content.put("Data",NpcTemplates.capture(npc));NpcExport.write(player.server,name,"npc",content);}}
            else if(action.equals("template")){var entry=NpcTemplates.get(player.server).template(tag.getString("Id"));if(entry!=null){var content=new CompoundTag();content.putString("Name",entry.name);content.putString("Tab",entry.tab);NbtUtil.putPos(content,"Origin",entry.origin);content.put("Data",entry.data.copy());NpcExport.write(player.server,name,"template",content);}}
            sendList(player);
        }catch(IOException|RuntimeException e){player.displayClientMessage(Lang.gui("exports.failed",e.getMessage()),false);}
    });}
    private static void sendList(ServerPlayer player){var tag=new CompoundTag();var files=new ListTag();for(var name:NpcExport.names(player.server))files.add(StringTag.valueOf(name));tag.put("Files",files);var npcs=new ListTag();for(var npc:player.serverLevel().getEntitiesOfClass(NpcEntity.class,player.getBoundingBox().inflate(128)).stream().limit(128).toList()){var row=new CompoundTag();row.putUUID("Uuid",npc.getUUID());row.putString("Name",npc.getName().getString());npcs.add(row);}tag.put("Npcs",npcs);var templates=new ListTag();for(var entry:NpcTemplates.get(player.server).all()){var row=new CompoundTag();row.putString("Id",entry.id);row.putString("Name",entry.name);templates.add(row);}tag.put("Templates",templates);NbtTransfer.sendToPlayer(player,LIST,tag);}
}
