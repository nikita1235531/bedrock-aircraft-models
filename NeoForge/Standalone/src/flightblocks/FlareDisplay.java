package flightblocks;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** All observers tracking the jet get one entity event. Cores are independent of particle settings. */
final class FlareDisplay {
    private static final ArrayDeque<FlareDisplay> bursts=new ArrayDeque<>();
    private static WeakReference<Object> world=new WeakReference<>(null);
    private final FlarePath[] paths=new FlarePath[FlarePath.PAIRS*2];
    private final long born;
    private int emitted=-1;

    private FlareDisplay(Jet jet){
        born=jet.level().getGameTime();
        var pose=jet.rotation(1);
        for(int i=0;i<paths.length;i++)
            paths[i]=FlarePath.create(jet.position(),jet.flightVelocity(),pose,i%2==0?-1:1,i/2);
    }
    static void add(Jet jet){
        if(world.get()!=jet.level()){
            bursts.clear();
            world=new WeakReference<>(jet.level());
        }
        if(bursts.size()>=16)bursts.removeFirst();
        bursts.addLast(new FlareDisplay(jet));
    }
    static void tick(Minecraft mc){
        var level=mc.level;
        if(level==null||world.get()!=level){bursts.clear();world.clear();return;}
        if(mc.isPaused())return;
        var it=bursts.iterator();
        while(it.hasNext()){
            var burst=it.next();
            int age=(int)(level.getGameTime()-burst.born);
            if(age<0||age>=FlarePath.BURN+FlarePath.TRAIL){it.remove();continue;}
            if(age<=burst.emitted||age>=FlarePath.BURN)continue;
            burst.emitted=age;
            for(var path:burst.paths){
                int t=age-path.delay();
                if(t<0||t%3!=0)continue;
                CombatParticles.flare(mc,path,age);
            }
        }
    }

    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(bursts.isEmpty()||mc.level==null||mc.level!=world.get())return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var eye=event.getCamera().getPosition();
        var out=PlumeBatch.begin();
        var matrix=event.getPoseStack().last().pose();
        for(var burst:bursts){
            double age=now-burst.born;
            for(var path:burst.paths)if(age>=path.delay())draw(out,matrix,path,age,eye);
        }
        PlumeBatch.end(out);
    }
    private static void draw(VertexConsumer out,Matrix4f matrix,FlarePath path,double age,Vec3 eye){
        double end=Math.min(age,FlarePath.BURN);
        double start=Math.max(path.delay(),age-FlarePath.TRAIL);
        Vec3 head=path.at(end).subtract(eye);
        double distance=head.length();
        if(end<start||distance<.1||distance>384)return;
        double seed=path.delay()*2.37+path.kick().x*4+path.origin().z*.31;
        double size=Math.max(.12,distance*.0028);
        Vec3 view=head.scale(1/distance);
        Vec3 right=view.cross(Math.abs(view.y)>.98?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=right.cross(view);
        // Keep smoke anchored to its emission time as the flare slows and falls.
        // Overlapping soft puffs avoid sharp ribbon edges in a head-on view.
        double stride=distance>125?2:1;
        for(double t=Math.ceil(start/stride)*stride;t<=end;t+=stride){
            double lag=age-t;
            double spread=Math.sqrt(lag);
            double alpha=Math.min(1,lag/2)*Math.pow(1-lag/FlarePath.TRAIL,1.35);
            if(alpha<.015)continue;
            double phase=seed+t*.83;
            Vec3 puff=path.at(t).subtract(eye).add(
                lag*(.027+.015*Math.sin(phase)),lag*(.033+.013*Math.cos(phase)),.014*lag*Math.sin(.53*phase));
            double width=(.24+.19*spread)*(1+.12*Math.sin(phase));
            glow(out,matrix,puff,right,up,width,((int)(76*alpha)<<24)|0xe3e0d9,6);
        }
        if(age>=FlarePath.BURN)return;
        double elapsed=age-path.delay();
        double fade=Math.min(1,(FlarePath.BURN-age)/8);
        double flash=Math.exp(-elapsed*1.1);
        double pulse=1+.09*Math.sin(seed+elapsed*2.7)+.045*Math.sin(seed*3+elapsed*5.1);
        double r=size*pulse*(.48+.52*fade)*(1+1.45*flash);
        Vec3 tail=path.at(age-.85).subtract(eye);
        Vec3 side=head.cross(tail).normalize().scale(r*.63);
        quad(out,matrix,head.add(side),tail.add(side.scale(.12)),tail.subtract(side.scale(.12)),
            head.subtract(side),((int)(215*fade)<<24)|0xffb450);
        glow(out,matrix,head,right,up,6.8*r,((int)(75*fade)<<24)|0xff6617,12);
        glow(out,matrix,head,right,up,3.2*r,((int)(193*fade)<<24)|0xffaa32,12);
        glow(out,matrix,head,right,up,1.65*r,((int)(255*fade)<<24)|0xfff3b4,12);
        glow(out,matrix,head,right,up,r,((int)(255*fade)<<24)|0xffffff,12);
    }
    private static final double[] SIN=new double[16];
    static {for(int i=0;i<SIN.length;i++)SIN[i]=Math.sin(i*Math.PI/6);}
    static void glow(VertexConsumer out,Matrix4f m,Vec3 p,Vec3 x,Vec3 y,double radius,int color,int sides){
        int edge=color&0xffffff;
        Vec3 last=p.add(x.scale(radius));
        for(int i=12/sides;i<=12;i+=12/sides){
            Vec3 next=p.add(x.scale(radius*SIN[i+3])).add(y.scale(radius*SIN[i]));
            vertex(out,m,p,color);
            vertex(out,m,last,edge);
            vertex(out,m,next,edge);
            vertex(out,m,p,color);
            last=next;
        }
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 v,int color){
        out.addVertex(m,(float)v.x,(float)v.y,(float)v.z).setColor(color);
    }
    private static void quad(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){
        out.addVertex(m,(float)a.x,(float)a.y,(float)a.z).setColor(color);
        out.addVertex(m,(float)b.x,(float)b.y,(float)b.z).setColor(color);
        out.addVertex(m,(float)c.x,(float)c.y,(float)c.z).setColor(color);
        out.addVertex(m,(float)d.x,(float)d.y,(float)d.z).setColor(color);
    }
}
