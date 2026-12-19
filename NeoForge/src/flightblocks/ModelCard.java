package flightblocks;

import com.mojang.math.Axis;
import com.mojang.blaze3d.systems.RenderSystem;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.BedrockModelRenderTypes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Orbit state belongs to this screen only. Never mutate the world model. */
final class ModelCard {
    private float turn=62, tilt=18, zoom=1;
    private boolean spinning=true,dragged;
    boolean held;
    private long previous;
    static ModelCard planView(){
        ModelCard card=new ModelCard();
        card.turn=90; card.tilt=90; card.spinning=false;
        return card;
    }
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
    boolean render(GuiGraphics g,int x,int y,int w,int h,float age) {
        return render(g,x,y,w,h,age,"storm_shadow");
    }

    boolean render(GuiGraphics g,int x,int y,int w,int h,float age,String id) {
        boolean storm = id.equals("storm_shadow");
        boolean aircraft=id.startsWith("su_") || id.startsWith("mig_");
        String folder=aircraft?"vehicle/":"projectile/";
        var geometry = storm ? StormRenderer.MODEL : net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("flightblocks","models/bedrock/"+folder+id.replace("_ua","")+".geo.json");
        var skin = storm ? StormRenderer.SKIN : net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("flightblocks","textures/bedrock/"+folder+id+".png");
        var baked=StoreRenderer.localModel(geometry);
        if(baked==null)return false;
        long now=System.nanoTime();
        if(previous!=0 && !held && spinning)turn=(turn+Math.clamp((now-previous)*1e-9f,0f,.08f)*24f)%360;
        previous=now;
        var model=baked.createInstance();
        if (storm) StormRenderer.poseModel(model::getBone, age);
        float scale=tilt==90 ? Math.min(w/5.95f,h/4.55f)
            : Math.min(w/5.95f,h/(1.1f+5.25f*(float)Math.abs(Math.sin(Math.toRadians(tilt)))))*zoom;
        if(aircraft){
            AirframePose.apply(model::getBone,new FlightMotion(),0);
            for(String part:new String[]{"move_fb_displays","move_fb_glass","move_fb_windscreen","move_fb_jet_l","move_fb_jet_r"}){
                var bone=model.getBone(part);
                if(bone!=null)bone.visible=false;
            }
            scale=Math.min(w/27f,h/(10+19*(float)Math.abs(Math.sin(Math.toRadians(tilt)))))*zoom;
            bay(g,x,y,w,h);
        }else{
            g.fillGradient(x,y,x+w,y+h,0xff19374a,0xff0a1926);
            for(int px=x+8;px<x+w;px+=12)g.fill(px,y,px+1,y+h,0x1634aac4);
            for(int py=y+6;py<y+h;py+=12)g.fill(x,py,x+w,py+1,0x1634aac4);
        }
        g.flush();
        g.enableScissor(x,y,x+w,y+h);
        var pose=g.pose();
        pose.pushPose();
        try {
            pose.translate(x+w*.5,y+h*.51,140);
            pose.scale(scale,-scale,scale);
            pose.mulPose(Axis.XP.rotationDegrees(tilt));
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            if(aircraft)pose.translate(0,-2.5,0);
            if (storm) pose.mulPose(Axis.XP.rotationDegrees(IntroPose.tilt(age)));
            RenderSystem.enableDepthTest();
            var buffers=net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource();
            model.renderToBuffer(pose,buffers,RenderType.entityCutoutNoCull(skin),
                BedrockModelRenderTypes.polyMeshCutout(skin),0xf000f0,OverlayTexture.NO_OVERLAY);
            buffers.endBatch();
        } finally {
            pose.popPose();
            g.disableScissor();
            RenderSystem.enableDepthTest();
        }
        return true;
    }

    private static void bay(GuiGraphics g,int x,int y,int w,int h){
        int floor=y+h*2/3;
        g.fillGradient(x,y,x+w,floor,0xff15222d,0xff526575);
        int step=Math.max(16,w/10);
        for(int i=x;i+step<=x+w;i+=step){
            g.fill(i,y,i+2,floor,0xff1a2a36);
            g.fillGradient(i+3,y+h/8,i+step-1,y+h/4,0xffb3dae7,0xff628191);
            g.fill(i,y+h/5,i+step,y+h/5+1,0xff35495a);
            g.fill(i+3,floor-3,i+step-1,floor-2,0xffffbf63);
        }
        g.fillGradient(x,floor,x+w,y+h,0xff40515d,0xff172732);
        for(int n=1;n<6;n++){
            int py=floor+(y+h-floor)*n*n/36;
            g.fill(x,py,x+w,py+1,0x40101b24);
        }
        for(int n=0;n<8;n++){
            int half=w*(36-2*n)/100,cy=y+h*3/4;
            g.fill(x+w/2-half,cy-1-n,x+w/2+half,cy+1+n,0x14040910);
        }
    }
}
