package com.ksorgh.yblknpc.client.gui.ui;

import com.ksorgh.yblknpc.client.gui.editor.search.*;
import com.ksorgh.yblknpc.util.Lang;
import java.util.*;

/** The same bilingual fuzzy matching in global forms: Ctrl+F, choose a row, scroll to it. */
final class UiSettingsSearch {
    static void open(UiHost host,List<UiForm.Entry> entries){
        var languages=new SearchLanguages();List<SettingsSearch.Document> documents=new ArrayList<>();for(int i=0;i<entries.size();i++){var e=entries.get(i);documents.add(new SettingsSearch.Document(i,languages.texts(e.label()),e.tooltip()==null?"":String.join(" ",languages.texts(e.tooltip()))));}var engine=new SettingsSearch(documents,languages.synonyms());
        var popup=new UiPopup();int w=Math.min(host.screenWidth()-20,440),h=Math.min(host.screenHeight()-20,290),x=(host.screenWidth()-w)/2,y=(host.screenHeight()-h)/2;popup.setBounds(x,y,w,h);var field=popup.add(new UiTextField(Lang.gui("common.search")));field.setBounds(x+8,y+8,w-16,20);var rows=popup.add(new UiScrollPanel());rows.setBounds(x+4,y+34,w-8,h-40);
        field.onChange(query->{rows.clear();int rowY=y+36;for(var match:engine.find(query,40)){var entry=entries.get(match.id());var button=rows.add(new UiButton(entry.label(),()->{popup.close();UiContainer target=entry.target();while(target!=null){if(target instanceof UiScrollPanel scroll){scroll.scrollTo(Math.max(0,entry.y()-scroll.getY()-24),true);break;}target=target.parent();}}));button.setBounds(x+8,rowY,w-20,22);if(entry.tooltip()!=null)button.tooltip(entry.tooltip());rowY+=25;}});host.openPopup(popup);field.requestFocus();
    }
}
