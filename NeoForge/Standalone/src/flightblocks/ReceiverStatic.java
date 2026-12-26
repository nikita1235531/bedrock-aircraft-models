package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** One small reusable noise layer, updated at game tick rate only while the screen is visible. */
final class ReceiverStatic {
    static final ResourceLocation ID=FlightBlocks.id("receiver_static");
    private static final int WIDTH=192,HEIGHT=144;
    private static DynamicTexture texture;
    private static int lastTick;
    private static final float[] drift=new float[36];

    static void release(){
        if(texture==null)return;
        Minecraft.getInstance().getTextureManager().release(ID);
        texture=null;
    }

    static float[] update(int tick,float strength){
        if(texture!=null && lastTick==tick)return drift;
        if(texture==null){
            texture=new DynamicTexture(WIDTH,HEIGHT,false);
            Minecraft.getInstance().getTextureManager().register(ID,texture);
        }
        lastTick=tick;
        var pixels=texture.getPixels();
        int seed=tick*0x9e3779b9+17;
        int sweep=Math.floorMod(tick*3,HEIGHT);
        for(int y=0;y<HEIGHT;y++){
            seed=seed*1664525+1013904223;
            int roll=Math.floorMod(y-sweep,HEIGHT);
            int bias=((seed>>>26)-32)/2+(y%2==0?7:-7);
            if(roll<10)bias+=42-5*roll;
            if((y&3)==0){
                float shift=((seed>>>16)/65535f-.5f)*(roll<14?.25f:.055f);
                drift[y/4]=shift*strength*strength;
            }
            int previous=128;
            for(int x=0;x<WIDTH;x++){
                seed^=seed<<13;
                seed^=seed>>>17;
                seed^=seed<<5;
                int sample=seed>>>24;
                int gray=Math.clamp((3*sample+previous)/4+bias,0,249);
                previous=sample;
                pixels.setPixelRGBA(x,y,0xff000000|((gray+6)<<16)|((gray+2)<<8)|gray);
            }
        }
        texture.upload();
        return drift;
    }
}
