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
    private static final float[] RADIUS = {0, .13f, .22f, .255f, .285f, .32f, .37f, .48f, .64f};
    private static final float[] DEPTH = {0, 0, .01f, .045f, .08f, .082f, .065f, .05f, .05f};
    private static final float[] GLOW = {.62f, .52f, .19f, .32f, .92f, .49f, .15f, .045f, 0};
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

    static void nozzle(PoseStack stack, MultiBufferSource buffers, float x, float y, float z,
                       float heat, float flame, float aperture, float rearView, float time, int detail) {
        float visible = FlightMotion.ease(rearView * 2.8f);
        if (heat * visible <= .005f) return;
        var out = buffers.getBuffer(RenderType.lightning());
        var pose = stack.last().pose();
        float intensity = visible * heat * (.67f + .33f * heat);
        int step = 1 << detail;
        boolean showSeams = detail < 2;
        for (int band = 0; band < RADIUS.length - 1; band++) {
            for (int sector = 0; sector < SEGMENTS; sector += step) {
                int next = (sector + step) % SEGMENTS;
                rim(out, pose, x, y, z, sector, band, aperture, heat, flame, intensity, time, showSeams);
                rim(out, pose, x, y, z, sector, band + 1, aperture, heat, flame, intensity, time, showSeams);
                rim(out, pose, x, y, z, next, band + 1, aperture, heat, flame, intensity, time, showSeams);
                rim(out, pose, x, y, z, next, band, aperture, heat, flame, intensity, time, showSeams);
            }
        }
    }

    private static void rim(VertexConsumer out, Matrix4f pose, float x, float y, float z,
                            int sector, int band, float aperture, float heat, float flame,
                            float intensity, float time, boolean showSeams) {
        float radius = RADIUS[band] * aperture;
        boolean lip = band >= 3 && band <= 6;
        float seams = showSeams && lip && sector % 4 == 0 ? .55f : 1f;
        float flicker = .95f + .05f * (float) Math.sin(time * 1.77 + sector * .6);
        float whiteHot = FlightMotion.ease((heat - .45f) / .55f);
        int green = Math.round(32 + 108 * heat + (lip ? 63 : 104) * whiteHot);
        int blue = Math.round(7 + 37 * whiteHot + (lip ? 12 : 123) * flame);
        int alpha = Math.round(255 * GLOW[band] * intensity * seams * flicker);
        out.addVertex(pose, x + COS[sector] * radius, y + SIN[sector] * radius, z + DEPTH[band])
                .setColor(255, green, blue, alpha);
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
