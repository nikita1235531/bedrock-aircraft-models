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
        float r=(float)Math.clamp(distance*.024,.29,3.8);
        var v=buffers.getBuffer(RenderType.beaconBeam(GLOW,true));
        if(round.path!=null){
            Vec3 head=round.getPosition(t);
            Vec3 eye=entityRenderDispatcher.camera.getPosition().subtract(head);
            Vec3 a=Vec3.ZERO;
            for(int i=0;i<round.path.length;i++){
                var point=round.path[Math.floorMod(round.cursor-1-i,round.path.length)];
                if(point==null)break;
                Vec3 b=point.subtract(head);
                Vec3 side=eye.subtract(a).cross(b.subtract(a)).normalize();
                if(side.lengthSqr()>.1&&b.distanceToSqr(a)<36){
                    double size=.235+.009*i;
                    int alpha=218-i*6;
                    edge(v,pose,a.add(side.scale(size)),alpha,0);
                    edge(v,pose,a.subtract(side.scale(size)),alpha,1);
                    edge(v,pose,b.subtract(side.scale(size+.009)),alpha-6,1);
                    edge(v,pose,b.add(side.scale(size+.009)),alpha-6,0);
                }
                a=b;
            }
        }
        pose.pushPose();
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        for(int i=0;i<4;i++){
            int u=i==1||i==2?1:0,w=i<2?1:0;
            v.addVertex(pose.last(),(2*u-1)*r,(1-2*w)*r,0).setColor(-1).setUv(u,w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,0,1);
        }
        pose.popPose();
    }
    private static void edge(VertexConsumer v,PoseStack pose,Vec3 p,int alpha,float u){
        v.addVertex(pose.last(),(float)p.x,(float)p.y,(float)p.z).setColor(240,250,255,alpha)
            .setUv(.21f+.58f*u,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,0,1);
    }
}
