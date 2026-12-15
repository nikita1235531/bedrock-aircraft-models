package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Client-only additive lighting. No temporary blocks or light-engine updates. */
final class AircraftLights {
    // Hot core and soft falloff using the endpoints of AMW's FireGlow palette.
    private static final float[] RADIUS={0,.12f,.23f,.30f,.36f,.42f,.54f,.72f,.96f};
    private static final int[] ALPHA={255,244,207,166,110,66,34,12,0};
    private static final int SEGMENTS=32;
    private static final float[] COS=new float[SEGMENTS], SIN=new float[SEGMENTS];
    static {
        for(int i=0;i<SEGMENTS;i++){
            double angle=2*Math.PI*i/SEGMENTS;
            COS[i]=(float)Math.cos(angle);
            SIN[i]=(float)Math.sin(angle);
        }
    }

    static float brightness(FlightPlane p,FlightMotion m,float partial) {
        return p.isWreck()?0:Atmosphere.lights(p).headlight(partial,m.gear);
    }

    static void beacon(FlightPlane p,PoseStack stack,MultiBufferSource buffers,float pulse) {
        if(pulse<.01f)return;
        // Fixed spine ahead of the movable air brake, in Bedrock pixels.
        float y=p.isSu24()?58.6f:p.isMig()?56.25f:63.1f;
        var pose=stack.last().pose();
        var center=pose.transformPosition(0,y/16,-18f/16,new org.joml.Vector3f());
        var out=buffers.getBuffer(RenderType.lightning());
        float radius=.28f*pose.getScale(new org.joml.Vector3f()).x;
        for(int i=0;i<12;i++){
            double a=i*Math.PI/6,b=(i+1)*Math.PI/6;
            for(int j=0;j<4;j++) {
                double angle=j<2?a:b;
                boolean core=j==0 || j==3;
                float r=core?0:radius;
                out.addVertex(center.x+r*(float)Math.cos(angle),center.y+r*(float)Math.sin(angle),center.z)
                    .setColor(255,32,12,core?(int)(255*pulse):0);
            }
        }
    }

    static float radiance(float ignition,float throttle,float flame) {
        float hot=ignition*(1.15f+.9f*FlightMotion.ease(throttle));
        return Math.clamp(hot+(1-hot)*flame,0f,1f);
    }

    static void nozzle(PoseStack stack,MultiBufferSource buffers,float x,float y,float z,float glow,float time) {
        if(glow<=.005f)return;
        var out=buffers.getBuffer(RenderType.lightning());
        float intensity=glow*(.97f+.03f*(float)Math.sin(time*1.77+x));
        var pose=stack.last().pose();
        for(int j=0;j<RADIUS.length-1;j++){
            for(int i=0;i<SEGMENTS;i++){
                int next=(i+1)%SEGMENTS;
                rim(out,pose,x,y,z,i,j,intensity);
                rim(out,pose,x,y,z,i,j+1,intensity);
                rim(out,pose,x,y,z,next,j+1,intensity);
                rim(out,pose,x,y,z,next,j,intensity);
            }
        }
    }

    private static void rim(VertexConsumer out,Matrix4f pose,float x,float y,float z,
                            int sector,int band,float intensity) {
        float r=RADIUS[band];
        float age=FlightMotion.ease(r/.72f);
        // Keep the core inside the lip and let the halo widen as the engine brightens.
        float radius=r+Math.max(0,r-.36f)*.48f*(intensity-1);
        out.addVertex(pose,x+COS[sector]*radius,y+SIN[sector]*radius,z)
                .setColor(Math.round(255-71*age),Math.round(117-91*age),Math.round(14-11*age),
                          Math.round(ALPHA[band]*intensity));
    }

    static double falloff(double forward,double lateral) {
        double f=Math.max(0,1-forward*forward/36-lateral*lateral/9);
        return f*f;
    }

    static void project(FlightPlane p,float partial,float brightness,PoseStack stack,MultiBufferSource buffers) {
        Vec3 origin=p.getPosition(partial);
        if(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(origin)>96*96)return;
        var level=p.level();
        var matrix=p.getVehicleTransform(partial);
        // Midpoint of the paired lamps on the nose strut, in vehicle coordinates.
        double z=(p.isMig()?69.576:p.isSu24()?92.136:78.376)/16;
        double y=(p.isSu24()?13.899662:13.984)/16;
        var a=p.transformPosition(matrix,0,y,z);
        var b=p.transformPosition(matrix,0,y-6,z+42);
        Vec3 start=new Vec3(a.x,a.y,a.z),end=new Vec3(b.x,b.y,b.z);
        if(end.y>=start.y)return;
        var hit=level.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.BLOCK || hit.getDirection()!=Direction.UP)return;
        Vec3 center=hit.getLocation();
        Vec3 dir=end.subtract(start).multiply(1,0,1).normalize();
        if(dir.lengthSqr()<.9)return;
        double sky=level.getBrightness(LightLayer.SKY,hit.getBlockPos().above())-level.getSkyDarken();
        double gain=brightness*(170-8*Math.max(0,sky))*(1-start.distanceTo(center)/46);
        var out=buffers.getBuffer(RenderType.lightning());
        var pose=stack.last().pose();
        var pos=new BlockPos.MutableBlockPos();
        int base=hit.getBlockPos().getY();
        for(int x=(int)Math.floor(center.x)-6;x<=center.x+6;x++)
            for(int k=(int)Math.floor(center.z)-6;k<=center.z+6;k++) {
                double rx=x+.5-center.x,rz=k+.5-center.z;
                double u=rx*dir.x+rz*dir.z,v=rz*dir.x-rx*dir.z;
                if(falloff(Math.max(0,Math.abs(u)-.71),Math.max(0,Math.abs(v)-.71))==0)continue;
                pos.set(x,base,k);
                if(!level.hasChunkAt(pos))continue;
                for(int h=base+1;h>=base-1;h--) {
                    pos.setY(h);
                    var shape=level.getBlockState(pos).getCollisionShape(level,pos);
                    if(shape.isEmpty())continue;
                    double top=h+shape.max(Direction.Axis.Y);
                    if(top>=start.y || Math.abs(top-center.y)>1)break;
                    // Do not spill light past walls or onto the empty part of narrow shapes.
                    var box=shape.bounds();
                    var target=new Vec3(x+(box.minX+box.maxX)*.5,top+.015,k+(box.minZ+box.maxZ)*.5);
                    if(level.clip(new ClipContext(start,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                            .getType()!=HitResult.Type.MISS)break;
                    corner(out,pose,origin,center,dir,x+box.minX,top,k+box.minZ,gain);
                    corner(out,pose,origin,center,dir,x+box.minX,top,k+box.maxZ,gain);
                    corner(out,pose,origin,center,dir,x+box.maxX,top,k+box.maxZ,gain);
                    corner(out,pose,origin,center,dir,x+box.maxX,top,k+box.minZ,gain);
                    break;
                }
            }
    }

    private static void corner(VertexConsumer out,Matrix4f pose,Vec3 origin,Vec3 center,Vec3 dir,
                               double x,double y,double z,double gain) {
        double dx=x-center.x,dz=z-center.z;
        double weight=falloff(dx*dir.x+dz*dir.z,dz*dir.x-dx*dir.z);
        out.addVertex(pose,(float)(x-origin.x),(float)(y+.009-origin.y),(float)(z-origin.z))
                .setColor(255,241,207,(int)(gain*weight));
    }
}
