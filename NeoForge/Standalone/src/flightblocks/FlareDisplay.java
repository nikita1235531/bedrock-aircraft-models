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
        MissileSound.flares(jet.position());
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
                if(t<0)continue;
                if(t==0)MissileFx.flareBurst(level,path.at(age),path.kick());
                else MissileFx.flareTrail(level,path.at(age-1),path.at(age),t);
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
        Vec3 head=path.at(end).subtract(eye);
        double distance=head.length();
        if(end<path.delay()||distance<.1||distance>640)return;
        double seed=path.delay()*2.37+path.kick().x*4+path.origin().z*.31;
        double size=Math.max(.12,distance*.0028);
        Vec3 view=head.scale(1/distance);
        Vec3 right=view.cross(Math.abs(view.y)>.98?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=right.cross(view);
        if(age>=FlarePath.BURN)return;
        double elapsed=age-path.delay();
        double fade=Math.min(1,(FlarePath.BURN-age)/8);
        // Magnesium light: a hard white core that flickers, a sharp four-point star and a wide halo.
        double flash=Math.exp(-elapsed*.8);
        double flicker=1+.16*Math.sin(seed+elapsed*4.7)+.10*Math.sin(seed*3+elapsed*9.3);
        double r=size*flicker*(.55+.45*fade)*(1+2.2*flash);
        Vec3 tail=path.at(age-.9).subtract(eye);
        Vec3 side=head.cross(tail);
        if(side.lengthSqr()>1e-9){
            side=side.normalize().scale(r*.5);
            quad(out,matrix,head.add(side),tail.add(side.scale(.1)),tail.subtract(side.scale(.1)),
                head.subtract(side),((int)(200*fade)<<24)|0xffd27a);
        }
        glow(out,matrix,head,right,up,9*r,((int)(58*fade)<<24)|0xff8a3a,12);
        glow(out,matrix,head,right,up,4.2*r,((int)(150*fade)<<24)|0xffc766,12);
        double spin=seed+elapsed*.11;
        for(int k=0;k<2;k++){
            double c=Math.cos(spin+k*Math.PI/2),n=Math.sin(spin+k*Math.PI/2),l=r*(6.5+3*flash);
            Vec3 ray=right.scale(c*l).add(up.scale(n*l)),thin=right.scale(-n*r*.32).add(up.scale(c*r*.32));
            int bright=((int)(190*fade)<<24)|0xfff4d8;
            quad(out,matrix,head.add(ray),head.add(thin),head.subtract(ray),head.subtract(thin),bright);
        }
        glow(out,matrix,head,right,up,1.9*r,((int)(255*fade)<<24)|0xfff6d0,12);
        glow(out,matrix,head,right,up,1.15*r,((int)(255*fade)<<24)|0xffffff,12);
    }
    /** Burning flares for the terrain light, nearest pair of every salvo first. */
    static void lights(double now,java.util.function.BiConsumer<Vec3,Float> out){
        for(var burst:bursts){
            double age=now-burst.born;
            for(int i=0;i+1<burst.paths.length;i+=4){
                var path=burst.paths[i];
                double t=age-path.delay();
                if(t<0||age>=FlarePath.BURN)continue;
                out.accept(path.at(age).add(burst.paths[i+1].at(age)).scale(.5),
                    (float)(Math.min(1,(FlarePath.BURN-age)/8)*(1+Math.exp(-t*.8))));
            }
        }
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
