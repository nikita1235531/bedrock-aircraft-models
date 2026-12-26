package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;

/** Shared tablet, loadout and in-flight instrument drawing in scaled GUI pixels. */
final class Deck {
    static final int DARK=0xff081017, PANEL=0xff12232d, FIELD=0xff0b1821, BUTTON=0xff1b303e,
        HOVER=0xff2a4856, ACTIVE=0xff143d43, LINE=0xff48626f, SOFT=0xff2b414e,
        ACCENT=0xff62e5d2, RED=0xffff6860, GOLD=0xffffc165, CYAN=0xffb0ddea,
        WHITE=0xfff1f3f5, GREY=0xffc2cad0, DIM=0xff9bb0ba, GLASS=0xd410151a;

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
    static void text(GuiGraphics g,String text,int x,int y,int c){g.drawString(font(),text,x,y,c,false);}
    static void right(GuiGraphics g,String text,int x,int y,int c){text(g,text,x-font().width(text),y,c);}
    static void center(GuiGraphics g,String label,int x,int y,int w,int c){
        String s=fit(label,w-4);
        text(g,s,x+(w-font().width(s))/2,y,c);
    }
    static void bar(GuiGraphics g,int x,int y,int w,float fraction,int c){
        g.fill(x,y,x+w,y+2,SOFT);
        int n=Math.round(w*Math.clamp(fraction,0f,1f));
        if(n>0)g.fill(x,y,x+n,y+2,c);
    }
    static void backdrop(GuiGraphics g,int w,int h){
        g.fillGradient(0,0,w,h,PANEL,DARK);
        for(int i=0;i<w;i+=24)panel(g,i,0,1,h,0x0b9bdede);
        for(int i=0;i<h;i+=24)panel(g,0,i,w,1,0x0b9bdede);
    }
    static void panel(GuiGraphics g,int x,int y,int w,int h,int color){
        g.fill(x,y,x+w,y+h,color);
    }
    static void box(GuiGraphics g,int x,int y,int w,int h,int fill,int edge){
        g.fill(x+1,y+1,x+w-1,y+h-1,fill);
        g.renderOutline(x,y,w,h,edge);
    }
    static void control(GuiGraphics g,int x,int y,int w,int h,String label,boolean on,boolean hot,boolean enabled){
        int fill=!enabled?FIELD:hot?HOVER:on?ACTIVE:BUTTON;
        int border=!enabled?SOFT:hot?GOLD:on?ACCENT:LINE;
        box(g,x,y,w,h,fill,border);
        if(enabled)panel(g,x+1,y+1,w-2,1,0x16ffffff);
        if(enabled&&on)g.fill(x+1,y+1,x+3,y+h-1,ACCENT);
        center(g,label,x+2,y+(h-8)/2,w-4,!enabled?DIM:on?ACCENT:WHITE);
    }
    static void icon(GuiGraphics g,String id,int x,int y,int w,int h){
        g.blit(FlightBlocks.id("textures/overlay/"+id+".png"),x,y,w,h,27,5,160,41,300,64);
    }
    static void store(GuiGraphics g,Avionics s,int i,int x,int y,int w,int h,boolean hot){
        boolean selected=!s.gunMode&&s.selected==i;
        int accent=s.ammo[i]==0?RED:selected?ACCENT:GREY;
        box(g,x,y,w,h,hot?HOVER:selected?ACTIVE:GLASS,hot?WHITE:selected?ACCENT:SOFT);
        if(selected)panel(g,x+1,y+1,2,h-2,accent);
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
        private long entered;
        Key(int x,int y,int w,int h,String label,Runnable action,BooleanSupplier selected){
            super(x,y,w,h,Component.literal(label),b->action.run(),DEFAULT_NARRATION);
            this.selected=selected;
        }
        Key(int x,int y,int w,int h,String label,Runnable action){
            this(x,y,w,h,label,action,()->false);
        }
        @Override public void renderWidget(GuiGraphics g,int mx,int my,float t){
            control(g,getX(),getY(),getWidth(),getHeight(),getMessage().getString(),selected.getAsBoolean(),isHoveredOrFocused(),active);
            if(!isHoveredOrFocused()||!active){entered=0;return;}
            long now=System.nanoTime();
            if(entered==0)entered=now;
            int width=(int)((getWidth()-2)*Math.min(1,(now-entered)/130000000f));
            if(width>0)panel(g,getX()+1,getY()+getHeight()-2,width,1,GOLD);
        }
    }
}
