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
        var geometry = storm ? StormRenderer.MODEL : net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("flightblocks","models/bedrock/projectile/"+id+".geo.json");
        var skin = storm ? StormRenderer.SKIN : net.minecraft.resources.ResourceLocation
            .fromNamespaceAndPath("flightblocks","textures/bedrock/projectile/"+id+".png");
        var baked=StoreRenderer.localModel(geometry);
        if(baked==null)return false;
        long now=System.nanoTime();
        if(previous!=0 && !held && spinning)turn=(turn+Math.clamp((now-previous)*1e-9f,0f,.08f)*24f)%360;
        previous=now;
        var model=baked.createInstance();
        if (storm) StormRenderer.poseModel(model::getBone, age);
        float scale=tilt==90 ? Math.min(w/5.95f,h/4.55f)
            : Math.min(w/5.95f,h/(1.1f+5.25f*(float)Math.abs(Math.sin(Math.toRadians(tilt)))))*zoom;
        g.fillGradient(x,y,x+w,y+h,0xff19374a,0xff0a1926);
        for(int px=x+8;px<x+w;px+=12)g.fill(px,y,px+1,y+h,0x1634aac4);
        for(int py=y+6;py<y+h;py+=12)g.fill(x,py,x+w,py+1,0x1634aac4);
        g.flush();
        g.enableScissor(x,y,x+w,y+h);
        var pose=g.pose();
        pose.pushPose();
        try {
            pose.translate(x+w*.5,y+h*.51,140);
            pose.scale(scale,-scale,scale);
            pose.mulPose(Axis.XP.rotationDegrees(tilt));
            pose.mulPose(Axis.YP.rotationDegrees(turn));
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
}
