package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.editor.search.SearchLanguages;
import com.ksorgh.yblknpc.client.gui.screen.FactionManagerScreen;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.faction.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Exercises the real editor widgets and the permission-checked save packet in an integrated Forge game. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID, value=Dist.CLIENT)
public final class ReputationR3ClientChecks {
    private static final String ID = "r3_gui_guild";
    private static final List<String> results = new ArrayList<>();
    private static int ticks, phase, opened;
    private static CompletableFuture<Boolean> response;
    private static FactionManagerScreen screen;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("yblk_npc.qaFactionGui") || phase < 0) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getSingleplayerServer() == null) return;
        try {
            var server = mc.getSingleplayerServer();
            if (++ticks > 1200) throw new AssertionError("Timeout in phase " + phase);
            if (phase == 0) {
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var manager = FactionManager.get(server);
                    manager.delete(ID);
                    manager.create("R3 gui guild", 0x60bd88);
                    var player = server.getPlayerList().getPlayer(id);
                    server.getPlayerList().op(player.getGameProfile());
                    manager.sendTo(player);
                });
                phase++;
            } else if (phase == 1 && ClientFactions.get(ID) != null) {
                FactionManagerScreen.openReputation(null, ID);
                screen = (FactionManagerScreen)mc.screen;
                opened = ticks;
                phase++;
            } else if (phase == 2 && ticks > opened + 8) {
                toggle("override_kills"); number("kill_allies", -17);
                toggle("override_limits"); number("friendly_min", 28);
                toggle("pricing"); number("discount", 25);
                toggle("guard"); toggle("effect"); toggle("deny_trade");
                var node = find(UiToggle.class,"gui.yblk_npc.factions.effect");
                var parent = flatten(screen.ui().root()).stream().filter(UiScrollPanel.class::isInstance)
                        .map(UiScrollPanel.class::cast).filter(p -> p.children().contains(node)).findFirst().orElseThrow();
                parent.scrollTo(node.getY() - parent.getY() - 80, false);
                var save = find(UiButton.class,"gui.yblk_npc.factions.save");
                click(save);
                phase++; opened=ticks;
            } else if (phase == 3 && ticks > opened+12 && ClientFactions.get(ID).kills(ClientFactions.rules()).allies()==-17) {
                var node = find(UiToggle.class,"gui.yblk_npc.factions.guard");
                flatten(screen.ui().root()).stream().filter(UiScrollPanel.class::isInstance).map(UiScrollPanel.class::cast)
                        .filter(p -> p.children().contains(node)).findFirst().ifPresent(p -> p.scrollTo(node.getY()-p.getY()-55,false));
                opened=ticks;
                var id = mc.player.getUUID();
                response = server.submit(() -> {
                    var m = FactionManager.get(server); var faction=m.get(ID);
                    var player=server.getPlayerList().getPlayer(id);
                    int ok=server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4),
                            "npcrep set @s "+ID+" 28");
                    var tier=Reputation.tier(player,ID);var bonus=faction.bonus(tier);
                    return ok==1 && faction.kills(m.rules()).allies()==-17 && faction.thresholds(m.rules())[2]==28
                            && tier==ReputationTier.FRIENDLY && bonus.pricing && bonus.discount==25 && bonus.guard
                            && bonus.denyTrade && player.hasEffect(MobEffects.MOVEMENT_SPEED);
                });
                phase++;
            } else if (phase == 4 && ticks>opened+4 && response.isDone()) {
                Screenshot.grab(mc.gameDirectory,"r3-faction-rewards.png",mc.getMainRenderTarget(), ignored -> {});
                if (!response.join()) throw new AssertionError("Server values did not match the editor");
                results.add("PASS faction editor kill deltas and threshold enabled through actual controls");
                results.add("PASS per-tier price, guard, effect and trade access saved over the normal C2S channel");
                results.add("PASS /npcrep set honored the new boundary and applied the edited server-side effect");
                finish(mc,null);
            }
        } catch (Throwable t) { finish(mc,t); }
    }

    private static List<UiElement> flatten(UiContainer parent) {
        var list=new ArrayList<UiElement>();
        for (UiElement child : parent.children()) {
            list.add(child);
            if (child instanceof UiContainer c) list.addAll(flatten(c));
        }
        return list;
    }

    private static <T extends UiElement> T find(Class<T> type,String key) {
        for (var e : flatten(screen.ui().root())) {
            if (!type.isInstance(e)) continue;
            if (e instanceof UiButton b && SearchLanguages.key(b.label()).equals(key)) return type.cast(e);
            var tip=e.getTooltip();
            if (tip!=null && !tip.isEmpty() && SearchLanguages.key(tip.get(0)).equals(key)) return type.cast(e);
        }
        throw new AssertionError("Missing editor control " + key);
    }

    private static void click(UiElement e) {
        var scroll = flatten(screen.ui().root()).stream().filter(UiScrollPanel.class::isInstance)
                .map(UiScrollPanel.class::cast).filter(p -> p.children().contains(e)).findFirst().orElse(null);
        if (scroll != null) scroll.scrollTo(e.getY() - scroll.getY() - scroll.getHeight()/2f, false);
        double mouseX = e instanceof UiToggle ? e.getX()+e.getWidth()-12 : e.getX()+e.getWidth()/2.0;
        double mouseY = e.getY()+e.getHeight()/2.0-(scroll==null ? 0 : scroll.childScrollY());
        if (!screen.mouseClicked(mouseX,mouseY,0))
            throw new AssertionError("Unclickable "+e.getClass());
    }
    private static void toggle(String key) {click(find(UiToggle.class,"gui.yblk_npc.factions."+key));}
    private static void number(String key,int value) {
        var field=find(UiNumberField.class,"gui.yblk_npc.factions."+key);
        field.setValue(Integer.toString(value));field.refresh();
    }

    private static void finish(Minecraft mc, Throwable t) {
        phase=-1;
        if (t!=null) { t.printStackTrace();results.add("FAIL "+t); }
        else results.add("ALL CHECKS PASSED");
        try {Files.write(mc.gameDirectory.toPath().resolve("reputation-gui-r3.txt"),results);}
        catch(Exception e) {throw new IllegalStateException(e);}
        mc.stop();
    }
}
