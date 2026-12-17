package com.ksorgh.yblknpc.client.gui.editor.tabs;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.util.Lang;
import net.minecraft.world.BossEvent;
import java.util.*;

final class BossEditor {
    private static final Map<NpcEditorScreen,BossData.Phase> DRAFTS=new WeakHashMap<>();
    static int build(NpcEditorScreen editor,UiContainer content,int x,int y,int width){
        CombatData combat=editor.session().get(NpcSections.COMBAT);var d=combat.boss;Runnable dirty=()->editor.markDirty(NpcSections.COMBAT);Runnable rebuild=()->{dirty.run();editor.rebuildTab();};var f=new UiForm(content,"boss",x,y,width).onChange(dirty);
        f.section("title");f.toggle("enabled",()->d.enabled,v->d.enabled=v);f.text("name",()->d.name,v->d.name=v).maxLength(256);f.choice("color",BossEvent.BossBarColor.class,()->d.color,v->d.color=v);f.choice("style",BossEvent.BossBarOverlay.class,()->d.style,v->d.style=v);f.text("music",()->d.music,v->d.music=v).maxLength(128);f.integer("music_ticks",20,72000,()->d.musicTicks,v->d.musicTicks=v);
        for(var phase:List.copyOf(d.phases)){f.section(Lang.gui("boss.phase",d.phases.indexOf(phase)+1));fields(f,phase);f.full(new UiButton(Lang.gui("common.remove"),()->{d.phases.remove(phase);rebuild.run();}).style(UiButton.Style.DANGER),Theme.CONTROL_HEIGHT);}
        var draft=DRAFTS.computeIfAbsent(editor,e->new BossData.Phase());f.section("new");fields(f,draft);f.row("add",new UiButton(f.label("add"),()->{if(d.phases.size()<BossData.MAX_PHASES){var phase=new BossData.Phase();phase.load(draft.toTag());phase.id=UUID.randomUUID();d.phases.add(phase);rebuild.run();}}).setEnabled(d.phases.size()<BossData.MAX_PHASES));return f.y();
    }
    private static void fields(UiForm f,BossData.Phase p){
        f.number("threshold",0,100,1,()->p.threshold,v->p.threshold=v);f.number("max_health",0,1_000_000,1,()->p.maxHealth,v->p.maxHealth=v);f.number("attack_damage",-1,10000,1,()->p.attackDamage,v->p.attackDamage=v);f.number("armor",-1,30,1,()->p.armor,v->p.armor=v);f.number("movement_speed",-1,10,.05,()->p.movementSpeed,v->p.movementSpeed=v);f.number("attack_speed",-1,5,.1,()->p.attackSpeed,v->p.attackSpeed=v);f.number("projectile_power",-1,1000,1,()->p.projectilePower,v->p.projectilePower=v);f.integer("attack_ticks",-1,1200,()->p.attackTicks,v->p.attackTicks=v);f.integer("hit_tick",-1,1199,()->p.hitTick,v->p.hitTick=v);f.toggle("change_role",()->p.changeRole,v->p.changeRole=v);f.choice("role",CombatRoleData.Kind.class,()->p.role,v->p.role=v);
        f.text("minion",()->p.minion,v->p.minion=v).maxLength(128);f.integer("minion_count",0,16,()->p.minionCount,v->p.minionCount=v);f.text("line",()->p.line,v->p.line=v).maxLength(512);f.text("sound",()->p.sound,v->p.sound=v).maxLength(128);f.text("phase_music",()->p.music,v->p.music=v).maxLength(128);
        for(var state:ModelAnimationData.State.values())f.text("animation_"+ModelAnimationData.key(state),()->p.animations.getOrDefault(state,""),v->{if(v.isBlank())p.animations.remove(state);else p.animations.put(state,v);}).maxLength(256);
    }
}
