package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import java.util.Arrays;

/** Union of projected skin triangles. Each ground pixel receives opacity only once. */
final class GroundShadow {
    private static final int SIDE=32;
    private final int[] mask=new int[SIDE*SIDE];
    private final Vector3f[] points={new Vector3f(),new Vector3f(),new Vector3f(),new Vector3f()};
    private static float edge(Vector3f a,Vector3f b,float x,float z){
        return (b.x-a.x)*(z-a.z)-(b.z-a.z)*(x-a.x);
    }
    private void triangle(Vector3f a,Vector3f b,Vector3f c,int scale){
        float area=edge(a,b,c.x,c.z);
        if(Math.abs(area)<.001f)return;
        int left=Math.max(0,Mth.floor(Math.min(a.x,Math.min(b.x,c.x))));
        int top=Math.max(0,Mth.floor(Math.min(a.z,Math.min(b.z,c.z))));
        int right=Math.min(SIDE*scale,Mth.ceil(Math.max(a.x,Math.max(b.x,c.x))));
        int bottom=Math.min(SIDE*scale,Mth.ceil(Math.max(a.z,Math.max(b.z,c.z))));
        for(int z=top;z<bottom;z++)for(int x=left;x<right;x++){
            float u=x+.5f,v=z+.5f;
            if(edge(a,b,u,v)*area>=0&&edge(b,c,u,v)*area>=0&&edge(c,a,u,v)*area>=0)
                mask[z/scale*SIDE+x/scale]|=1<<(z%scale*scale+x%scale);
        }
    }
    void draw(JetRenderer renderer,Jet j,float time,PoseStack stack,MultiBufferSource buffers){
        var mc=Minecraft.getInstance();
        if(!PresentationOptions.shadows||!mc.options.entityShadows().get()||j.isInvisible()
                ||mc.level==null||mc.level.getEntity(j.getId())!=j||mc.screen instanceof LoadoutScreen)return;
        var pos=j.getPosition(time);
        int x0=Mth.floor(pos.x)-SIDE/2,z0=Mth.floor(pos.z)-SIDE/2,y0=Mth.floor(pos.y+1);
        int scale=PresentationOptions.quality==1?2:4;
        Arrays.fill(mask,0);
        PoseStack local=new PoseStack();
        local.scale(scale,scale,scale);
        local.translate(pos.x-x0,0,pos.z-z0);
        local.mulPose(j.rotation(time));
        local.translate(0,-Jet.AXIS,0);
        for(var part:renderer.parts.values()){
            if(part.material()!=0||part.vertices().length==0)continue;
            local.pushPose();
            if(renderer.apply(local,part,j,time,0)){
                var matrix=local.last().pose();
                float[] v=part.vertices();
                for(int i=0;i+35<v.length;i+=36){
                    for(int k=0;k<4;k++){
                        int n=i+9*k;
                        matrix.transformPosition(v[n],v[n+1],v[n+2],points[k]);
                    }
                    triangle(points[0],points[1],points[2],scale);
                    triangle(points[0],points[2],points[3],scale);
                }
            }
            local.popPose();
        }
        var block=new BlockPos.MutableBlockPos();
        var out=buffers.getBuffer(RenderType.debugQuads());
        var m=stack.last().pose();
        float step=1f/scale;
        for(int i=0;i<mask.length;i++){
            int bits=mask[i];
            if(bits==0)continue;
            int x=x0+i%SIDE,z=z0+i/SIDE;
            if(!mc.level.hasChunkAt(block.set(x,y0,z)))continue;
            for(int y=y0;y>=y0-15;y--){
                var state=mc.level.getBlockState(block.set(x,y,z));
                if(state.isAir())continue;
                if(!state.getFluidState().isEmpty())break;
                var shape=state.getCollisionShape(mc.level,block);
                if(shape.isEmpty())continue;
                double surface=y+shape.max(Direction.Axis.Y);
                float h=(float)(surface-pos.y);
                if(h>1.25f)break;
                int alpha=(int)(85*Math.clamp(1+h/14f,0f,1f));
                if(alpha<=1)break;
                int color=alpha<<24|0x0b121d;
                h+=.009f;
                for(int b=0;b<scale*scale;b++)if((bits&(1<<b))!=0){
                    float l=(float)(x-pos.x)+b%scale*step,t=(float)(z-pos.z)+b/scale*step;
                    out.addVertex(m,l,h,t).setColor(color);
                    out.addVertex(m,l,h,t+step).setColor(color);
                    out.addVertex(m,l+step,h,t+step).setColor(color);
                    out.addVertex(m,l+step,h,t).setColor(color);
                }
                break;
            }
        }
    }
}
