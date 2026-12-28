package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;

/**
 * Shared look of every screen and in-flight panel, in scaled GUI pixels: flat graphite plates with a
 * one-pixel bevel, one ochre accent, green for ready and red for danger, the Minecraft font throughout.
 */
final class Deck {
    static final int DARK=0xff0e0f10, PANEL=0xff1b1d1f, FIELD=0xff121314, BUTTON=0xff26292b,
        HOVER=0xff34383b, ACTIVE=0xff2d2f2c, LINE=0xff484c4f, SOFT=0xff303336,
        ACCENT=0xff9cc27f, RED=0xffd8564a, GOLD=0xffd2a550, CYAN=0xffb7bfc4,
        WHITE=0xffe9ebec, GREY=0xffb4b9bc, DIM=0xff7d8387, GLASS=0xd2141617;
    private static final int LIGHT=0x1cffffff, SHADE=0x52000000, EDGE=0xff050606;

    static Font font(){return Minecraft.getInstance().font;}
    static String tr(String name){return Component.translatable("flightblocks.ui."+name).getString();}
    static String name(Weapon weapon){return Component.translatable("item.flightblocks."+weapon.id).getString();}
    static String storeName(Avionics s,int i){
        return name(s.slots[i])+(s.jet.variant==FlightBlocks.F22?RaptorBay.side(i):"");
    }
    static String typed(Avionics s,int i){
        Weapon w=s.slots[i];
        return storeName(s,i)+(w.ground()||w==Weapon.MICA?"":" "+w.seekerName());
    }
    static String fit(String text,int w){return font().plainSubstrByWidth(text,Math.max(0,w));}
    static void text(GuiGraphics g,String text,int x,int y,int c){g.drawString(font(),text,x,y,c,true);}
    static void right(GuiGraphics g,String text,int x,int y,int c){text(g,text,x-font().width(text),y,c);}
    static void center(GuiGraphics g,String label,int x,int y,int w,int c){
        String s=fit(label,w-4);
        text(g,s,x+(w-font().width(s))/2,y,c);
    }
    static void bar(GuiGraphics g,int x,int y,int w,float fraction,int c){
        g.fill(x,y,x+w,y+2,EDGE);
        int n=Math.round(w*Math.clamp(fraction,0f,1f));
        if(n>0)g.fill(x,y,x+n,y+2,c);
    }
    static void backdrop(GuiGraphics g,int w,int h){
        g.fill(0,0,w,h,0xe60b0c0d);
    }
    static void panel(GuiGraphics g,int x,int y,int w,int h,int color){
        g.fill(x,y,x+w,y+h,color);
    }
    /** Plate with a light upper left and a dark lower right edge, like a block in the inventory. */
    static void box(GuiGraphics g,int x,int y,int w,int h,int fill,int edge){
        g.fill(x+1,y+1,x+w-1,y+h-1,fill);
        g.renderOutline(x,y,w,h,edge);
        bevel(g,x+1,y+1,w-2,h-2,false);
    }
    private static void bevel(GuiGraphics g,int x,int y,int w,int h,boolean pressed){
        if(w<4||h<4)return;
        int a=pressed?SHADE:LIGHT,b=pressed?LIGHT:SHADE;
        g.fill(x,y,x+w,y+1,a);
        g.fill(x,y+1,x+1,y+h-1,a);
        g.fill(x,y+h-1,x+w,y+h,b);
        g.fill(x+w-1,y+1,x+w,y+h-1,b);
    }
    static void control(GuiGraphics g,int x,int y,int w,int h,String label,boolean on,boolean hot,boolean enabled){
        int fill=!enabled?FIELD:hot?HOVER:on?ACTIVE:BUTTON;
        g.fill(x+1,y+1,x+w-1,y+h-1,fill);
        g.renderOutline(x,y,w,h,!enabled?SOFT:hot?GREY:on?GOLD:EDGE);
        if(enabled)bevel(g,x+1,y+1,w-2,h-2,on);
        center(g,label,x+2,y+(h-8)/2,w-4,!enabled?DIM:on?GOLD:WHITE);
    }
    static void icon(GuiGraphics g,String id,int x,int y,int w,int h){
        g.blit(FlightBlocks.id("textures/overlay/"+id+".png"),x,y,w,h,27,5,160,41,300,64);
    }
    static void store(GuiGraphics g,Avionics s,int i,int x,int y,int w,int h,boolean hot){
        boolean selected=!s.gunMode&&s.selected==i;
        int accent=s.ammo[i]==0?RED:selected?GOLD:GREY;
        box(g,x,y,w,h,hot?HOVER:selected?ACTIVE:GLASS,hot?GREY:selected?GOLD:SOFT);
        String label=typed(s,i);
        if(s.slots[i]==Weapon.STORM && font().width(label)>w-42)label="Storm";
        int iw=Math.min(48,Math.min((h-4)*20/7,w-22-font().width(label)));
        if(iw>=20)icon(g,s.slots[i].id,x+5,y+(h-iw/4)/2,iw,iw/4);
        else iw=0;
        int tx=x+iw+7;
        boolean tall=h>=25;
        text(g,fit(label,w-iw-22),tx,y+(tall?5:(h-8)/2),selected?WHITE:GREY);
        right(g,""+s.ammo[i],x+w-5,y+(tall?5:(h-8)/2),accent);
        if(tall){
            int n=Weapon.capacity(s.jet.variant,i),step=(w-iw-12)/n;
            for(int k=0;k<n;k++)g.fill(tx+k*step,y+h-7,tx+(k+1)*step-2,y+h-4,
                (s.racks[i]&(1<<k))!=0?accent:DIM);
        }
    }
    static class Key extends Button {
        private final BooleanSupplier selected;
        Key(int x,int y,int w,int h,String label,Runnable action,BooleanSupplier selected){
            super(x,y,w,h,Component.literal(label),b->action.run(),DEFAULT_NARRATION);
            this.selected=selected;
        }
        Key(int x,int y,int w,int h,String label,Runnable action){
            this(x,y,w,h,label,action,()->false);
        }
        @Override public void renderWidget(GuiGraphics g,int mx,int my,float t){
            control(g,getX(),getY(),getWidth(),getHeight(),getMessage().getString(),selected.getAsBoolean(),isHoveredOrFocused(),active);
        }
    }
}
