package flightblocks;

import com.mojang.math.Axis;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphics;

/** Orbit state belongs to this screen only. Never mutate the world model. */
final class ModelCard {
    private float turn=62, tilt=18, zoom=1;
    private boolean spinning=true,dragged;
    boolean held;
    private long previous;
    void press(){held=true;dragged=false;}
    void release(){
        if(held && !dragged)spinning=!spinning;
        held=false;
    }
    void rotate(double dx,double dy){
        if(!held || (dx==0 && dy==0))return;
        dragged=true;
        spinning=false;
        turn=(turn+(float)dx*1.6f)%360;
        tilt=Math.clamp(tilt+(float)dy,-75f,75f);
    }
    void zoom(double steps){zoom=Math.clamp(zoom*(float)Math.pow(1.12,steps),.65f,1.7f);}
    void reset(){turn=62;tilt=18;zoom=1;spinning=true;held=false;previous=0;}
    boolean render(GuiGraphics g,int x,int y,int w,int h,float age,String id) {

        Weapon weapon=Arrays.stream(Weapon.values()).filter(wpn->wpn.id.equals(id)).findFirst().orElse(null);
        if(weapon==null)return false;
        long now=System.nanoTime();
        if(previous!=0 && !held && spinning)turn=(turn+Math.clamp((now-previous)*1e-9f,0f,.08f)*24f)%360;
        previous=now;
        float scale=Math.min(w/5.95f,h/(1.1f+5.25f*(float)Math.abs(Math.sin(Math.toRadians(tilt)))))*zoom;
        g.fillGradient(x,y,x+w,y+h,0xff405265,0xff1a232e);
        for(int px=x+8;px<x+w;px+=12)g.fill(px,y,px+1,y+h,0x12c0d0e0);
        for(int py=y+6;py<y+h;py+=12)g.fill(x,py,x+w,py+1,0x12c0d0e0);
        g.flush();
        g.enableScissor(x,y,x+w,y+h);
        var pose=g.pose();
        pose.pushPose();
        try {
            pose.translate(x+w*.5,y+h*.51,140);
            pose.scale(scale,-scale,scale);
            pose.mulPose(Axis.XP.rotationDegrees(tilt));
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            RenderSystem.enableDepthTest();
            var buffers=net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
            StoreRenderer.draw(weapon,age,pose,buffers,0xf000f0);
            buffers.endBatch();
        } finally {
            pose.popPose();
            g.disableScissor();
            RenderSystem.enableDepthTest();
        }
        return true;
    }

}
