package com.ksorgh.yblknpc.client.render;

import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.compat.irons.client.NpcSpellAnimations;
import com.ksorgh.yblknpc.entity.NpcEntity;
import net.minecraft.client.model.geom.ModelPart;

final class ForgeNpcPlayerModel extends NpcPlayerModel {
    ForgeNpcPlayerModel(ModelPart root, boolean slim) { super(root, slim); }

    @Override protected void applyAdditionalAnimations(NpcEntity npc, float partialTick) {
        if (CompatHooks.isLoaded("irons_spellbooks")) NpcSpellAnimations.apply(npc, this, partialTick);
    }
}
