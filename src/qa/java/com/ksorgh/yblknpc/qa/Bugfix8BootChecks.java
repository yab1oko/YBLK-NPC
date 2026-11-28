package com.ksorgh.yblknpc.qa;

import com.ksorgh.yblknpc.YblkNpc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.Locale;

/** Only for copied disposable QA worlds when changing the optional test mod set. */
@Mod.EventBusSubscriber(modid=YblkNpc.MODID,value=Dist.CLIENT)
public final class Bugfix8BootChecks {
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(!Boolean.getBoolean("yblk_npc.qa8boot")||event.phase!=TickEvent.Phase.END)return;
        var mc=Minecraft.getInstance();if(mc.player!=null||mc.screen==null)return;
        if(mc.screen instanceof ConfirmScreen||mc.screen instanceof BackupConfirmScreen)mc.screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(b->b.getMessage().getString().toLowerCase(Locale.ROOT).matches(".*(proceed|continue|продолжить|загрузить).*")).findFirst().ifPresent(Button::onPress);
    }
}
