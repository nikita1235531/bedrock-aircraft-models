package flightblocks;

import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class RoundRenderer extends ThrownItemRenderer<VehicleRound> {
    private static final ResourceLocation GLOW=FlightBlocks.id("textures/entity/round_glow.png");
    RoundRenderer(EntityRendererProvider.Context c){super(c);}
    @Override public void render(VehicleRound round,float yaw,float t,PoseStack pose,MultiBufferSource buffers,int light){
        if(!round.luminous()){super.render(round,yaw,t,pose,buffers,light);return;}
        double distance=Math.sqrt(entityRenderDispatcher.distanceToSqr(round));
        var motion=round.getDeltaMovement();
        var tail=round.tailOffset();
        pose.pushPose();
        pose.translate(tail.x,tail.y,tail.z);
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotation((float)Math.atan2(motion.x,motion.z)));
        pose.mulPose(com.mojang.math.Axis.XP.rotation((float)-Math.atan2(motion.y,motion.horizontalDistance())));
        boolean buk=round.body()==VehicleRound.BUK;
        float scale=buk?4:4.6f;
        pose.scale(scale,scale,scale);
        if(buk)pose.translate((8-4.82)/16,(8-9.48)/16,(8-1.17)/16);
        else{
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
            pose.translate(0,.45,0);
        }
        String id=buk?"buk_flight":round.body()==VehicleRound.K?"iskander_k_decor":"iskander_m_decor";
        FleetRenderer.drawPart(id,round.getItem(),pose,buffers,light);
        pose.popPose();
        float r=(float)Math.clamp(distance*.014,.21,3.2);
        float flicker=1+.046f*(float)Math.sin((round.tickCount+t)*1.61+round.getId());
        var v=buffers.getBuffer(RenderType.beaconBeam(GLOW,true));
        pose.pushPose();
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        // Soft amber spill and a small hot centre, stretched along the visible path.
        var camera=entityRenderDispatcher.camera;
        double x=-motion.dot(new Vec3(camera.getLeftVector())),y=motion.dot(new Vec3(camera.getUpVector()));
        float side=(float)Math.min(1,Math.hypot(x,y)/Math.max(.001,motion.length()));
        pose.mulPose(com.mojang.math.Axis.ZP.rotation((float)Math.atan2(y,x)));
        disc(v,pose,r*3.4f*flicker,r*3.4f*flicker,0,42);
        disc(v,pose,r*1.9f*flicker,r*1.9f*flicker,0,104);
        disc(v,pose,r*(.87f+.75f*side),r*.85f,-r*.42f*side,242);
        disc(v,pose,r*.65f,r*.63f,0,255);
        pose.popPose();
        pose.popPose();
    }
    private static void disc(VertexConsumer v,PoseStack pose,float width,float height,float offset,int alpha){
        for(int i=0;i<4;i++){
            int u=i==1||i==2?1:0,w=i<2?1:0;
            v.addVertex(pose.last(),offset+(2*u-1)*width,(1-2*w)*height,0).setColor(255,255,255,alpha).setUv(u,w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,0,1);
        }
    }
}
