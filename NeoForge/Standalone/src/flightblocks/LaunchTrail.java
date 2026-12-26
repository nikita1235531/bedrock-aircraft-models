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
    private static final int MAX=768;
    private record Segment(Vec3 from,Vec3 to,long born,float density,MotorStyle style,int t){}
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
        while(!wakes.isEmpty()&&now-wakes.getFirst().born>=wakes.getFirst().style.life)wakes.removeFirst();
    }

    void sample(Weapon w,int age,Vec3 pos,float yaw,float pitch){
        if(w==Weapon.KAB500||age<=previous)return;
        if(age!=previous+1)last=null;
        int ignition=MissileVisual.ignition(w);
        if(previous<ignition&&age>=ignition&&age<=ignition+2){
            var camera=Minecraft.getInstance().gameRenderer.getMainCamera();
            double d=camera.getPosition().distanceTo(pos);
            JetAudio.cue("motor_release",pos,JetMix.range(d,48,180)*.75f*PresentationOptions.aviation,
                w.foldingCruise()?.76f:w.ground()?.94f:1.15f,JetMix.delay(d));
        }
        previous=age;
        int t=age-MissileVisual.ignition(w);
        MotorStyle style=MotorStyle.of(w);
        float density=style.smoke(t,MissileVisual.burn(w));
        if(density<=0){
            last=null;
            return;
        }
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
            if(t<=3)CombatParticles.ignition(mc,tail,back,style);
            return;
        }
        double length=start.distanceTo(tail);
        if(length<.01||length>=32)return;
        if(wakes.size()>=MAX*PresentationOptions.quality/2)wakes.removeFirst();
        wakes.addLast(new Segment(start,tail,mc.level.getGameTime(),density,style,t));
        int samples=Math.clamp((int)Math.ceil(length/2.5*density),1,4);
        if(density>.35f||t%3==0)
            for(int i=0;i<samples;i++)CombatParticles.wake(mc,start.lerp(tail,(i+.5)/samples),density,style);
    }

    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        GroundMarks.draw(event);
        if(wakes.isEmpty()||mc.level==null||mc.level!=world.get())return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var eye=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var matrix=event.getPoseStack().last().pose();
        for(var s:wakes){
            double age=now-s.born;
            if(age<0||age>=s.style.life||eye.distanceToSqr(s.to)>400*400)continue;
            Vec3 a=s.from.subtract(eye),b=s.to.subtract(eye);
            if(a.lengthSqr()<1||b.lengthSqr()<1)continue;
            strip(out,matrix,a,b,a.cross(b).normalize(),s.style,s.t,age,s.density);
        }
        buffers.endBatch(type);
    }

    static void strip(VertexConsumer out,Matrix4f matrix,Vec3 a,Vec3 b,Vec3 normal,MotorStyle style,int t,double age,float density){
        double fade=1-age/style.life;
        if(fade<=0)return;
        int opacity=(int)(149*density*fade*fade);
        if(opacity<2)return;
        // Adjacent strips share their endpoint radii and drift, including on curved wakes.
        double curl=switch(style.wake){
            case CURL -> .52;
            case ROLL -> .28;
            default -> 0;
        };
        double waveA=Math.sin((t-1)*.77+(age+1)*.12),waveB=Math.sin(t*.77+age*.12);
        a=a.add(0,(age+1)*(style.lift+curl*style.spread*waveA),0);
        b=b.add(0,age*(style.lift+curl*style.spread*waveB),0);
        Vec3 left=normal.scale(width(style,age+1,waveA));
        Vec3 right=normal.scale(width(style,age,waveB));
        ribbon(out,matrix,a,b,left.scale(1.9),right.scale(1.9),((opacity/3)<<24)|0xabb7bd);
        ribbon(out,matrix,a,b,left,right,(opacity<<24)|0xe1e2db);
    }
    private static double width(MotorStyle s,double age,double wave){
        double radius=s.radius+s.spread*age;
        return switch(s.wake){
            case ROLL -> radius*(1+.27*wave);
            case PUFF -> radius*(1.35+.32*wave);
            default -> radius;
        };
    }
    private static void ribbon(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 left,Vec3 right,int color){
        vertex(out,m,a.add(left),color);
        vertex(out,m,b.add(right),color);
        vertex(out,m,b.subtract(right),color);
        vertex(out,m,a.subtract(left),color);
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,int color){
        out.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(color);
    }

    static void engine(Weapon w,float age,PoseStack stack,MultiBufferSource buffers){
        float power=MissileVisual.power(w,age);
        if(power<=0)return;
        var level=Minecraft.getInstance().level;
        float night=level==null?0:(float)Tracer.nightFactor(level.getTimeOfDay(0));
        MotorStyle s=MotorStyle.of(w);
        float t=age-MissileVisual.ignition(w);
        float flash=MissileVisual.flash(5*t/s.duration);
        if(s.flash==MotorStyle.F.DOUBLE)flash=Math.max(flash,.78f*MissileVisual.flash(5*t/s.duration-3));
        float r=s.radius*power;
        float len=s.length*power*(1+.07f*(float)Math.sin(age*3.1)+.52f*flash);
        var out=buffers.getBuffer(RenderType.debugQuads());
        stack.pushPose();
        stack.translate(0,MissileVisual.height(w),MissileVisual.nozzle(w)+.006f);
        var m=stack.last().pose();
        if(flash>0){
            float width=s.size*flash;
            float depth=switch(s.flash){
                case DISC -> .15f;
                case PIN -> .95f;
                case BLOOM -> .56f;
                default -> .35f;
            };
            boolean soft=s.flash==MotorStyle.F.SOFT;
            int color=soft?0xffead1:0xffcd76;
            int alpha=Math.round((soft?45:175)*flash);
            band(out,m,0,r,depth*.4f,width,color,alpha,alpha/2,s.flash==MotorStyle.F.STAR);
            band(out,m,depth*.4f,width,depth,0,color,alpha/2,0,s.flash==MotorStyle.F.STAR);
        }
        float flame=s.flame(t);
        if(flame<1){
            // Alternating translucent ripples, no framebuffer sampling.
            for(int i=0;i<4;i++){
                float f=(i+(t*.19f)%1)/4;
                float z=len*f;
                band(out,m,z,r*(1+f),z+.23f,r*(1.6f+f),i%2==0?0xfcf6dc:0x51616a,
                    Math.round(44*(1-f)*(1-flame)),0,false);
            }
        }
        if(flame>0){
            len*=flame;
            float waist=switch(s.jet){
                case NEEDLE -> .48f;
                case BELL -> 1.65f;
                case CELLS -> .27f;
                default -> .9f;
            };
            band(out,m,0,r*(2+night+flash),len*1.2f,0,0xff661e,Math.round((45+night*48+flash*65)*flame),0,false);
            int cells=s.jet==MotorStyle.J.CELLS?3:1;
            for(int i=0;i<cells;i++){
                float z=len*i/cells,end=len*(i+1)/cells;
                float mid=z+(end-z)*.32f;
                int a=Math.round(218*flame*(1-i*.25f));
                band(out,m,z,i==0?r:r*.1f,mid,r*(cells>1?.73f:waist),0xff9928,a,a*2/3,false);
                band(out,m,mid,r*(cells>1?.73f:waist),end,0,0xff9928,a*2/3,0,false);
                band(out,m,z,r*.72f,end,0,0xfff6d5,Math.min(255,a+ a/4),0,false);
            }
        }
        stack.popPose();
    }
    private static final float[] RING={1,.7071f,0,-.7071f,-1,-.7071f,0,.7071f};
    private static void band(VertexConsumer out,Matrix4f m,float z,float r,float end,float tip,int rgb,int a,int b,boolean star){
        for(int i=0;i<8;i++){
            float k=star&&i%2==0?1.8f:1;
            float h=star&&i%2==1?1.8f:1;
            float x=k*RING[i],y=k*RING[(i+6)%8];
            float u=h*RING[(i+1)%8],v=h*RING[(i+7)%8];
            out.addVertex(m,x*r,y*r,z).setColor((a<<24)|rgb);
            out.addVertex(m,u*r,v*r,z).setColor((a<<24)|rgb);
            out.addVertex(m,u*tip,v*tip,end).setColor((b<<24)|rgb);
            out.addVertex(m,x*tip,y*tip,end).setColor((b<<24)|rgb);
        }
    }
}
