package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiForm;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiNumberField;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel;
import com.ksorgh.yblknpc.client.skin.ClientFolders;
import com.ksorgh.yblknpc.client.skin.NpcSkins;
import com.ksorgh.yblknpc.config.ClientConfig;
import com.ksorgh.yblknpc.util.Lang;

/** Client settings of the mod (Mods → YBLK NPC → Config), built with the interface framework. */
public class SettingsScreen extends UiScreen {
    public SettingsScreen(@Nullable Screen parent) {
        super(Lang.gui("settings.title"), parent);
    }

    @Override
    protected void build() {
        int w = Math.min(320, width - 20);
        int h = Math.min(280, height - 20);
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(title));
        panel.setBounds(px, py, w, h);

        UiScrollPanel scroll = panel.add(new UiScrollPanel());
        int footer = Theme.CONTROL_HEIGHT + 12;
        scroll.setBounds(px + 1, panel.contentTop() + 1, w - 2, h - (panel.contentTop() - py) - footer - 1);

        UiForm form = new UiForm(scroll, "settings", px + Theme.PADDING + 2, scroll.getY() + 6, w - Theme.PADDING * 2 - 8);
        form.section("interface");
        form.dropdown("theme", () -> Theme.THEMES, theme -> Lang.gui("theme." + theme.id()), Theme::current, Theme::select);
        form.color("accent_color", Theme::configuredAccent,
                rgb -> ClientConfig.ACCENT_COLOR.set(Theme.formatColor(rgb)));
        form.toggle("animations", Theme::animations, ClientConfig.ANIMATIONS::set);
        form.slider("animation_speed", 0.25, 3.0, 0.25, () -> Theme.config(ClientConfig.ANIMATION_SPEED, 1.0),
                ClientConfig.ANIMATION_SPEED::set, value -> Component.literal(UiNumberField.format(value) + "×"));
        form.slider("panel_opacity", 0.5, 1.0, 0.05, () -> Theme.config(ClientConfig.PANEL_OPACITY, 0.9),
                ClientConfig.PANEL_OPACITY::set, value -> Component.literal(Math.round(value * 100) + "%"));

        form.section("skins");
        form.toggle("download_skins", () -> Theme.config(ClientConfig.DOWNLOAD_SKINS, true), ClientConfig.DOWNLOAD_SKINS::set);
        form.toggle("request_server_skins", () -> Theme.config(ClientConfig.REQUEST_SERVER_SKINS, true),
                ClientConfig.REQUEST_SERVER_SKINS::set);
        form.button("open_files_folder", () -> ClientFolders.open(ClientFolders.root()));
        form.button("reload_skins", () -> {
            NpcSkins.reload();
            ui.toast(Lang.msg("skins_reloaded"), Theme.SUCCESS);
        });

        form.section("hud");
        form.toggle("speech_bubbles", () -> Theme.config(ClientConfig.SPEECH_BUBBLES, true), ClientConfig.SPEECH_BUBBLES::set);
        form.toggle("quest_tracker", () -> Theme.config(ClientConfig.QUEST_TRACKER, true), ClientConfig.QUEST_TRACKER::set);
        form.slider("quest_tracker_scale", 0.5, 2.0, 0.1, () -> Theme.config(ClientConfig.QUEST_TRACKER_SCALE, 1.0),
                ClientConfig.QUEST_TRACKER_SCALE::set, value -> Component.literal(UiNumberField.format(value) + "×"));
        form.toggle("faction_tags", () -> Theme.config(ClientConfig.FACTION_TAGS, true), ClientConfig.FACTION_TAGS::set);

        form.section("journal");
        form.toggle("journal_button", () -> Theme.config(ClientConfig.JOURNAL_BUTTON, true), ClientConfig.JOURNAL_BUTTON::set);
        form.choice("journal_anchor", ClientConfig.JournalAnchor.class,
                () -> Theme.config(ClientConfig.JOURNAL_ANCHOR, ClientConfig.JournalAnchor.TOP_LEFT), ClientConfig.JOURNAL_ANCHOR::set);
        form.integer("journal_button_x", -400, 400, () -> Theme.config(ClientConfig.JOURNAL_BUTTON_X, 0), ClientConfig.JOURNAL_BUTTON_X::set);
        form.integer("journal_button_y", -400, 400, () -> Theme.config(ClientConfig.JOURNAL_BUTTON_Y, 0), ClientConfig.JOURNAL_BUTTON_Y::set);
        form.hint(form.label("journal.hint"));

        form.section("economy");
        form.hint(form.label("economy.hint"));
        form.button("open_currency", () -> minecraft.setScreen(new CurrencyScreen(this)));

        form.section("about");
        IModInfo info = ModList.get().getModContainerById(YblkNpc.MODID).map(ModContainer::getModInfo).orElse(null);
        if (info != null) {
            form.row("about.version", new UiLabel(Component.literal(info.getDisplayName() + " " + info.getVersion())), 12);
            String authors = info.getConfig().getConfigElement("authors").map(Object::toString).orElse("");
            form.row("about.authors", new UiLabel(Component.literal(authors)), 12);
        }

        int by = py + h - Theme.CONTROL_HEIGHT - 6;
        int bw = (w - Theme.PADDING * 2 - 6) / 2;
        panel.add(new UiButton(Lang.gui("settings.reset"), this::resetDefaults).style(UiButton.Style.GHOST))
                .tooltip(Lang.gui("settings.reset.tooltip"))
                .setBounds(px + Theme.PADDING, by, bw, Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("common.done"), this::onClose).style(UiButton.Style.PRIMARY))
                .setBounds(px + w - Theme.PADDING - bw, by, bw, Theme.CONTROL_HEIGHT);
    }

    private void resetDefaults() {
        ClientConfig.ACCENT_COLOR.set(ClientConfig.ACCENT_COLOR.getDefault());
        ClientConfig.ANIMATIONS.set(ClientConfig.ANIMATIONS.getDefault());
        ClientConfig.ANIMATION_SPEED.set(ClientConfig.ANIMATION_SPEED.getDefault());
        ClientConfig.PANEL_OPACITY.set(ClientConfig.PANEL_OPACITY.getDefault());
        ClientConfig.DOWNLOAD_SKINS.set(ClientConfig.DOWNLOAD_SKINS.getDefault());
        ClientConfig.REQUEST_SERVER_SKINS.set(ClientConfig.REQUEST_SERVER_SKINS.getDefault());
        ClientConfig.SPEECH_BUBBLES.set(ClientConfig.SPEECH_BUBBLES.getDefault());
        ClientConfig.QUEST_TRACKER.set(ClientConfig.QUEST_TRACKER.getDefault());
        ClientConfig.QUEST_TRACKER_SCALE.set(ClientConfig.QUEST_TRACKER_SCALE.getDefault());
        ClientConfig.FACTION_TAGS.set(ClientConfig.FACTION_TAGS.getDefault());
        ClientConfig.JOURNAL_BUTTON.set(ClientConfig.JOURNAL_BUTTON.getDefault());
        ClientConfig.JOURNAL_ANCHOR.set(ClientConfig.JOURNAL_ANCHOR.getDefault());
        ClientConfig.JOURNAL_BUTTON_X.set(ClientConfig.JOURNAL_BUTTON_X.getDefault());
        ClientConfig.JOURNAL_BUTTON_Y.set(ClientConfig.JOURNAL_BUTTON_Y.getDefault());
        rebuild();
    }

    @Override
    public void removed() {
        super.removed();
        ClientConfig.SPEC.save();
    }
}
