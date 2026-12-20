package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;

/** Shared tablet, hangar and in-flight instrument drawing in scaled GUI pixels. */
final class Deck {
    static final int DARK=0xff121920, PANEL=0xff202a34, FIELD=0xff171f28, BUTTON=0xff303c48,
        HOVER=0xff435362, ACTIVE=0xff394653, LINE=0xff495765, SOFT=0xff2e3b46,
        ACCENT=0xffffbf63, RED=0xffff6259, GOLD=0xffffd681, CYAN=0xff89caff,
        WHITE=0xfff5f6f7, GREY=0xffbac6d0, DIM=0xff697d8b, GLASS=0xb4111922;

    static Font font(){return Minecraft.getInstance().font;}
    static String tr(String name){return Component.translatable("flightblocks.ui."+name).getString();}
    static String name(Weapon weapon){return Component.translatable("entity.flightblocks."+weapon.id).getString();}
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
        g.fillGradient(0,0,w,h,0xff29343f,DARK);
        g.fill(0,0,w,1,LINE);
    }
    static void box(GuiGraphics g,int x,int y,int w,int h,int fill,int edge){
        g.fill(x,y,x+w,y+h,fill);
        g.renderOutline(x,y,w,h,edge);
    }
    static void control(GuiGraphics g,int x,int y,int w,int h,String label,boolean on,boolean hot,boolean enabled){
        g.fill(x,y,x+w,y+h,!enabled?FIELD:hot?HOVER:on?ACTIVE:BUTTON);
        g.fill(x,y+h-1,x+w,y+h,!enabled?SOFT:on?ACCENT:hot?WHITE:LINE);
        center(g,label,x,y+(h-8)/2,w,!enabled?GREY:on?GOLD:WHITE);
    }
    static void icon(GuiGraphics g,String id,int x,int y,int w,int h){
        g.blit(FlightBlocks.id("textures/overlay/"+id+".png"),x,y,w,h,27,5,160,41,300,64);
    }
    static void store(GuiGraphics g,Avionics s,int i,int x,int y,int w,int h,boolean hot){
        boolean selected=s.selected==i;
        int accent=s.ammo[i]==0?RED:selected?ACCENT:GREY;
        box(g,x,y,w,h,hot?HOVER:selected?ACTIVE:GLASS,hot?WHITE:selected?ACCENT:SOFT);
        if(selected)g.fill(x,y,x+3,y+h,accent);
        String label=name(s.slots[i]);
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
