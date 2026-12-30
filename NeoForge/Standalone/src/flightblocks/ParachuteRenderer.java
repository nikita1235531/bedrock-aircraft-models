package flightblocks;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Sewn canopy gores, suspension lines, risers and harness. */
final class ParachuteRenderer extends EntityRenderer<Parachute> {
    @Override protected int getSkyLightLevel(Parachute entity,net.minecraft.core.BlockPos pos){return OpenSky.light(entity.level(),pos);}
    private static final ResourceLocation CLOTH=ResourceLocation.withDefaultNamespace("textures/block/white_wool.png");
    private static final int GORES=16;
    ParachuteRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=.42f;}
    @Override public ResourceLocation getTextureLocation(Parachute chute){return CLOTH;}
    private static void vertex(PoseStack pose,VertexConsumer out,Vector3f p,Vector3f normal,int color,int light,int u,int v){
        out.addVertex(pose.last(),p.x,p.y,p.z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(pose.last(),normal.x,normal.y,normal.z);
    }
    private static void quad(PoseStack pose,VertexConsumer out,Vector3f a,Vector3f b,Vector3f c,Vector3f d,int color,int light){
        var normal=new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a)).normalize();
        vertex(pose,out,a,normal,color,light,0,0);vertex(pose,out,b,normal,color,light,1,0);
        vertex(pose,out,c,normal,color,light,1,1);vertex(pose,out,d,normal,color,light,0,1);
    }
    private static void line(PoseStack pose,VertexConsumer out,Vector3f a,Vector3f b,float w,int color,int light){
        for(int i=0;i<2;i++){
            Vector3f e=i==0?new Vector3f(w,0,0):new Vector3f(0,0,w);
            quad(pose,out,new Vector3f(a).sub(e),new Vector3f(b).sub(e),
                new Vector3f(b).add(e),new Vector3f(a).add(e),color,light);
        }
    }
    private static Vector3f point(int column,int row,float progress){
        double angle=Math.PI*column/GORES;
        float bulge=(column&1)*.09f;
        double arc=(row==6?1.57:row*.269+.075);
        double radius=(2.91+bulge)*Math.sin(arc)*(.07+.93*progress);
        float y=(float)(2.35+progress*(1.59+(1.46+bulge)*Math.cos(arc))+(row==6?-.10:0));
        return new Vector3f((float)(Math.cos(angle)*radius),y,(float)(Math.sin(angle)*radius));
    }
    @Override public void render(Parachute chute,float yaw,float t,PoseStack pose,MultiBufferSource buffers,int light){
        float open=chute.openness(t);
        if(open<=.001f)return;
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(CLOTH));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotation((float)Math.sin((chute.tickCount+t)*.094)*.038f*open));
        for(int side:new int[]{-1,1}){
            var harness=new Vector3f(.29f*side,.58f,0);
            line(pose,out,harness,new Vector3f(.36f*side,1.63f,0),.044f,0xff293030,light);
        }
        for(int i=0;i<GORES*2;i++){
            int panel=i/2;
            if((i&1)==0){
                var riser=new Vector3f((float)Math.cos(i*Math.PI/GORES)>=0?.36f:-.36f,1.63f,0);
                line(pose,out,riser,point(i,6,open),.012f,0xff433f38,light);
            }
            for(int j=0;j<6;j++){
                int color=j==5?0xff263441:j==0?0xff933622:panel%4<2?0xffff6827:0xfff4eed6;
                quad(pose,out,point(i,j,open),point(i+1,j,open),point(i+1,j+1,open),point(i,j+1,open),color,light);
            }
        }
        pose.popPose();
    }
}
