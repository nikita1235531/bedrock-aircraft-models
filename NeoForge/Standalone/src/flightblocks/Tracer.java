package flightblocks;

import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Visual only. Each packet describes one collision-tested server tick. */
final class Tracer {
    private record Shot(Vec3 start,Vec3 end,double born){}
    private static final ArrayDeque<Shot> shots=new ArrayDeque<>();
    private static java.lang.ref.WeakReference<Object> world=new java.lang.ref.WeakReference<>(null);
    static void add(Avionics.Trace t){
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        if(world.get()!=level){shots.clear();world=new java.lang.ref.WeakReference<>(level);}
        if(t.impact())CombatParticles.impact(t.end(),t.end().subtract(t.start()));
        if(!t.tracer())return;
        if(shots.size()>=256)shots.removeFirst();
        shots.add(new Shot(t.start(),t.end(),level.getGameTime()));
    }
    // Minecraft's celestial angle places noon at 0 and midnight at half a turn.
    static double nightFactor(float turn){
        return Math.clamp(.5-2*Math.cos(turn*2*Math.PI),0,1);
    }
    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(world.get()!=mc.level||mc.level==null){shots.clear();world.clear();}
        if(shots.isEmpty())return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var eye=event.getCamera().getPosition();
        double night=nightFactor(mc.level.getTimeOfDay(event.getPartialTick().getGameTimeDeltaPartialTick(false)));
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var matrix=event.getPoseStack().last().pose();
        var it=shots.iterator();
        while(it.hasNext()){
            var shot=it.next();
            double age=Math.max(0,now-shot.born);
            Vec3 delta=shot.end.subtract(shot.start);
            double distance=delta.length();
            if(age>1||distance<.01){it.remove();continue;}
            Vec3 axis=delta.normalize();
            double front=Math.min(distance,1.8+distance*age);
            Vec3 head=shot.start.subtract(eye).add(axis.scale(front));
            Vec3 tail=head.subtract(axis.scale(Math.min(front,3.8+night*2.7)));
            Vec3 side=axis.cross(Math.abs(axis.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();
            Vec3 up=axis.cross(side);
            if(night>0){
                // Soft outer glow, brightest at the leading end. Never extend beyond the tested segment.
                bar(out,matrix,head,tail,side,up,.20,((int)(35*night)<<24)|0xff5315);
                bar(out,matrix,head,head.lerp(tail,.38),side,up,.13,((int)(96*night)<<24)|0xff7d22);
            }
            bar(out,matrix,head,tail,side,up,.095,0x55ffb000);
            int blue=52+(int)(146*night);
            bar(out,matrix,head,tail,side,up,.052,0xffffef00|blue);
        }
        buffers.endBatch(type);
    }
    private static void bar(VertexConsumer out,Matrix4f matrix,Vec3 head,Vec3 tail,
                            Vec3 side,Vec3 up,double width,int color){
        Vec3 x=side.scale(width),y=up.scale(width);
        Vec3[] corners={x.add(y),y.subtract(x),x.add(y).scale(-1),x.subtract(y)};
        for(int i=0;i<4;i++){
            var a=corners[i];var b=corners[(i+1)%4];
            for(Vec3 v:new Vec3[]{tail.add(a),tail.add(b),head.add(b),head.add(a)})
                out.addVertex(matrix,(float)v.x,(float)v.y,(float)v.z).setColor(color);
        }
        for(int i=0;i<8;i++){
            Vec3 v=i<4?head.add(corners[i]):tail.add(corners[7-i]);
            out.addVertex(matrix,(float)v.x,(float)v.y,(float)v.z).setColor(color);
        }
    }
}
