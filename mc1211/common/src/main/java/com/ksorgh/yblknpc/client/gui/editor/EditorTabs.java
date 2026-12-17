package com.ksorgh.yblknpc.client.gui.editor;

import com.ksorgh.yblknpc.client.gui.editor.tabs.AppearanceTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.BehaviorTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.CombatTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.DialogsTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.QuestsTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.RoleTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.ScriptsTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.SpawnTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.DropsTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.InventoryTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.FactionTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.StatsTab;
import com.ksorgh.yblknpc.client.gui.editor.tabs.TradingTab;

import java.util.List;

/** The editor's tabs in display order. */
public final class EditorTabs {
    private EditorTabs() {
    }

    public static List<EditorTab> create() {
        var tabs=new java.util.ArrayList<EditorTab>(List.of(new AppearanceTab(), new StatsTab(), new InventoryTab(), new BehaviorTab(), new CombatTab(),
                new DropsTab(), new TradingTab(), new DialogsTab(), new QuestsTab(), new RoleTab(), new FactionTab(), new SpawnTab(),
                new ScriptsTab()));
        if(com.ksorgh.yblknpc.compat.CompatHooks.isLoaded("irons_spellbooks"))tabs.add(5,new com.ksorgh.yblknpc.client.gui.editor.tabs.MagicTab());
        return tabs;
    }
}
