package com.ksorgh.yblknpc.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class ClientKeys {
    public static final String CATEGORY = "key.categories.yblk_npc";
    public static final KeyMapping COMPANIONS=new KeyMapping("key.yblk_npc.companions",KeyConflictContext.IN_GAME,InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_V,CATEGORY);
    /** Opens the journal (quests and factions). */
    public static final KeyMapping JOURNAL = new KeyMapping("key.yblk_npc.journal", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);
    /** Unbound by default; {@code /npcmail} opens the mailbox too. */
    public static final KeyMapping MAIL = new KeyMapping("key.yblk_npc.mail", KeyConflictContext.IN_GAME,
            InputConstants.UNKNOWN, CATEGORY);

    private ClientKeys() {
    }
}
