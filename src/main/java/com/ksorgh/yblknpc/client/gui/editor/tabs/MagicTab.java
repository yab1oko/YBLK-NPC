package com.ksorgh.yblknpc.client.gui.editor.tabs;

import com.ksorgh.yblknpc.client.gui.editor.*;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.data.*;
import com.ksorgh.yblknpc.util.Lang;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Constructed only while Iron's Spells is installed. Every field participates in the editor search. */
public final class MagicTab extends EditorTab {
    private final MagicConfigData.Spell draft=new MagicConfigData.Spell();
    public MagicTab(){super(NpcSections.MAGIC,new ItemStack(Items.ENCHANTED_BOOK));}
    @Override public void build(NpcEditorScreen editor,UiContainer content,int x,int y,int width){MagicConfigData d=editor.session().get(NpcSections.MAGIC);Runnable dirty=()->editor.markDirty(NpcSections.MAGIC);Runnable rebuild=()->{dirty.run();editor.rebuildTab();};var f=form(editor,content,x,y,width);
        f.section("general");f.toggle("enabled",()->d.enabled,v->d.enabled=v);f.number("max_mana",0,1_000_000,10,()->d.maxMana,v->d.maxMana=v);f.number("regeneration",0,10000,1,()->d.regeneration,v->d.regeneration=v);f.number("cooldown_multiplier",.05,100,.05,()->d.cooldownMultiplier,v->d.cooldownMultiplier=v);f.number("spell_power",.05,100,.05,()->d.spellPower,v->d.spellPower=v);f.toggle("avoid_allies",()->d.avoidAllies,v->d.avoidAllies=v);f.choice("source",MagicConfigData.Source.class,()->d.source,v->d.source=v);f.toggle("consume_scrolls",()->d.consumeScrolls,v->d.consumeScrolls=v);f.integer("book_slot",0,53,()->d.bookSlot,v->d.bookSlot=v);f.hint(f.label("book_hint"));
        f.section("spells");for(var spell:List.copyOf(d.spells)){fields(f,spell);f.full(new UiButton(Lang.gui("common.remove"),()->{d.spells.remove(spell);rebuild.run();}).style(UiButton.Style.DANGER),Theme.CONTROL_HEIGHT);}
        f.section("new");fields(f,draft);f.row("add",new UiButton(f.label("add"),()->{if(d.spells.size()<64){var spell=new MagicConfigData.Spell();spell.load(draft.toTag());d.spells.add(spell);rebuild.run();}}).setEnabled(d.spells.size()<64));
    }
    private void fields(UiForm f,MagicConfigData.Spell row){var registry=SpellRegistry.REGISTRY.get();f.row("spell",new UiDropdown<>(()->registry.getValues().stream().filter(s->s!=SpellRegistry.none()&&s.isEnabled()).map(s->s.getSpellId()).sorted().toList(),id->{var spell=com.ksorgh.yblknpc.compat.irons.IronsBridge.spell(id);return spell==SpellRegistry.none()?Component.literal(id):spell.getDisplayName(net.minecraft.client.Minecraft.getInstance().player);},()->row.id,id->{row.id=id;row.level=Math.min(row.level,com.ksorgh.yblknpc.compat.irons.IronsBridge.spell(id).getMaxLevel());f.changed().run();}).secondary(Component::literal));f.integer("level",1,100,()->row.level,v->row.level=v);f.choice("purpose",MagicConfigData.Purpose.class,()->row.purpose,v->row.purpose=v);f.number("min_range",0,64,1,()->row.minRange,v->row.minRange=v);f.number("max_range",0,64,1,()->row.maxRange,v->row.maxRange=v);}
}
