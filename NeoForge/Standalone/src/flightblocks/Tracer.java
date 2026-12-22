package flightblocks;

import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Visual only. The server already resolved the impact and sent both endpoints. */
final class Tracer {
    private record Shot(Vec3 start,Vec3 end,double born,int seed){}
    private static final ArrayDeque<Shot> shots=new ArrayDeque<>();
    private static java.lang.ref.WeakReference<Object> world=new java.lang.ref.WeakReference<>(null);
    static void add(Avionics.Trace t){
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        if(world.get()!=level){shots.clear();world=new java.lang.ref.WeakReference<>(level);}
        if(shots.size()>=256)shots.removeFirst();
        shots.add(new Shot(t.start(),t.end(),level.getGameTime(),t.seed()));
    }
    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(world.get()!=mc.level||mc.level==null){shots.clear();world.clear();}
        if(shots.isEmpty())return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var eye=event.getCamera().getPosition();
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
            double flight=Math.max(1.5,distance/24.);
            if(age>Math.max(flight,shot.seed==0?0:4)||distance<.01){it.remove();continue;}
            Vec3 axis=delta.normalize();
            double front=Math.min(distance,1.8+24*age);
            Vec3 head=shot.start.subtract(eye).add(axis.scale(front));
            Vec3 tail=head.subtract(axis.scale(Math.min(front,3.8)));
            Vec3 side=axis.cross(Math.abs(axis.y)<.9?new Vec3(0,1,0):new Vec3(1,0,0)).normalize();
            Vec3 up=axis.cross(side);
            if(shot.seed!=0&&age<4){
                var rng=new java.util.Random(shot.seed);
                var origin=shot.start.subtract(eye);
                int count=3+rng.nextInt(4);
                for(int i=0;i<count;i++){
                    double angle=rng.nextDouble()*2*Math.PI;
                    double life=1.6+rng.nextDouble()*2.4;
                    double spread=.12+rng.nextDouble()*.24;
                    var velocity=axis.scale(.28+rng.nextDouble()*.53)
                        .add(side.scale(spread*Math.cos(angle))).add(up.scale(spread*Math.sin(angle)));
                    if(age>=life)continue;
                    var tip=origin.add(velocity.scale(age+.22)).add(0,-.038*age*age,0);
                    var back=tip.subtract(velocity.scale(.36)).add(0,.026*age,0);
                    int color=((int)(255*(1-age/life))<<24)|0xff8622;
                    bar(out,matrix,tip,back,side,up,.019,color);
                }
            }
            if(age>flight)continue;
            bar(out,matrix,head,tail,side,up,.052,0xffffef34);
            bar(out,matrix,head,tail,side,up,.095,0x55ffb000);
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
