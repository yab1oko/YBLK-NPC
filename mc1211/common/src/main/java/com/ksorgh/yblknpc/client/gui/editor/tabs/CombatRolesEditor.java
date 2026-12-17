package com.ksorgh.yblknpc.client.gui.editor.tabs;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.*;

final class CombatRolesEditor {
    static int build(NpcEditorScreen editor,UiContainer content,int x,int y,int width){
        CombatData combat=editor.session().get(NpcSections.COMBAT);var d=combat.role;var f=new UiForm(content,"combat_role",x,y,width).onChange(()->editor.markDirty(NpcSections.COMBAT));
        f.section("title");f.choice("kind",CombatRoleData.Kind.class,()->d.kind,v->{d.preset(v);combat.style=switch(v){case TANK,MELEE->CombatData.Style.MELEE;case RANGED,MAGE,HEALER->CombatData.Style.RANGED;default->CombatData.Style.AUTO;};editor.rebuildTab();});
        f.number("distance",.5,32,.5,()->d.distance,v->d.distance=v);f.number("armor",0,30,1,()->d.armorBonus,v->d.armorBonus=v);f.toggle("shield",()->d.shield,v->d.shield=v);
        f.number("taunt_radius",1,32,1,()->d.tauntRadius,v->d.tauntRadius=v);f.integer("taunt_cooldown",20,1200,()->d.tauntCooldown,v->d.tauntCooldown=v);
        f.number("heal_threshold",5,100,5,()->d.healThreshold*100,v->d.healThreshold=v/100);f.number("heal_amount",.5,1000,.5,()->d.healAmount,v->d.healAmount=v);f.integer("heal_cooldown",5,1200,()->d.healCooldown,v->d.healCooldown=v);
        f.number("projectile_power",.1,1000,.5,()->d.projectilePower,v->d.projectilePower=v);f.integer("projectile_cooldown",5,1200,()->d.projectileCooldown,v->d.projectileCooldown=v);f.text("effect",()->d.effect,v->d.effect=v).maxLength(128);return f.y();
    }
}
