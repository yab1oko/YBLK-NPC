package com.ksorgh.yblknpc.client.gui.screen;

import com.ksorgh.yblknpc.client.files.ClientImages;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiRender;
import com.ksorgh.yblknpc.data.FileKind;
import com.ksorgh.yblknpc.dialog.DialogStyle.Box;
import com.ksorgh.yblknpc.dialog.DialogStyle.Frame;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;

import static com.ksorgh.yblknpc.client.gui.ui.UiRender.*;

final class DialogArt {
    private DialogArt() {}

    static int rgb(int color, int fallback) { return color < 0 ? fallback : color | 0xFF000000; }

    static boolean themed(Box b) {
        return b.frame == Frame.THEME && b.fill < 0 && b.edge < 0 && b.opacity < 0 && b.texture.isEmpty();
    }

    static void frame(GuiGraphics g, Box b, int x, int y, int w, int h, int fill, int edge, float hover) {
        if (w < 1 || h < 1) return;
        fill = rgb(b.fill, fill);
        edge = rgb(b.edge, edge);
        if (b.opacity >= 0) fill = (fill & 0xFFFFFF) | (b.opacity * 255 / 100 << 24);
        if (hover > 0) {
            fill = lerpColor(fill, edge, hover * .30F);
            edge = lerpColor(edge, 0xFFFFFFFF, hover * .5F);
        }
        var texture = b.texture.isEmpty() ? null : ClientImages.get(FileKind.IMAGES, b.texture);
        if (texture != null) {
            nineSlice(g, texture, x, y, w, h, b.opacity < 0 ? 1F : b.opacity / 100F);
            if (hover > 0) rect(g, x,y,w,h,withAlpha(edge,.22F*hover));
            return;
        }
        switch (b.frame) {
            case NONE -> {}
            case THEME -> {
                if (themed(b)) Theme.drawPanel(g,x,y,w,h,Theme.RADIUS+2,fill,false);
                else UiRender.panel(g,x,y,w,h,Theme.RADIUS+2,fill,edge);
            }
            case SOFT -> {
                int radius = h < 45 ? 3 : 6;
                roundedRect(g,x,y,w,h,radius,fill);
                if (b.edge >= 0) roundedBorder(g,x,y,w,h,radius,1,edge);
            }
            case FLAT -> rect(g,x,y,w,h,fill);
            case PIXEL -> {
                rect(g,x,y,w,h,edge);
                rect(g,x+1,y+1,w-2,h-2,fill);
                int hi = lerpColor(fill,0xFFFFFFFF,.66F), lo = lerpColor(fill,0xFF101010,.50F);
                rect(g,x+1,y+1,w-2,2,hi);
                rect(g,x+1,y+1,2,h-2,hi);
                rect(g,x+3,y+h-3,w-4,2,lo);
                rect(g,x+w-3,y+3,2,h-4,lo);
            }
            case GILT -> {
                rect(g,x+2,y,w-4,h,fill);
                rect(g,x,y+2,2,h-4,fill);
                rect(g,x+w-2,y+2,2,h-4,fill);
                int dark = lerpColor(edge,0xFF25151A,.70F);
                rect(g,x+3,y,w-6,1,edge);
                rect(g,x+3,y+h-1,w-6,1,edge);
                rect(g,x,y+3,1,h-6,edge);
                rect(g,x+w-1,y+3,1,h-6,edge);
                if (h > 42) {
                    rect(g,x+5,y+3,w-10,1,dark);
                    rect(g,x+5,y+h-4,w-10,1,dark);
                    rect(g,x+3,y+5,1,h-10,dark);
                    rect(g,x+w-4,y+5,1,h-10,dark);
                }
                for (int i=0;i<4;i++) {
                    int cx=(i&1)==0?x+2:x+w-3, cy=i<2?y+2:y+h-3;
                    diamond(g,cx,cy,edge);
                    rect(g,cx,cy,1,1,dark);
                }
            }
            case RULE -> {
                gradientH(g,x,y,w*.18F,h,fill & 0xFFFFFF,fill);
                rect(g,x+w*.18F,y,w*.64F,h,fill);
                gradientH(g,x+w*.82F,y,w*.18F,h,fill,fill & 0xFFFFFF);
                if (h>42) {
                    int cx=x+w/2;
                    gradientH(g,x,y,w/2F-6,1,edge & 0xFFFFFF,edge);
                    gradientH(g,cx+6,y,w/2F-6,1,edge,edge & 0xFFFFFF);
                    diamond(g,cx,y,edge);
                } else if (hover>0) diamond(g,x+5,y+h/2,withAlpha(edge,hover));
            }
        }
    }

    private static void diamond(GuiGraphics g,int x,int y,int c) {
        rect(g,x,y-2,1,5,c);
        rect(g,x-1,y-1,1,3,c);
        rect(g,x+1,y-1,1,3,c);
        rect(g,x-2,y,1,1,c);
        rect(g,x+2,y,1,1,c);
    }

    /** Pin the outer quarter (at most eight GUI pixels) of each edge to its corner. */
    private static void nineSlice(GuiGraphics g, ClientImages.Image img, int x, int y, int w, int h, float alpha) {
        int iw=img.width(), ih=img.height(), u=iw/4, v=ih/4;
        int dx=Math.min(Math.min(u,8),w/2), dy=Math.min(Math.min(v,8),h/2);
        int[] xs={x,x+dx,x+w-dx,x+w}, ys={y,y+dy,y+h-dy,y+h};
        int[] us={0,u,iw-u,iw}, vs={0,v,ih-v,ih};
        begin(g,alpha);
        for(int j=0;j<3;j++) for(int i=0;i<3;i++) {
            if(xs[i+1]<=xs[i] || ys[j+1]<=ys[j]) continue;
            g.blit(img.texture(),xs[i],ys[j],xs[i+1]-xs[i],ys[j+1]-ys[j],
                    (float)us[i],(float)vs[j],us[i+1]-us[i],vs[j+1]-vs[j],iw,ih);
        }
        end(g);
    }

    static void picture(GuiGraphics g, ClientImages.Image img, int x, int y, int w, int h, int align) {
        float fit=Math.min(w/(float)img.width(),h/(float)img.height());
        int pw=Math.max(1,Math.round(img.width()*fit)),ph=Math.max(1,Math.round(img.height()*fit));
        begin(g,1);
        g.blit(img.texture(),x+(w-pw)*align/2,y+h-ph,pw,ph,0F,0F,img.width(),img.height(),img.width(),img.height());
        end(g);
    }

    private static void begin(GuiGraphics g,float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1,1,1,UiRender.alpha()*alpha);
    }

    private static void end(GuiGraphics g) {
        g.setColor(1,1,1,1);
        RenderSystem.disableBlend();
    }
}
