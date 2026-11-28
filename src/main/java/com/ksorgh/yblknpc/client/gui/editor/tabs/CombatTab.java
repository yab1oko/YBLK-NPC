package com.ksorgh.yblknpc.client.gui.editor.tabs;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.item.Items;
import com.ksorgh.yblknpc.client.gui.editor.EditorTab;
import com.ksorgh.yblknpc.client.gui.editor.NpcEditorScreen;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiContainer;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiRow;
import com.ksorgh.yblknpc.client.gui.ui.UiToggle;
import com.ksorgh.yblknpc.compat.CompatHooks;
import com.ksorgh.yblknpc.data.CombatData;
import com.ksorgh.yblknpc.data.NpcSections;
import com.ksorgh.yblknpc.data.StatsData;
import com.ksorgh.yblknpc.util.Lang;

public final class CombatTab extends EditorTab {
    public CombatTab() {
        super(NpcSections.COMBAT, new ItemStack(Items.IRON_SWORD));
    }

    @Override
    public void build(NpcEditorScreen editor, UiContainer content, int x, int y, int width) {
        CombatData data = editor.session().get(NpcSections.COMBAT);
        UiForm form = form(editor, content, x, y, width);

        form.section("general");
        form.toggle("enabled", () -> data.enabled, value -> data.enabled = value);
        form.slider("aggro_radius", 2, 64, 1, () -> data.aggroRadius, value -> data.aggroRadius = (float) value,
                value -> Component.literal(UiNumberField.format(value)));
        form.toggle("retaliate", () -> data.retaliate, value -> data.retaliate = value);
        form.toggle("defend_allies", () -> data.defendAllies, value -> data.defendAllies = value);

        form.section("targets");
        form.toggle("attack_hostile_players", () -> data.attackHostilePlayers, value -> data.attackHostilePlayers = value);
        form.toggle("attack_enemy_npcs", () -> data.attackEnemyNpcs, value -> data.attackEnemyNpcs = value);
        form.toggle("attack_hostile_mobs", () -> data.attackHostileMobs, value -> data.attackHostileMobs = value);

        form.section("weapons");
        form.choice("style", CombatData.Style.class, () -> data.style, value -> data.style = value);
        form.slider("attack_speed", 0.2, 5, 0.1, () -> data.attackSpeed, value -> data.attackSpeed = (float) value,
                value -> Component.literal(UiNumberField.format(value) + "×"));
        form.slider("chase_speed", 0.3, 3, 0.05, () -> data.chaseSpeed, value -> data.chaseSpeed = (float) value,
                value -> Component.literal(UiNumberField.format(value) + "×"));
        form.number("ranged_cooldown", 0.1, 10, 0.1, () -> data.rangedCooldown / 20.0,
                value -> data.rangedCooldown = (int) Math.round(value * 20.0));
        form.slider("ranged_range", 4, 64, 1, () -> data.rangedRange, value -> data.rangedRange = (float) value,
                value -> Component.literal(UiNumberField.format(value)));
        form.slider("preferred_range", 2, 32, 1, () -> data.preferredRange, value -> data.preferredRange = (float) value,
                value -> Component.literal(UiNumberField.format(value)));
        form.toggle("strafe", () -> data.strafe, value -> data.strafe = value);
        // Stored with the stats (it is an attribute), shown here next to the other ranged settings.
        StatsData stats = editor.session().get(NpcSections.STATS);
        form.slider("accuracy", 0, 100, 1, () -> Math.round(stats.accuracy * 100.0), value -> {
            stats.accuracy = value / 100.0;
            editor.markDirty(NpcSections.STATS);
        }, value -> Component.literal(Math.round(value) + "%"));

        form.section("tactics");
        form.slider("retreat_health", 0, 0.9, 0.05, () -> data.retreatHealth, value -> data.retreatHealth = (float) value,
                value -> value <= 0 ? form.label("retreat_health.never") : Component.literal(Math.round(value * 100) + "%"));
        form.toggle("return_to_post", () -> data.returnToPost, value -> data.returnToPost = value);

        form.section("guns");
        form.slider("gun_range", 4, 128, 1, () -> data.gunRange, value -> data.gunRange = (float) value,
                value -> Component.literal(UiNumberField.format(value)));
        form.slider("gun_preferred_range", 2, 64, 1, () -> data.gunPreferredRange, value -> data.gunPreferredRange = (float) value,
                value -> Component.literal(UiNumberField.format(value)));
        form.integer("burst_length", 1, 64, () -> data.burstLength, value -> data.burstLength = value);
        form.number("burst_pause", 0, 10, 0.1, () -> data.burstPause / 20.0, value -> data.burstPause = (int) Math.round(value * 20.0));
        form.toggle("cover_while_reloading", () -> data.coverWhileReloading, value -> data.coverWhileReloading = value);

        // One row per mod: its state, and the switch where there is something to switch.
        form.section("compat");
        status(form, "geckolib_status", CompatHooks.isLoaded(CompatHooks.GECKOLIB), null);
        status(form, "tacz_status", CompatHooks.isLoaded(CompatHooks.TACZ), null);
        status(form, "cgm_status", CompatHooks.isLoaded(CompatHooks.CGM), null);
        status(form, "use_better_combat", CompatHooks.isLoaded(CompatHooks.BETTER_COMBAT),
                new UiToggle(() -> data.useBetterCombat, value -> {
                    data.useBetterCombat = value;
                    editor.markDirty(NpcSections.COMBAT);
                }));
        status(form, "use_epic_fight", CompatHooks.isLoaded(CompatHooks.EPIC_FIGHT),
                new UiToggle(() -> data.useEpicFight, value -> {
                    data.useEpicFight = value;
                    editor.markDirty(NpcSections.COMBAT);
                }));

        int next=CombatRolesEditor.build(editor,content,x,form.y(),width);
        next=BossEditor.build(editor,content,x,next,width);
        AbilitiesEditor.build(editor, content, x, next, width);
    }

    private static void status(UiForm form, String key, boolean installed, @Nullable UiToggle toggle) {
        Component text = Lang.gui(installed ? "editor.combat.installed" : "editor.combat.not_installed")
                .withStyle(style -> style.withColor((installed ? Theme.SUCCESS : Theme.TEXT_MUTED) & 0xFFFFFF));
        UiLabel state = new UiLabel(text);
        if (toggle == null) {
            form.row(key, state);
            return;
        }
        toggle.setEnabled(installed);
        UiRow row = new UiRow(6);
        row.add(state);
        row.add(toggle);
        form.row(key, row);
    }
}
