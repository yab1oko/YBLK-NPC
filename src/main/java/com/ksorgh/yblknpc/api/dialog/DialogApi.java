package com.ksorgh.yblknpc.api.dialog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.action.ActionType;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.action.ConditionType;
import com.ksorgh.yblknpc.action.Conditions;
import com.ksorgh.yblknpc.action.Param;
import com.ksorgh.yblknpc.dialog.DialogManager;
import com.ksorgh.yblknpc.dialog.DialogService;
import com.ksorgh.yblknpc.dialog.DialogTree;
import com.ksorgh.yblknpc.dialog.TemplateDialogs;
import com.ksorgh.yblknpc.entity.NpcEntity;

import java.util.List;

/**
 * Dialog extensions: actions an answer can run, conditions that show or hide answers and pick where a conversation
 * begins, and templates for new dialogs. Actions and conditions are offered in the simple and the advanced dialog
 * editor (and wherever YBLK NPC uses actions and conditions: scripts, quests, resource givers). Register them during
 * mod setup on both sides, since the editors list them on the client; ids are namespaced, e.g.
 * {@code my_addon:open_shop}.
 */
public final class DialogApi {
    /** Runs on the server when an answer with the action is chosen. */
    @FunctionalInterface
    public interface ActionHandler {
        void run(DialogCall call);
    }

    /** Checked on the server; a condition that throws counts as not met. */
    @FunctionalInterface
    public interface ConditionTest {
        boolean test(DialogCall call);
    }

    public static final DialogApi INSTANCE = new DialogApi();

    private DialogApi() {
    }

    /**
     * @param labelKey translation key of the name in the editors; {@code labelKey + ".tooltip"} explains it
     * @param params   settings shown under the action in the editors (may be empty)
     */
    public void registerAction(ResourceLocation id, String labelKey, List<DialogParam> params, ActionHandler handler) {
        String type = checkedId(id, Actions.get(id.toString()) != null);
        List<Param> internal = params.stream().map(DialogParam::toParam).toList();
        Actions.register(new ActionType() {
            @Override
            public String id() {
                return type;
            }

            @Override
            public List<Param> params() {
                return internal;
            }

            @Override
            public void run(CompoundTag config, ActionContext context) {
                handler.run(new DialogCall(config, context));
            }

            @Override
            public Component label() {
                return Component.translatable(labelKey);
            }

            @Override
            public Component tooltip() {
                return Component.translatable(labelKey + ".tooltip");
            }

            @Override
            public boolean simple() {
                return true;
            }
        });
    }

    /** @param labelKey translation key of the name in the editors; {@code labelKey + ".tooltip"} explains it */
    public void registerCondition(ResourceLocation id, String labelKey, List<DialogParam> params, ConditionTest test) {
        String type = checkedId(id, Conditions.get(id.toString()) != null);
        List<Param> internal = params.stream().map(DialogParam::toParam).toList();
        Conditions.register(new ConditionType() {
            @Override
            public String id() {
                return type;
            }

            @Override
            public List<Param> params() {
                return internal;
            }

            @Override
            public boolean test(CompoundTag config, ActionContext context) {
                return test.test(new DialogCall(config, context));
            }

            @Override
            public Component label() {
                return Component.translatable(labelKey);
            }

            @Override
            public Component tooltip() {
                return Component.translatable(labelKey + ".tooltip");
            }

            @Override
            public boolean simple() {
                return true;
            }
        });
    }

    /** Adds a template to the dialog editor's "new dialog" list. */
    public void registerTemplate(DialogTemplate template) {
        checkedId(template.id(), TemplateDialogs.get(template.id()) != null);
        TemplateDialogs.register(template);
    }

    /** Whether the world has a dialog with this id. */
    public boolean exists(MinecraftServer server, String dialogId) {
        return DialogManager.get(server, dialogId) != null;
    }

    /**
     * Makes a world dialog from a template (saved as {@code <world>/npc_data/dialogs/<dialogId>.json}, where it can be
     * edited like any other); its texts stay translation keys, so every player reads it in their language. An existing
     * dialog with that id is left alone. Returns whether the dialog exists afterwards.
     */
    public boolean createDialog(MinecraftServer server, ResourceLocation template, String dialogId, String title) {
        if (DialogManager.get(server, dialogId) != null) {
            return true;
        }
        DialogTemplate found = TemplateDialogs.get(template);
        if (found == null || !DialogTree.isValidId(dialogId)) {
            return false;
        }
        DialogManager.save(server, TemplateDialogs.create(found, dialogId, title, "en_us", key -> "#" + key));
        return true;
    }

    /** Starts a conversation of the NPC with the player at the dialog's entry; false if the dialog does not exist. */
    public boolean open(ServerPlayer player, NpcEntity npc, String dialogId) {
        return DialogService.open(player, npc, dialogId, null);
    }

    private static String checkedId(ResourceLocation id, boolean taken) {
        if ("yblk_npc".equals(id.getNamespace()) || "minecraft".equals(id.getNamespace())) {
            throw new IllegalArgumentException("Addon dialog extensions need their own namespace: " + id);
        }
        if (taken) {
            throw new IllegalStateException("Duplicate dialog extension " + id);
        }
        return id.toString();
    }
}
