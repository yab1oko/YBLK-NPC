package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.compat.irons.SpellcastingNpc;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Loaded only by the optional client scenario. Checks real Iron packets and registered animation keyframes. */
final class Bugfix8FullMagicClientChecks {
    private static volatile int id=-1;private static volatile LivingEntity victim;private static volatile float health;private static boolean sawCast,sawAnimation,sawPose;
    static void spawn(ServerPlayer player){var npc=(SpellcastingNpc)ModEntities.NPC.get().create(player.level());npc.moveTo(player.getX()+3,player.getY()+12,player.getZ()+4,0,0);npc.setNoGravity(true);npc.setTransient(true);npc.spawnData().respawn=false;var faction=new FactionData();faction.faction=com.ksorgh.yblknpc.faction.Faction.FRIENDLY;npc.setFactionData(faction);npc.setInvulnerable(true);victim=EntityType.HUSK.create(player.level());victim.moveTo(npc.getX(),npc.getY(),npc.getZ()+8,0,0);victim.setNoGravity(true);((Mob)victim).setNoAi(true);victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);victim.setHealth(1000);health=1000;player.server.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);for(var pos:net.minecraft.core.BlockPos.betweenClosed(npc.blockPosition().offset(-1,0,-1),victim.blockPosition().offset(1,3,1)))player.serverLevel().setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());player.serverLevel().addFreshEntity(victim);var magic=new MagicConfigData();magic.enabled=true;magic.maxMana=1000;magic.regeneration=10;magic.spells.add(new MagicConfigData.Spell());npc.setMagic(magic);npc.getMagicData().setMana(1000);var combat=npc.combat().copy();combat.role.preset(CombatRoleData.Kind.MAGE);npc.setCombat(combat);npc.setTarget(victim);player.serverLevel().addFreshEntity(npc);id=npc.getId();}
    static void observe()throws Exception{var mc=Minecraft.getInstance();if(mc.level==null||!(mc.level.getEntity(id) instanceof SpellcastingNpc npc))return;if(npc.isCasting())sawCast=true;var field=com.ksorgh.yblknpc.compat.irons.client.NpcSpellAnimations.class.getDeclaredField("PLAYING");field.setAccessible(true);if(((java.util.Map<?,?>)field.get(null)).containsKey(npc)){sawCast=true;sawAnimation=true;var model=new com.ksorgh.yblknpc.client.render.NpcPlayerModel(mc.getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER),false);model.setupAnim(npc,0,0,npc.tickCount+.5F,0,0);if(Math.abs(model.rightArm.xRot)>.3||Math.abs(model.leftArm.xRot)>.3)sawPose=true;}}
    static void verify(){if(!sawCast)throw new AssertionError("Iron casting packet not observed; NPC="+id+" victim="+(victim==null?"null":victim.isAlive()+"/"+victim.getHealth()));if(!sawAnimation)throw new AssertionError("Iron registered animation not observed");if(!sawPose)throw new AssertionError("Iron keyframes did not move NPC arms");if(victim==null||victim.getHealth()>=health)throw new AssertionError("Client scenario Iron spell caused no damage");}
    static void clean(){var mc=Minecraft.getInstance();var server=mc.getSingleplayerServer();if(server==null)return;for(var level:server.getAllLevels()){var npc=level.getEntity(id);if(npc!=null)npc.discard();}if(victim!=null)victim.discard();}
}
