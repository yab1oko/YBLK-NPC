package com.ksorgh.yblknpc.client.gui.editor.tabs;

import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.*;

final class PersonalityEditor {
    private PersonalityEditor(){ }
    static int build(NpcEditorScreen editor,UiContainer content,int x,int y,int width){
        BehaviorData behavior=editor.session().get(NpcSections.BEHAVIOR);var data=behavior.personality;var form=new UiForm(content,"personality",x,y,width).onChange(()->editor.markDirty(NpcSections.BEHAVIOR));
        form.section("memory");form.toggle("enabled",()->data.memory,v->data.memory=v);form.number("fade_days",0,3650,.5,()->data.fadeDays,v->data.fadeDays=v);
        form.text("friendly_greeting",()->data.friendlyGreeting,v->data.friendlyGreeting=v).maxLength(512);form.text("neutral_greeting",()->data.neutralGreeting,v->data.neutralGreeting=v).maxLength(512);form.text("hostile_greeting",()->data.hostileGreeting,v->data.hostileGreeting=v).maxLength(512);
        form.section("reactions");form.toggle("call_for_help",()->data.callForHelp,v->data.callForHelp=v);form.number("help_radius",0,64,1,()->data.helpRadius,v->data.helpRadius=v);
        form.toggle("rain_cover",()->data.rainCover,v->data.rainCover=v);form.toggle("night_torches",()->data.nightTorches,v->data.nightTorches=v);form.toggle("warn_weapons",()->data.warnWeapons,v->data.warnWeapons=v);form.text("weapon_warning",()->data.weaponWarning,v->data.weaponWarning=v).maxLength(512);form.hint(form.label("retreat_hint"));return form.y();
    }
}
