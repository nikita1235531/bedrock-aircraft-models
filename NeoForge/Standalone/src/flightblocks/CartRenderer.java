package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.*;

final class CartRenderer extends EntityRenderer<StoreCart> {
    CartRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=.7f;}
    @Override public ResourceLocation getTextureLocation(StoreCart c){return FlightBlocks.id("textures/trolley.png");}
    static void box(PoseStack p,MultiBufferSource b,int l,Block block,double x,double y,double z,float w,float h,float d){
        p.pushPose();
        p.translate(x-w*.5,y-h*.5,z-d*.5);
        p.scale(w,h,d);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),p,b,l,OverlayTexture.NO_OVERLAY);
        p.popPose();
    }
    private final java.util.Map<String,java.util.Collection<JetRenderer.Part>> frames=new java.util.HashMap<>();
    @Override public void render(StoreCart cart,float yaw,float t,PoseStack p,MultiBufferSource b,int l){
        var w=CartLoad.at(cart.cargo(),0);
        int count=CartLoad.size(cart.cargo());
        String key=w==null||count>1?"empty":w.id;
        var parts=frames.computeIfAbsent(key,k->JetRenderer.load(FlightBlocks.id("trolley/"+k+".mesh")).values());
        p.pushPose();
        p.mulPose(Axis.YP.rotationDegrees(-yaw));
        var out=b.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(getTextureLocation(cart)));
        for(var part:parts){
            p.pushPose();
            if(part.name().startsWith("wheel_")){
                p.translate(part.x(),part.y(),part.z());
                p.mulPose(Axis.XP.rotation(cart.oldWheel+(cart.wheel-cart.oldWheel)*t));
                p.translate(-part.x(),-part.y(),-part.z());
            }
            float[] v=part.vertices();
            for(int i=0;i<v.length;i+=9)
                out.addVertex(p.last(),v[i],v[i+1],v[i+2]).setColor(0xffffffff).setUv(v[i+3],v[i+4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p.last(),v[i+5],v[i+6],v[i+7]);
            p.popPose();
        }
        for(int i=0;i<count;i++){
            var store=CartLoad.at(cart.cargo(),i);
            if(store==null)continue;
            CartFit fit=CartFit.of(store);
            float scale=count==1?fit.scale():.31f;
            p.pushPose();
            p.translate((i-(count-1)*.5)*.25,count==1?fit.height():.86,0);
            p.mulPose(Axis.YP.rotationDegrees(180));
            p.scale(scale,scale,scale);
            StoreRenderer.draw(store,0,p,b,l);
            p.popPose();
        }
        var mc=Minecraft.getInstance();
        if(mc.player!=null&&cart.grip()==mc.player.getId()&&mc.options.getCameraType().isFirstPerson()
            &&mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer renderer){
            var model=renderer.getModel();
            var skin=b.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(mc.player.getSkin().texture()));
            for(int side=-1;side<=1;side+=2){
                var arm=side<0?model.rightArm:model.leftArm;
                var saved=arm.storePose();
                boolean visible=arm.visible;
                p.pushPose();
                try{
                    arm.visible=true;
                    arm.setPos(0,0,0);
                    arm.setRotation(0,0,0);
                    p.translate(side*.29,1.22,-CartFit.of(w).length()*.5-.25);
                    float reach=1-cart.gripProgress(t);
                    float sway=side*3f*(float)Math.sin(cart.oldWheel+(cart.wheel-cart.oldWheel)*t);
                    p.translate(0,-.34*reach,-.26*reach);
                    p.mulPose(Axis.XP.rotationDegrees(106+32*reach+sway));
                    p.translate(0,-.59,0);
                    arm.render(p,skin,l,OverlayTexture.NO_OVERLAY);
                }finally{arm.loadPose(saved);arm.visible=visible;p.popPose();}
            }
        }
        p.popPose();
    }
}
