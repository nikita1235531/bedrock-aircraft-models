package flightblocks;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** All observers tracking the jet get one entity event. Cores are independent of particle settings. */
final class FlareDisplay {
    private static final ArrayDeque<FlareDisplay> bursts=new ArrayDeque<>();
    private static WeakReference<Object> world=new WeakReference<>(null);
    private static final SimpleParticleType SPARK=BuiltInRegistries.PARTICLE_TYPE.getOptional(
        ResourceLocation.fromNamespaceAndPath("cruisemissiles","hot_glint"))
        .filter(SimpleParticleType.class::isInstance).map(SimpleParticleType.class::cast)
        .orElse(ParticleTypes.END_ROD);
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
                Vec3 p=path.at(age);
                if(t==0)level.addParticle(SPARK,p.x,p.y,p.z,path.kick().x*.24,.08,path.kick().z*.24);
                level.addParticle(ParticleTypes.SMOKE,p.x,p.y,p.z,0,.026,0);
            }
        }
    }

    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(bursts.isEmpty()||mc.level==null||mc.level!=world.get())return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var eye=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var matrix=event.getPoseStack().last().pose();
        for(var burst:bursts){
            double age=now-burst.born;
            for(var path:burst.paths)if(age>=path.delay())draw(out,matrix,path,age,eye);
        }
        buffers.endBatch(type);
    }
    private static void draw(VertexConsumer out,Matrix4f matrix,FlarePath path,double age,Vec3 eye){
        double end=Math.min(age,FlarePath.BURN);
        double start=Math.max(path.delay(),age-FlarePath.TRAIL);
        Vec3 head=path.at(end).subtract(eye);
        double distance=head.length();
        if(end<start||distance<.1||distance>384)return;
        // White-hot streak, amber embers, then a thinning grey wake.
        double size=Math.max(.105,distance*.0026);
        Vec3 front=head;
        for(double t=end;t>start;t-=1.5){
            Vec3 back=path.at(Math.max(start,t-1.5)).subtract(eye);
            double lag=age-t;
            Vec3 side=front.cross(back).normalize().scale(size*(.62+lag*.085));
            int color=lag<1.5?0xdfffdb86:lag<3?0x9bff923a:
                ((int)(112*(1-lag/FlarePath.TRAIL))<<24)|0xd4d0c5;
            quad(out,matrix,front.add(side),back.add(side),back.subtract(side),front.subtract(side),color);
            front=back;
        }
        if(age>=FlarePath.BURN)return;
        double fade=Math.min(1,(FlarePath.BURN-age)/6);
        Vec3 view=head.scale(1/distance);
        Vec3 right=view.cross(Math.abs(view.y)>.98?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 up=right.cross(view);
        double radius=size*(1+.1*Math.sin(age*3+path.delay()))*(.55+.45*fade);
        glow(out,matrix,head,right,up,radius*3.1,((int)(48*fade)<<24)|0xff691b);
        glow(out,matrix,head,right,up,radius*1.85,((int)(174*fade)<<24)|0xffaf35);
        glow(out,matrix,head,right,up,radius,((int)(255*fade)<<24)|0xfffce4);
    }
    private static void glow(VertexConsumer out,Matrix4f m,Vec3 p,Vec3 x,Vec3 y,double radius,int color){
        Vec3 a=x.scale(radius),b=y.scale(radius);
        quad(out,m,p.subtract(a).subtract(b),p.add(a).subtract(b),p.add(a).add(b),p.subtract(a).add(b),color);
    }
    private static void quad(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){
        out.addVertex(m,(float)a.x,(float)a.y,(float)a.z).setColor(color);
        out.addVertex(m,(float)b.x,(float)b.y,(float)b.z).setColor(color);
        out.addVertex(m,(float)c.x,(float)c.y,(float)c.z).setColor(color);
        out.addVertex(m,(float)d.x,(float)d.y,(float)d.z).setColor(color);
    }
}
