package flightblocks;

import com.mojang.blaze3d.vertex.*;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Client-side vehicle exhaust. Points stay in world space after the source despawns. */
final class RoundTrail {
    private static final ResourceLocation ATLAS=FlightBlocks.id("textures/entity/round_smoke.png");
    private static final int LIFE=30*20,MAX=8192;
    private static WeakReference<Object> world=new WeakReference<>(null);
    private static final int EMBER_TICKS=5;
    private record Segment(Vec3 from,Vec3 to,long time,int seed,int index,double length,int brightness){}
    private static final ArrayDeque<Segment> trail=new ArrayDeque<>();

    // Only IDs are retained, never the entities or their world.
    private static final HashMap<Integer,Segment> heads=new HashMap<>();
    static void tick(Minecraft mc){
        if(world.get()!=mc.level||mc.level==null){
            trail.clear();heads.clear();
            if(world.get()!=mc.level)world=new WeakReference<>(mc.level);
        }
        if(mc.level==null)return;
        long time=mc.level.getGameTime();
        while(!trail.isEmpty()&&time-trail.getFirst().time>=LIFE)trail.removeFirst();
        heads.values().removeIf(s->time-s.time>1||mc.level.getEntity(s.seed)==null);
    }
    static void emit(VehicleRound round,Vec3 old){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        if(world.get()!=mc.level)tick(mc);
        Vec3 a=round.lastSmoke==null?old.add(round.tailOffset()):round.lastSmoke;
        Vec3 b=round.position().add(round.tailOffset());
        round.lastSmoke=b;
        double len=a.distanceTo(b);
        if(len<.002||len>9||mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(b)>320*320)return;
        if(trail.size()>=MAX){
            var oldest=trail.removeFirst();
            heads.remove(oldest.seed,oldest);
        }
        // Sample local shadows once per tick. Client skylight can stay at 15 even at midnight.
        int brightness=mc.level.getMaxLocalRawBrightness(BlockPos.containing(b));
        var segment=new Segment(a,b,mc.level.getGameTime(),round.getId(),round.tickCount,len,brightness);
        trail.addLast(segment);
        heads.put(segment.seed,segment);
    }
    static double smooth(double t){
        t=Math.clamp(t,0,1);
        return t*t*(3-2*t);
    }
    static double fade(double age){return (1-.52*smooth((age-40)/185))*(1-smooth((age-536)/(LIFE-536)));}
    static double ember(double age,int brightness,double night){
        return Math.max(night,1-smooth((brightness-4)/8.0))*(1-smooth(age/EMBER_TICKS));
    }
    static double radius(double age,double index){
        return .24+.029*Math.min(age,105)+.004*Math.max(0,age-105)+.58*smooth(age/34)+1.2*smooth(1-index/11)*smooth(age/22);
    }
    private static Vec3 drift(Vec3 p,double age,double phase){
        double curl=Math.min(age,95)*smooth(age/36);
        return p.add(Math.max(0,age-95)*.014+curl*(.018+.009*Math.sin(phase*.45)),curl*(.012+.009*Math.cos(phase*.68)),
            curl*.013*Math.cos(phase*.28));
    }
    static void render(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(trail.isEmpty()||mc.level==null||world.get()!=mc.level)return;
        var camera=event.getCamera();
        var eye=camera.getPosition();
        Vec3 right=new Vec3(camera.getLeftVector()).reverse(),up=new Vec3(camera.getUpVector());
        var m=event.getPoseStack().last().pose();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time=mc.level.getGameTime()+partial;
        double night=Tracer.nightFactor(mc.level.getTimeOfDay(partial));
        double light=1-.62*night;
        var quality=mc.options.particles().get();
        var out=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        for(var s:trail){
            double age=time-s.time;
            if(age<0||age>=260)continue;
            double distance=eye.distanceToSqr(s.to);
            if(distance>320*320||distance<.35)continue;
            double k=Math.min(1,age);
            boolean newest=heads.get(s.seed)==s;
            var source=newest?mc.level.getEntity(s.seed):null;
            Vec3 end=source instanceof VehicleRound r0?r0.getPosition(partial).add(r0.tailOffset()):s.to;
            double phase=s.index+s.seed*5.73;
            Vec3 a=drift(s.from.subtract(eye),age,phase-1);
            Vec3 b=drift(end.subtract(eye),age-k,phase-1+k);
            if(source!=null){
                // Stop at the hot core, even on a tick with a position correction.
                var toward=b.subtract(a);
                double clear=Math.max(.15,Math.sqrt(distance)*.008);
                if(toward.lengthSqr()<=clear*clear)continue;
                b=b.subtract(toward.normalize().scale(clear));
            }
            double ra=radius(age,s.index-1),rb=radius(age-k,s.index-1+k);
            double visibility=fade(age)*(1-smooth((Math.sqrt(distance)-240)/80));
            if(visibility<.008)continue;
            // Keep the new strand continuous even at the lowest particle setting.
            Vec3 axis=a.cross(b).normalize();
            double dark=smooth(age/13);
            int core=color(light,226-124*dark,232-118*dark,237-118*dark,
                visibility*(214-214*smooth(age/120)));
            Vec3 l=axis.scale(ra),r=axis.scale(rb);
            if(age<120)quad(out,m,a.add(l),b.add(r),b.subtract(r),a.subtract(l),core,0);
            if(age<2)continue;
            double density=smooth((age-2)/12)*visibility*(1-smooth((age-140)/120));
            int samples=age>90||quality==ParticleStatus.MINIMAL||distance>185*185?1:
                Math.clamp((int)Math.ceil(s.length/.72),1,quality==ParticleStatus.ALL?5:3);
            double depth=Math.min(1,s.length/(ra*samples));
            for(int j=0;j<samples;j++){
                double f=(j+.5)/samples;
                double n=phase*5.417+f*3.13;
                double size=ra*(1.07+.15*Math.sin(n*2.7));
                Vec3 p=a.lerp(b,f).add(right.scale(ra*.22*Math.cos(n))).add(up.scale(ra*.23*Math.sin(n*4)));
                double ash=136+14*Math.sin(n*1.41)+25*smooth(age/80);
                int tint=color(light,ash-13,ash-3,ash,216*density*depth);
                Vec3 x=right.scale(size),y=up.scale(size);
                quad(out,m,p.subtract(x).add(y),p.add(x).add(y),p.add(x).subtract(y),p.subtract(x).subtract(y),
                    tint,1+Math.floorMod(s.seed+s.index*7+j*11,15));
            }
        }
        PlumeBatch.end(out,ATLAS);
        var fire=PlumeBatch.begin();
        // Faint texture fragments are discarded by the game shader. Use smoothly
        // interpolated vertex opacity for the slowly drifting remnants instead.
        for(var s:trail){
            double age=time-s.time;
            if(age<=90)break;
            if(age>=LIFE)continue;
            double distance=eye.distanceToSqr(s.to);
            if(distance>320*320||distance<.35)continue;
            double phase=s.index+s.seed*5.73;
            double r=radius(age,s.index);
            double alpha=fade(age)*smooth((age-90)/130)*(1-smooth((Math.sqrt(distance)-240)/80));
            int opacity=(int)(225*alpha*Math.min(1,s.length/r));
            if(opacity<1)continue;
            Vec3 p=drift(s.to.subtract(eye),age,phase);
            double n=phase*5.417;
            p=p.add(right.scale(r*.19*Math.cos(n))).add(up.scale(r*.19*Math.sin(n*4)));
            int tint=color(light,109,119,124,opacity);
            FlareDisplay.glow(fire,m,p,right,up,r*(1.08+.17*Math.sin(n*2.7)),tint,6);
        }
        // Use the same tail samples as the smoke. Only the newest few ticks carry light.
        for(var it=trail.descendingIterator();it.hasNext();){
            var s=it.next();
            double age=time-s.time;
            if(age>=EMBER_TICKS+1)break;
            if(age<0||(night==0&&s.brightness>=12))continue;
            var source=heads.get(s.seed)==s?mc.level.getEntity(s.seed):null;
            Vec3 end=source instanceof VehicleRound round?round.getPosition(partial).add(round.tailOffset()):s.to;
            Vec3 a=s.from.subtract(eye),b=end.subtract(eye);
            double distance=b.length();
            if(distance<.45||distance>=256)continue;
            double visibility=1-smooth((distance-218)/38);
            double tail=visibility*ember(age,s.brightness,night);
            double tip=visibility*ember(Math.max(0,age-1),s.brightness,night);
            Vec3 side=a.cross(b).normalize().scale(Math.max(.12,distance*.004));
            strand(fire,m,a,b,side.scale(3.6),0xff832e,64*tail,64*tip);
            strand(fire,m,a,b,side,0xffdb8a,176*tail,176*tip);
        }
        for(var head:heads.values()){
            if(!(mc.level.getEntity(head.seed) instanceof VehicleRound round)||round.isRemoved())continue;
            Vec3 p=round.getPosition(partial).add(round.tailOffset()).subtract(eye);
            double distance=p.length();
            if(distance<.45||distance>=256)continue;
            double radius=Math.max(.12,distance*.005)*(1+.035*Math.sin((round.tickCount+partial)*1.6));
            double fade=1-smooth((distance-218)/38);
            // Draw the luminous point last, depth tested against terrain, without sky fog tint.
            FlareDisplay.glow(fire,m,p,right,up,radius*6,((int)(49*fade)<<24)|0xff8e36,12);
            FlareDisplay.glow(fire,m,p,right,up,radius*3,((int)(135*fade)<<24)|0xffb555,12);
            FlareDisplay.glow(fire,m,p,right,up,radius*1.6,((int)(255*fade)<<24)|0xfff0ac,12);
            FlareDisplay.glow(fire,m,p,right,up,radius,((int)(255*fade)<<24)|0xffffff,12);
        }
        PlumeBatch.end(fire);
    }
    // Two soft edges around a shared spine, batched with the existing exhaust glow.
    private static void strand(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 side,int rgb,double tail,double tip){
        for(int sign=-1;sign<=1;sign+=2){
            Vec3 offset=side.scale(sign);
            out.addVertex(m,(float)a.x,(float)a.y,(float)a.z).setColor(((int)tail<<24)|rgb);
            out.addVertex(m,(float)b.x,(float)b.y,(float)b.z).setColor(((int)tip<<24)|rgb);
            out.addVertex(m,(float)(b.x+offset.x),(float)(b.y+offset.y),(float)(b.z+offset.z)).setColor(rgb);
            out.addVertex(m,(float)(a.x+offset.x),(float)(a.y+offset.y),(float)(a.z+offset.z)).setColor(rgb);
        }
    }
    private static int color(double light,double r,double g,double b,double alpha){
        return ((int)alpha<<24)|((int)(r*light)<<16)|((int)(g*light)<<8)|(int)(b*light);
    }
    private static void quad(VertexConsumer out,Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int tile){
        float u=(tile%4)*.25f+.001f,v=(tile/4)*.25f+.001f;
        vertex(out,m,a,u,v,color);vertex(out,m,b,u+.248f,v,color);
        vertex(out,m,c,u+.248f,v+.248f,color);vertex(out,m,d,u,v+.248f,color);
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 p,float u,float v,int color){
        out.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setUv(u,v).setColor(color);
    }
}
