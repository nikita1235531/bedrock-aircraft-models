package flightblocks;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One sampler for each local missile or remote camera feed. Wakes outlive the entity. */
final class LaunchTrail {
    private static final int LIFE=29,MAX=768;
    private record Segment(Vec3 from,Vec3 to,long born,float density){}
    private static final ArrayDeque<Segment> wakes=new ArrayDeque<>();
    private static WeakReference<Object> world=new WeakReference<>(null);
    private Vec3 last;
    private int previous=-1;

    static void tick(Minecraft mc){
        if(world.get()!=mc.level){
            wakes.clear();
            world=new WeakReference<>(mc.level);
        }
        if(mc.level==null)return;
        long now=mc.level.getGameTime();
        while(!wakes.isEmpty()&&now-wakes.getFirst().born>=LIFE)wakes.removeFirst();
    }

    void sample(Weapon w,int age,Vec3 pos,float yaw,float pitch){
        if(w==Weapon.KAB500||age<=previous)return;
        previous=age;
        int t=age-MissileVisual.ignition(w);
        float density=MissileVisual.smoke(t,MissileVisual.burn(w));
        if(density<=0)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        if(world.get()!=mc.level)tick(mc);
        var pose=Jet.attitude(yaw,pitch,0);
        Vec3 back=new Vec3(pose.transform(new Vector3f(0,0,1)));
        Vec3 tail=pos.add(new Vec3(pose.transform(new Vector3f(0,MissileVisual.height(w)+MissileVisual.release(w,age),MissileVisual.nozzle(w)))));
        Vec3 start=last;
        last=tail;
        if(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(tail)>384*384)return;
        if(start==null){
            if(t<=3)CombatParticles.ignition(mc,tail,back);
            return;
        }
        double length=start.distanceTo(tail);
        if(length<.01||length>=32)return;
        if(wakes.size()>=MAX)wakes.removeFirst();
        wakes.addLast(new Segment(start,tail,mc.level.getGameTime(),density));
        int samples=Math.clamp((int)Math.ceil(length/2.5*density),1,4);
        if(density>.35f||t%3==0)
            for(int i=0;i<samples;i++)CombatParticles.wake(mc,start.lerp(tail,(i+.5)/samples),density);
    }

    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(wakes.isEmpty()||mc.level==null||mc.level!=world.get())return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var eye=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var matrix=event.getPoseStack().last().pose();
        for(var s:wakes){
            double age=now-s.born;
            if(age<0||age>=LIFE||eye.distanceToSqr(s.to)>400*400)continue;
            double fade=1-age/LIFE;
            Vec3 a=s.from.subtract(eye).add(0,.018*(age+1),0);
            Vec3 b=s.to.subtract(eye).add(0,.018*age,0);
            if(a.lengthSqr()<1||b.lengthSqr()<1)continue;
            Vec3 normal=a.cross(b).normalize();
            double radius=.077+.018*age;
            int opacity=(int)(106*s.density*fade*fade);
            if(opacity<2)continue;
            ribbon(out,matrix,a,b,normal.scale(radius*1.9),((opacity/3)<<24)|0xabb7bd);
            ribbon(out,matrix,a,b,normal.scale(radius),(opacity<<24)|0xe1e2db);
        }
        buffers.endBatch(type);
    }
    private static void ribbon(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 side,int color){
        vertex(out,m,a.add(side),color);
        vertex(out,m,b.add(side),color);
        vertex(out,m,b.subtract(side),color);
        vertex(out,m,a.subtract(side),color);
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,int color){
        out.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(color);
    }

    static void engine(Weapon w,float age,PoseStack stack,MultiBufferSource buffers){
        float power=MissileVisual.power(w,age);
        if(power<=0)return;
        var level=Minecraft.getInstance().level;
        if(level==null)return;
        float night=(float)Tracer.nightFactor(level.getTimeOfDay(0));
        float flash=MissileVisual.flash(age-MissileVisual.ignition(w));
        float radius=(w.cruise()?.122f:.078f)*power;
        float length=(w.cruise()?1.25f:1.75f)*power*(1+.07f*(float)Math.sin(age*3.1)+.52f*flash);
        var out=buffers.getBuffer(RenderType.debugQuads());
        stack.pushPose();
        stack.translate(0,MissileVisual.height(w),MissileVisual.nozzle(w)+.006f);
        var m=stack.last().pose();
        // Full-bright nested shells. The broad flash collapses into the sustained plume.
        shell(out,m,radius*(2.1f+night+flash*3),length*1.25f,0xff661e,Math.round(26+night*48+flash*82));
        shell(out,m,radius*(1.22f+flash),length,0xffa335,184);
        shell(out,m,radius*.84f,length*.72f,0xfff1c0,255);
        stack.popPose();
    }
    private static final float[] RING={1,.7071f,0,-.7071f,-1,-.7071f,0,.7071f};
    private static void shell(VertexConsumer out,Matrix4f m,float r,float length,int rgb,int alpha){
        int root=(alpha<<24)|rgb;
        for(int i=0;i<8;i++){
            float x=r*RING[i],y=r*RING[(i+6)%8];
            float u=r*RING[(i+1)%8],v=r*RING[(i+7)%8];
            out.addVertex(m,x,y,0).setColor(root);
            out.addVertex(m,u,v,0).setColor(root);
            out.addVertex(m,u*.09f,v*.09f,length).setColor(rgb);
            out.addVertex(m,x*.09f,y*.09f,length).setColor(rgb);
        }
    }
}
