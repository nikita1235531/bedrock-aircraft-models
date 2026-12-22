package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.function.BooleanSupplier;

/** Shared tablet, loadout and in-flight instrument drawing in scaled GUI pixels. */
final class Deck {
    static final int DARK=0xff0a131b, PANEL=0xff172732, FIELD=0xff101e29, BUTTON=0xff243946,
        HOVER=0xff365260, ACTIVE=0xff21494d, LINE=0xff4d6976, SOFT=0xff314955,
        ACCENT=0xff6ff4ce, RED=0xffff695e, GOLD=0xffffce70, CYAN=0xff9eddef,
        WHITE=0xfff1f8fb, GREY=0xffbbd0d9, DIM=0xff819daa, GLASS=0xb0101f2b;

    static Font font(){return Minecraft.getInstance().font;}
    static String tr(String name){return Component.translatable("flightblocks.ui."+name).getString();}
    static String name(Weapon weapon){return Component.translatable("entity.flightblocks."+weapon.id).getString();}
    static String storeName(Avionics s,int i){
        return name(s.slots[i])+(s.jet.variant==FlightBlocks.F22?RaptorBay.side(i):"");
    }
    static String typed(Avionics s,int i){
        Weapon w=s.slots[i];
        return storeName(s,i)+(w.ground()||w==Weapon.MICA?"":" "+w.mode);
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
        g.fillGradient(0,0,w,h,0xff182c39,DARK);
        for(int i=0;i<w;i+=24)g.fill(i,0,i+1,h,0x0c9cddee);
        for(int i=0;i<h;i+=24)g.fill(0,i,w,i+1,0x0c9cddee);
        g.fill(0,0,w,1,LINE);
    }
    // Draw disjoint spans so translucent corners never darken from overdraw.
    static void rounded(GuiGraphics g,int x,int y,int w,int h,int radius,int color){
        int r=Math.min(radius,Math.min(w,h)/2);
        if(h>2*r)g.fill(x,y+r,x+w,y+h-r,color);
        for(int i=0;i<r;i++){
            double dy=r-i-.5;
            double offset=r-Math.sqrt(r*r-dy*dy);
            int pad=(int)Math.ceil(offset);
            int soft=(color&0xffffff)|((int)((color>>>24)*(pad-offset))<<24);
            for(int side=0;side<2;side++){
                int v=side==0?y+i:y+h-1-i;
                g.fill(x+pad,v,x+w-pad,v+1,color);
                g.fill(x+pad-1,v,x+pad,v+1,soft);
                g.fill(x+w-pad,v,x+w-pad+1,v+1,soft);
            }
        }
    }
    static void box(GuiGraphics g,int x,int y,int w,int h,int fill,int edge){
        int radius=Math.min(6,Math.min(w,h)/3);
        rounded(g,x,y,w,h,radius,edge);
        rounded(g,x+1,y+1,w-2,h-2,Math.max(0,radius-1),fill);
    }
    static void control(GuiGraphics g,int x,int y,int w,int h,String label,boolean on,boolean hot,boolean enabled){
        rounded(g,x,y,w,h,5,!enabled?FIELD:hot?HOVER:on?ACTIVE:BUTTON);
        if(enabled&&(hot||on))rounded(g,x+2,y+4,2,h-8,1,hot?WHITE:ACCENT);
        center(g,label,x,y+(h-8)/2,w,!enabled?DIM:on?ACCENT:WHITE);
    }
    static void icon(GuiGraphics g,String id,int x,int y,int w,int h){
        if(id.equals(Weapon.KH59M.id)){
            g.blit(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cruisemissiles","textures/item/missile_kh59m.png"),
                x+(w-h)/2,y,h,h,0,0,16,16,16,16);
            return;
        }
        g.blit(FlightBlocks.id("textures/overlay/"+id+".png"),x,y,w,h,27,5,160,41,300,64);
    }
    static void store(GuiGraphics g,Avionics s,int i,int x,int y,int w,int h,boolean hot){
        boolean selected=!s.gunMode&&s.selected==i;
        int accent=s.ammo[i]==0?RED:selected?ACCENT:GREY;
        box(g,x,y,w,h,hot?HOVER:selected?ACTIVE:GLASS,hot?WHITE:selected?ACCENT:SOFT);
        if(selected)rounded(g,x+1,y+4,3,h-8,1,accent);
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
