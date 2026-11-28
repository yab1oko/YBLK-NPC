package com.ksorgh.yblknpc.client.gui.editor;

import com.ksorgh.yblknpc.client.gui.editor.tabs.*;
import java.util.List;

public final class EditorTabs {
    private EditorTabs() {}
    public static List<EditorTab> create() {
        return List.of(new AppearanceTab(), new StatsTab(), new InventoryTab(), new BehaviorTab(), new CombatTab(), new DropsTab(), new TradingTab(), new DialogsTab(), new QuestsTab(), new RoleTab(), new FactionTab(), new SpawnTab(), new ScriptsTab());
    }
}
