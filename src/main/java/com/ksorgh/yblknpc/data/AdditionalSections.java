package com.ksorgh.yblknpc.data;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.spawn.NpcRespawns;
import static com.ksorgh.yblknpc.data.NpcSections.*;

final class AdditionalSections {
    static void install() {
        register(MAGIC,MagicConfigData::new,NpcEntity::magic,(npc,data,editor)->npc.setMagic(data));
        register(DIALOGS, DialogLinkData::new, NpcEntity::dialog, (npc, data, editor) -> npc.setDialog(data));
        register(SCRIPTS, ScriptData::new, NpcEntity::scripts, (npc, data, editor) -> npc.setScripts(data));
        register(QUESTS, QuestLinkData::new, NpcEntity::questLink, (npc, data, editor) -> npc.setQuestLink(data));
        register(ROLE, RoleData::new, NpcEntity::roleForEditor, (npc, data, editor) -> npc.setRole(data));
        register(EXTRAS, ExtrasData::new, NpcEntity::extras, (npc, data, editor) -> npc.setExtras(data));
        register(ABILITIES, AbilitiesData::new, NpcEntity::abilities, (npc, data, editor) -> npc.setAbilities(data));
        register(SPAWN, SpawnData::new, npc -> {
            SpawnData data = npc.spawnData().copy();
            data.spawner = npc.spawner();
            return data;
        }, (npc, data, editor) -> {
            npc.setSpawner(NpcRespawns.validSpawner(npc, data.spawner));
            data.spawner = null;
            npc.setSpawnData(data);
            NpcRespawns.syncNaturalRule(npc);
        });
    }
}
