package com.ksorgh.yblknpc.compat.irons.client;

import com.ksorgh.yblknpc.compat.irons.SpellcastingNpc;
import com.ksorgh.yblknpc.entity.NpcEntity;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import java.util.*;

/** Plays Iron's registered player keyframes on the NPC's humanoid model; no animation assets are copied. */
public final class NpcSpellAnimations {
    private record Animation(KeyframeAnimationPlayer player,boolean finishing) { }
    private static final Map<NpcEntity,Animation> PLAYING=new WeakHashMap<>();
    public static void begin(SpellcastingNpc npc,AbstractSpell spell,boolean finish){var holder=finish?spell.getCastFinishAnimation():spell.getCastStartAnimation();holder.getForPlayer().ifPresent(id->{if(PlayerAnimationRegistry.getAnimation(id) instanceof dev.kosmx.playerAnim.core.data.KeyframeAnimation animation)PLAYING.put(npc,new Animation(new KeyframeAnimationPlayer(animation){@Override public FirstPersonMode getFirstPersonMode(float partial){return FirstPersonMode.THIRD_PERSON_MODEL;}},finish||spell.getCastType()==io.redspace.ironsspellbooks.api.spells.CastType.INSTANT));});}
    public static void tick(NpcEntity npc){var animation=PLAYING.get(npc);if(animation==null)return;animation.player.tick();if(!animation.player.isActive()||npc instanceof SpellcastingNpc caster&&!caster.isCasting()&&!animation.finishing)PLAYING.remove(npc);}
    public static void apply(NpcEntity npc,PlayerModel<NpcEntity> model,float partial){var animation=PLAYING.get(npc);if(animation==null)return;var player=animation.player;player.setupAnim(partial);part(player,"head",model.head,partial);part(player,"torso",model.body,partial);part(player,"leftArm",model.leftArm,partial);part(player,"rightArm",model.rightArm,partial);part(player,"leftLeg",model.leftLeg,partial);part(player,"rightLeg",model.rightLeg,partial);}
    private static void part(KeyframeAnimationPlayer animation,String name,ModelPart part,float partial){var p=animation.get3DTransform(name,TransformType.POSITION,partial,new Vec3f(part.x,part.y,part.z));var r=animation.get3DTransform(name,TransformType.ROTATION,partial,new Vec3f(part.xRot,part.yRot,part.zRot));if(finite(p)&&finite(r)){part.setPos(p.getX(),p.getY(),p.getZ());part.setRotation(r.getX(),r.getY(),r.getZ());}}
    private static boolean finite(Vec3f v){return Float.isFinite(v.getX())&&Float.isFinite(v.getY())&&Float.isFinite(v.getZ());}
}
