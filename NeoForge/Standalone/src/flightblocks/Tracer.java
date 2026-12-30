package flightblocks;

import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Burning base of a shell: a hot point, a thin line behind it that fades out, soft at the edges. Every packet describes one
 * tick of flight. Each piece draws the share of the streak that lies on it, so the line runs on without a seam from tick to
 * tick and bends round the corner of a ricochet.
 */
final class Tracer {
    private static final double LENGTH=11;
    private static final class Shot {
        final Vec3 start,axis;final double distance;final int rgb;
        /** Set by the first frame that shows it: a packet may come at any moment of a tick. */
        double born=Double.NaN;
        Shot before;
        Shot(Vec3 start,Vec3 end,int rgb){
            this.start=start;this.rgb=rgb;
            distance=Math.max(.01,start.distanceTo(end));axis=end.subtract(start).scale(1/distance);
        }
        Vec3 at(double d){return start.add(axis.scale(d));}
    }
    private static final ArrayDeque<Shot> shots=new ArrayDeque<>();
    private static java.lang.ref.WeakReference<Object> world=new java.lang.ref.WeakReference<>(null);
    static void add(Avionics.Trace t){
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        if(world.get()!=level){shots.clear();world=new java.lang.ref.WeakReference<>(level);}
        if(t.impact())MissileFx.bullet(level,t);
        pass(level,t);
        if(!t.tracer())return;
        if(shots.size()>=600)shots.removeFirst();
        var shot=new Shot(t.start(),t.end(),t.rgb());
        // The piece of the tick before, to keep both in step.
        for(var it=shots.descendingIterator();it.hasNext();){
            var old=it.next();
            if(old.at(old.distance).distanceToSqr(shot.start)<.02){shot.before=old;break;}
        }
        shots.add(shot);
    }
    private static long whizzed;
    /** A shell that goes by cracks. */
    private static void pass(net.minecraft.client.multiplayer.ClientLevel level,Avionics.Trace t){
        var mc=Minecraft.getInstance();
        long now=level.getGameTime();
        if(now-whizzed<2||mc.player==null||mc.player.getVehicle() instanceof Jet)return;
        Vec3 eye=mc.gameRenderer.getMainCamera().getPosition(),path=t.end().subtract(t.start());
        double f=Math.clamp(eye.subtract(t.start()).dot(path)/Math.max(1e-6,path.lengthSqr()),0,1);
        if(f<=0||f>=1)return;
        Vec3 near=t.start().add(path.scale(f));
        double d=near.distanceTo(eye);
        if(d>9)return;
        whizzed=now;
        MissileSound.cue("bullet_pass",near,(float)(1-d/10)*.9f,.9f+level.random.nextFloat()*.25f,0);
    }
    // Minecraft's celestial angle places noon at 0 and midnight at half a turn.
    static double nightFactor(float turn){
        return Math.clamp(.5-2*Math.cos(turn*2*Math.PI),0,1);
    }
    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(world.get()!=mc.level||mc.level==null){shots.clear();world.clear();}
        if(shots.isEmpty())return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now=mc.level.getGameTime()+partial;
        for(var shot:shots)if(Double.isNaN(shot.born)){
            double due=shot.before==null?now:shot.before.born+1;
            shot.born=Math.abs(due-now)<1.2?due:now;
            shot.before=null;
        }
        shots.removeIf(shot->now<shot.born-2||now-shot.born>1+LENGTH/Math.max(2,shot.distance));
        var eye=event.getCamera().getPosition();
        double night=nightFactor(mc.level.getTimeOfDay(partial));
        var buffers=mc.renderBuffers().bufferSource();
        var matrix=event.getPoseStack().last().pose();
        var out=buffers.getBuffer(RenderType.debugQuads());
        for(var shot:shots)streak(out,matrix,shot,now-shot.born,eye,night);
        buffers.endBatch(RenderType.debugQuads());
    }
    private static void streak(VertexConsumer out,Matrix4f matrix,Shot shot,double age,Vec3 eye,double night){
        if(age<0)return;
        // The way of the hot point, also after it has left this piece.
        double point=shot.distance*age,from=Math.max(0,point-LENGTH),to=Math.min(shot.distance,point);
        if(to>from){
            int slices=5;
            for(int i=0;i<slices;i++){
                double a=from+(to-from)*i/slices,b=from+(to-from)*(i+1)/slices;
                ribbon(out,matrix,shot,a,b,fade(point-a),fade(point-b),eye,night);
            }
        }
        if(point<=shot.distance){
            Vec3 at=shot.at(point).subtract(eye);
            double d=at.length();
            glow(out,matrix,at,Math.max(.22,d*.0062)*(1+.7*night),shot.rgb,(int)(215+40*night));
            glow(out,matrix,at,Math.max(.085,d*.0024),0xfff6dc,255);
        }
    }
    /** Brightness behind the hot point, 1 to 0. */
    private static double fade(double behind){double f=Math.clamp(1-behind/LENGTH,0,1);return f*f*(.35+.65*f);}
    /** Flat strip turned to the eye. Thin close by, never thinner than about a pixel far away. */
    private static void ribbon(VertexConsumer out,Matrix4f matrix,Shot shot,double from,double to,double dark,double bright,Vec3 eye,double night){
        Vec3 a=shot.at(from).subtract(eye),b=shot.at(to).subtract(eye);
        Vec3 side=shot.axis.cross(b);
        if(side.lengthSqr()<1e-8)return;
        side=side.normalize();
        double halo=Math.max(.080,b.length()*.0027)*(1+.8*night),core=Math.max(.020,b.length()*.0008);
        strip(out,matrix,a,b,side,halo,(int)(235*dark),(int)(235*bright),shot.rgb);
        strip(out,matrix,a,b,side,core,(int)(255*Math.max(0,dark*1.25-.25)),(int)(255*Math.max(0,bright*1.25-.25)),0xfff3cf);
    }
    /** Full strength on the middle line, nothing at both edges. */
    private static void strip(VertexConsumer out,Matrix4f matrix,Vec3 a,Vec3 b,Vec3 side,double width,int back,int front,int rgb){
        for(int k=-1;k<=1;k+=2){
            Vec3 edge=side.scale(width*k);
            put(out,matrix,a,back<<24|rgb);put(out,matrix,b,front<<24|rgb);put(out,matrix,b.add(edge),rgb);put(out,matrix,a.add(edge),rgb);
        }
    }
    /** Round soft point that faces the eye. */
    private static void glow(VertexConsumer out,Matrix4f matrix,Vec3 at,double radius,int rgb,int alpha){
        Vec3 look=at.normalize(),x=look.cross(Math.abs(look.y)<.95?new Vec3(0,1,0):new Vec3(1,0,0)).normalize(),y=x.cross(look);
        for(int i=0;i<4;i++){
            double p=i*Math.PI/2,q=p+Math.PI/4,r=p+Math.PI/2;
            put(out,matrix,at,alpha<<24|rgb);
            for(double angle:new double[]{p,q,r})put(out,matrix,at.add(x.scale(Math.cos(angle)*radius)).add(y.scale(Math.sin(angle)*radius)),rgb);
        }
    }
    private static void put(VertexConsumer out,Matrix4f matrix,Vec3 v,int color){out.addVertex(matrix,(float)v.x,(float)v.y,(float)v.z).setColor(color);}
}
