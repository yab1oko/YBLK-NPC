package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.entity.NpcEntity;
import static com.ksorgh.yblknpc.data.NpcSections.*;

final class AdditionalSections {
    static void install() {
        register(DIALOGS, DialogLinkData::new, NpcEntity::dialog, (npc, data, editor) -> npc.setDialog(data));
        register(QUESTS, QuestLinkData::new, NpcEntity::questLink, (npc, data, editor) -> npc.setQuestLink(data));
        register(SCRIPTS, ScriptData::new, NpcEntity::scripts, (npc, data, editor) -> npc.setScripts(data));
        register(SPAWN, SpawnData::new, npc -> {
            SpawnData data = npc.spawnData().copy();
            data.spawner = npc.spawner();
            return data;
        }, (npc, data, editor) -> {
            npc.setSpawner(com.ksorgh.yblknpc.spawn.NpcRespawns.validSpawner(npc, data.spawner));
            data.spawner = null;
            npc.setSpawnData(data);
            com.ksorgh.yblknpc.spawn.NpcRespawns.syncNaturalRule(npc);
        });
        register(EXTRAS, ExtrasData::new, NpcEntity::extras, (npc,data,editor) -> npc.setExtras(data));
        register(ABILITIES, AbilitiesData::new, NpcEntity::abilities, (npc,data,editor) -> npc.setAbilities(data));
        NpcSections.register(ROLE, RoleData::new, NpcEntity::role, (npc, data, editor) -> npc.setRole(data));
    }
}
