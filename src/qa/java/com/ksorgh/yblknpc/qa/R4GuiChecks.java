package com.ksorgh.yblknpc.qa;
import com.ksorgh.yblknpc.client.gui.editor.*;
import com.ksorgh.yblknpc.client.gui.screen.*;
import com.ksorgh.yblknpc.client.gui.ui.*;
import com.ksorgh.yblknpc.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="yblk_npc",value=Dist.CLIENT)
public final class R4GuiChecks {
    private static int ticks, sample, failures;
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !Boolean.getBoolean("yblk_npc.qaR4Gui") || sample<0) return;
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.getOverlay()!=null || ++ticks%5!=0) return;
        if (sample>0 && mc.screen instanceof UiScreen active) {
            if (sample==1 || sample==31 || sample==61 || sample==91) {
                net.minecraft.client.Screenshot.grab(mc.gameDirectory,"r4-editor-"+sample+".png",mc.getMainRenderTarget(), msg->{});
            }
            for (var el:active.ui().root().children()) if(el instanceof UiPanel &&
                    (el.getX()<0 || el.getY()<0 || el.getX()+el.getWidth()>active.width || el.getY()+el.getHeight()>active.height)) {
                System.out.println("R4 GUI panel overflow "+active.getClass().getSimpleName()+" "+active.width+"x"+active.height); failures++;
            }
        }
        if (sample==120) {
            System.out.println("R4 GUI completed 120 screen loads; panel failures="+failures);
            sample=-1; mc.stop(); return;
        }
        int slot=sample%6, scale=sample/6%5, theme=sample/30%2, resolution=sample/60;
        if(slot==0) {
            org.lwjgl.glfw.GLFW.glfwSetWindowAttrib(mc.getWindow().getWindow(),org.lwjgl.glfw.GLFW.GLFW_DECORATED,0);
            mc.getWindow().setWindowed(resolution==0?1280:1920,resolution==0?720:1080);
            mc.options.guiScale().set(scale);
            mc.resizeDisplay();
            ClientConfig.THEME.set(theme==0?"light":"dark");
        }
        var offer=new CompoundTag();
        offer.putUUID("Uuid",java.util.UUID.randomUUID()); offer.putBoolean("Recruit",true);
        UiScreen screen=switch(slot) {
            case 0 -> new NpcEditorScreen(new EditorSession(offer));
            case 1 -> new JournalScreen();
            case 2 -> new FactionManagerScreen(null);
            case 3 -> new SettingsScreen(null);
            case 4 -> new TransportScreen(offer);
            default -> new TemplateBrowserScreen(null);
        };
        mc.setScreen(screen);
        System.out.println("R4 GUI "+mc.getWindow().getWidth()+"x"+mc.getWindow().getHeight()+" requested="+scale+" actual="+mc.getWindow().getGuiScale()+" "+Theme.current().id()+" "+screen.getClass().getSimpleName());
        sample++;
    }
}
