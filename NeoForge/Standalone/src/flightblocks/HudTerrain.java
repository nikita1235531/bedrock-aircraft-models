package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Sample only the client journal. Avoid chunk requests and per-frame texture uploads. */
final class HudTerrain {
    private static final int SIZE=96;
    private static DynamicTexture image;
    private static ResourceLocation texture;
    private static int originX,originZ,extent;
    private static long next;
    static void release(Minecraft mc){
        if(texture!=null)mc.getTextureManager().release(texture);
        image=null;
        texture=null;
    }
    static void draw(GuiGraphics g,Jet j,int x,int y,int side,int radius){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        long tick=mc.level.getGameTime();
        if(image==null){
            image=new DynamicTexture(SIZE,SIZE,false);
            texture=mc.getTextureManager().register("flightblocks_hud",image);
            extent=0;
        }
        int span=radius*3/2;
        if(tick>=next||tick<next-5||extent!=span||Math.abs(j.getX()-originX)>span-radius||
                Math.abs(j.getZ()-originZ)>span-radius){
            originX=j.getBlockX();
            originZ=j.getBlockZ();
            extent=span;
            next=tick+5;
            var pixels=image.getPixels();
            for(int v=0;v<SIZE;v++)for(int u=0;u<SIZE;u++){
                int wx=originX+(2*u+1-SIZE)*span/SIZE;
                int wz=originZ+(2*v+1-SIZE)*span/SIZE;
                int rgb=FlightTerrain.color(mc.level,wx,wz);
                int abgr=rgb==0?0xff3e3026:0xff000000|((rgb&255)<<16)|(rgb&0xff00)|((rgb>>16)&255);
                pixels.setPixelRGBA(u,v,abgr);
            }
            image.upload();
        }
        int pixels=HudLayout.pixel(2*span,side,radius);
        int u=x+(side-pixels)/2+HudLayout.pixel(originX-j.getX(),side,radius);
        int v=y+(side-pixels)/2+HudLayout.pixel(originZ-j.getZ(),side,radius);
        g.enableScissor(x,y,x+side,y+side);
        try{
            g.blit(texture,u,v,pixels,pixels,0,0,SIZE,SIZE,SIZE,SIZE);
        }finally{g.disableScissor();}
    }
}
