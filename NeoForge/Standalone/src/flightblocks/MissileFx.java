package flightblocks;

import java.lang.ref.WeakReference;
import java.util.*;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import org.joml.Matrix4f;

/**
 * Smoke, flame and blast sprites of Flight Blocks missiles. Client only.
 * A sprite never changes after emission: position, size and colour follow from its age.
 */
@EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
public final class MissileFx {
    private static final ResourceLocation ATLAS=FlightBlocks.id("textures/fx/missile_fx.png");
    private static final int LIMIT=14000,COLUMNS=8,ROWS=5;
    // Atlas cells of 32 by 32 pixels. Eight loose puffs, eight young and eight dying flames, single sprites,
    // four lengths of a trail and four dense billows.
    static final int SMOKE=0,FIRE=8,OLD=16,GLOW=24,STAR=25,RING=26,DUST=27,WISP=32,CLOUD=36;
    private static final int TINT_SMOKE=0,TINT_FIRE=1,TINT_LIGHT=2,TINT_COLOR=3;

    private static final class Puff {
        double x,y,z;
        float vx,vy,vz,drag,lift,size,grow,alpha,rise,roll,spin,sky,block;
        double born;
        float life;
        int cell,rgb,tint;
        boolean flat;
        float ax,ay,az,stretch=1,wind;
        /** Smoke pales towards this colour as it thins out, or keeps its own below zero. */
        int late=-1;
        /** Light of the fire inside, and the ticks until it is gone. */
        float ember,cool=1;
        boolean mirror;
        double age(double now){return now-born;}
        double spread(double age){return drag<=0?age:-Math.expm1(-drag*age)/drag;}
    }
    /** Burning fragment that leaves its own thin trail. */
    private static final class Ember {
        Vec3 pos,motion;
        int age,life;
        float size;
    }
    /** A crater, a wreck or a burst that goes on smoking after the flash. */
    private static final class Pyre {
        Vec3 at;
        float size;
        int age,life,rgb;
        boolean fire;
        double carry;
    }
    private record Spark(Vec3 origin,Vec3 motion,double born,int life,float width){}
    private record Shake(Vec3 at,float power,double due){}

    private static final ArrayDeque<Puff> puffs=new ArrayDeque<>();
    private static final ArrayList<Ember> embers=new ArrayList<>();
    private static final ArrayDeque<Pyre> pyres=new ArrayDeque<>();
    private static final ArrayDeque<Spark> sparks=new ArrayDeque<>();
    private static final ArrayDeque<Shake> shakes=new ArrayDeque<>();
    private static WeakReference<ClientLevel> world=new WeakReference<>(null);
    private static final RandomSource rng=RandomSource.create();

    static void clear(){pyres.clear();puffs.clear();embers.clear();sparks.clear();FlashLight.clear();shakes.clear();}
    static int count(){return puffs.size();}

    static void tick(Minecraft mc){
        if(world.get()!=mc.level){
            clear();
            world=new WeakReference<>(mc.level);
            MissileSound.clear();
        }
        if(mc.level==null)return;
        if(!mc.isPaused()){
            double now=mc.level.getGameTime();
            puffs.removeIf(p->p.age(now)>=p.life);
            sparks.removeIf(s->now-s.born>=s.life);
            shakes.removeIf(s->now>s.due+40);
            embers.removeIf(e->!burn(mc.level,e));
            pyres.removeIf(p->!smoulder(mc.level,p));
        }
        MissileSound.tick(mc);
    }

    // ---- Emission

    private static double density(){
        return switch(Minecraft.getInstance().options.particles().get()){case ALL->1;case DECREASED->.6;case MINIMAL->.32;};
    }
    private static Puff add(ClientLevel level,int cell,int tint,Vec3 at,Vec3 v,float size,float grow,float life,float alpha,int rgb,double delay){
        if(puffs.size()>=LIMIT)puffs.removeFirst();
        var p=new Puff();
        p.x=at.x;p.y=at.y;p.z=at.z;
        p.vx=(float)v.x;p.vy=(float)v.y;p.vz=(float)v.z;
        p.drag=.12f;p.size=size;p.grow=grow;p.life=life;p.alpha=alpha;p.rise=tint==TINT_SMOKE?3:.6f;
        // Pixels stay square on the screen: nothing turns freely, flames only by a quarter.
        p.roll=tint==TINT_SMOKE?0:rng.nextInt(4)*Mth.HALF_PI;
        p.mirror=rng.nextBoolean();
        p.cell=cell;p.tint=tint;p.rgb=rgb;
        p.born=level.getGameTime()+delay;
        var pos=BlockPos.containing(at);
        boolean loaded=level.hasChunkAt(pos);
        p.sky=loaded?level.getBrightness(LightLayer.SKY,pos)/15f:1;
        p.block=loaded?level.getBrightness(LightLayer.BLOCK,pos)/15f:0;
        puffs.addLast(p);
        return p;
    }
    private static void spark(Vec3 at,Vec3 motion,float size,int life){
        if(sparks.size()>=600)sparks.removeFirst();
        sparks.addLast(new Spark(at,motion,world.get().getGameTime(),life,.045f*size));
    }
    private static Vec3 jitter(double r){
        return new Vec3((rng.nextDouble()-.5)*r,(rng.nextDouble()-.5)*r,(rng.nextDouble()-.5)*r);
    }

    /** One wake. The local entity and the camera feed each own one, never both for the same round. */
    static final class Wake {
        private Vec3 last;
        private int previous=-1;
        private double carry;

        void sample(Weapon w,int age,int lit,int burn,Vec3 pos,float yaw,float pitch,boolean lost){
            var mc=Minecraft.getInstance();
            if(mc.level==null||w==Weapon.KAB500||age<=previous)return;
            if(previous>=0&&age>previous+6)last=null;
            previous=age;
            if(lit<0&&w!=Weapon.M9338){last=null;return;}
            var pose=Jet.attitude(yaw,pitch,0);
            Vec3 back=new Vec3(pose.transform(new org.joml.Vector3f(0,0,1)));
            Vec3 tail=pos.add(new Vec3(pose.transform(new org.joml.Vector3f(0,MissileVisual.height(w),MissileVisual.nozzle(w)))));
            Vec3 eye=mc.gameRenderer.getMainCamera().getPosition();
            double distance=eye.distanceTo(tail);
            if(lit<0){
                last=null;
                int left=age-MissileVisual.ignition(w);
                if(left>=-MissileVisual.THRUSTER&&distance<260)thruster(mc.level,tail.subtract(back.scale(2.55)),pose,left);
                return;
            }
            var style=MotorStyle.of(w);
            if(last==null&&lit<=3&&distance<400){
                ignite(mc.level,tail,back,style,distance);
                if(w==Weapon.M9338)billow(mc.level,tail,back,distance);
            }
            Vec3 start=last;
            last=tail;
            if(start==null||distance>560)return;
            double length=start.distanceTo(tail);
            if(length<.01||length>48)return;
            float amount=MissileVisual.pause(w,lit)?0:style.trail(lit,burn);
            if(amount<=.02f){
                // A fast coasting round still draws a faint vapour line.
                if(!w.cruise()&&length>5&&distance<220&&!lost)
                    for(int i=0;i<2;i++)vapour(mc.level,start.lerp(tail,rng.nextDouble()));
                return;
            }
            var wake=style.wake;
            boolean booster=lit<burn;
            Vec3 along=tail.subtract(start).scale(1/length);
            Vec3 side=Math.abs(along.y)>.96?new Vec3(1,0,0):new Vec3(-along.z,0,along.x).normalize();
            Vec3 over=side.cross(along);
            double step=(distance<70?.72:distance<160?1.2:distance<300?2.2:4.0)*(.55+wake.size)/density();
            float scale=(float)Math.sqrt(Math.max(1,step/(.72*(.55+wake.size))));
            boolean detail=distance<190;
            carry+=length;
            int made=0;
            while(carry>=step&&made++<44){
                carry-=step;
                double f=Math.clamp(1-carry/length,0,1);
                run+=step;
                puff(mc.level,style,start.lerp(tail,f),along,side,over,amount,scale,1-f,booster,detail,made);
            }
        }
        private double run;

        /**
         * One piece of the trail: a bright torn spine right behind the motor, billows that swell out of it, and with
         * heavy motors a darker core. The air moves in slow eddies, so the straight line bends and frays while it hangs.
         */
        private void puff(ClientLevel level,MotorStyle style,Vec3 at,Vec3 along,Vec3 side,Vec3 over,
                          float amount,float scale,double early,boolean booster,boolean detail,int index){
            var w=style.wake;
            double beat=eddy(run*.11,3)*.5+eddy(run*.31,7)*.5;
            // Clean motors leave a broken thread, dirty ones a closed column.
            if(w.pattern==MotorStyle.W.RAGGED&&beat<-.16)return;
            boolean heavy=w.pattern==MotorStyle.W.ROLL||w.pattern==MotorStyle.W.PUFF,thin=w.pattern==MotorStyle.W.THREAD||w.pattern==MotorStyle.W.RIBBON||w.pattern==MotorStyle.W.RAGGED;
            float size=w.size*scale*(float)(1+.30*beat),alpha=Math.min(1,amount*(float)(.92+.22*beat));
            double push=thin?.010:heavy?.022:.017;
            Vec3 drift=side.scale(eddy(run*.045,0)*push).add(over.scale(eddy(run*.045,40)*push)).add(along.scale(-.05));
            int young=vary(mix(w.rgb,0xffffff,.42f),8),old=mix(w.rgb,0xb9bfc8,.35f);
            float linger=w.linger*(1.05f+rng.nextFloat()*.35f);
            // The spine is stretched along the path, so no beads show between two pieces.
            var spine=add(level,WISP+rng.nextInt(4),TINT_SMOKE,at,drift,size*.95f,size*w.swell*.62f,linger*.62f,alpha,young,-early);
            spine.ax=(float)along.x;spine.ay=(float)along.y;spine.az=(float)along.z;spine.stretch=2.5f;spine.late=old;spine.rise=.4f;spine.drag=.012f;spine.wind=.5f;
            if(booster&&!style.turbojet()){spine.ember=.85f*amount;spine.cool=3.2f+rng.nextFloat()*2;}
            int more=!detail?1:heavy?2:thin?(index&1):1;
            for(int k=0;k<more;k++){
                double a=rng.nextDouble()*Math.PI*2,r=size*(.18+.34*rng.nextDouble());
                Vec3 out=side.scale(Math.cos(a)).add(over.scale(Math.sin(a)));
                var p=add(level,heavy&&k==0?CLOUD+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,at.add(out.scale(r)).add(along.scale((rng.nextDouble()-.5)*.8)),
                    drift.add(out.scale(size*(.012+.022*rng.nextDouble()))),size*.72f,size*w.swell*(.86f+rng.nextFloat()*.5f),linger,alpha*(thin?.55f:.86f),vary(w.rgb,12),-early);
                p.late=old;p.rise=1.4f;p.drag=.014f;p.lift=w.lift*.7f;p.wind=.55f;
                if(booster&&detail&&!style.turbojet()){p.ember=.55f*amount;p.cool=4+rng.nextFloat()*3;}
            }
        }
    }
    /** Slow smooth motion of the air along the way, about -1 to 1. */
    private static double eddy(double x,int row){return Math.sin(x*1.9+row)*.5+Math.sin(x*4.3+row*2.1+1.3)*.32+Math.sin(x*9.1+row*.7+.4)*.18;}
    private static void vapour(ClientLevel level,Vec3 at){
        add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at,Vec3.ZERO,.22f,.5f,16,.16f,0xf4f7fb,0);
    }

    /** The gas jets at the nose of a Tor round push it over before the motor starts. */
    private static void thruster(ClientLevel level,Vec3 nose,org.joml.Quaternionf pose,int lit){
        // The back of a round that stands upright looks away from the target.
        Vec3 away=new Vec3(pose.transform(new org.joml.Vector3f(0,1,0))).multiply(1,0,1);
        if(away.lengthSqr()<1e-4)return;
        away=away.normalize();
        if(lit==-MissileVisual.THRUSTER)add(level,GLOW,TINT_LIGHT,nose,Vec3.ZERO,.8f,.5f,3,.7f,0xffc070,0);
        for(int i=0;i<4*density();i++){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,nose.add(away.scale(.15)),away.scale(.16+.26*rng.nextDouble()).add(jitter(.10)),.22f,1.1f+.7f*rng.nextFloat(),34+rng.nextFloat()*26,.8f,vary(0xdac7ab,14),rng.nextDouble()-1);
            p.drag=.13f;p.wind=.7f;p.late=0xd3cabd;
        }
    }
    /** The motor starts in mid air and hides the place in a thick pale cloud. */
    private static void billow(ClientLevel level,Vec3 tail,Vec3 back,double distance){
        for(int i=0;i<34*density()*(distance<220?1:.6);i++){
            Vec3 push=back.scale(.15+.75*rng.nextDouble()).add(jitter(.42));
            var p=add(level,CLOUD+rng.nextInt(4),TINT_SMOKE,tail.add(back.scale(.4)).add(jitter(.4)),push,.6f,2.5f+1.9f*rng.nextFloat(),80+rng.nextFloat()*80,.92f,vary(0xe0d4c2,16),rng.nextDouble()*5);
            p.drag=.11f;p.lift=.004f;p.wind=.9f;p.late=0xd6cfc4;p.ember=.9f;p.cool=9;p.rise=1.5f;
        }
    }
    /** The catapult throws a round out of its cell: no smoke to speak of, only the splinters of the cover fly up with it. */
    static void catapult(ClientLevel level,Vec3 at,Vec3 v){
        if(world.get()!=level)return;
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        for(int i=0;i<3*density();i++){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at,v.add(jitter(.10)).add(0,.05+.08*rng.nextDouble(),0),.18f,.7f+.4f*rng.nextFloat(),16+rng.nextFloat()*12,.32f,vary(0xd9d4cb,12),0);
            p.wind=.7f;
        }
        if(distance<110)for(int i=0;i<12;i++)
            chip(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,net.minecraft.world.level.block.Blocks.GREEN_TERRACOTTA.defaultBlockState()),
                at,v.x+(rng.nextDouble()-.5)*.30,.42+.42*rng.nextDouble(),v.z+(rng.nextDouble()-.5)*.30,1.1f,26+rng.nextInt(18));
    }
    /** A solid splinter or case with a real throw, which the plain particle call would blur. */
    private static void chip(net.minecraft.core.particles.ParticleOptions kind,Vec3 at,double vx,double vy,double vz,float scale,int life){
        var p=Minecraft.getInstance().particleEngine.createParticle(kind,at.x,at.y,at.z,0,0,0);
        if(p==null)return;
        p.setParticleSpeed(vx,vy,vz);p.scale(scale);p.setLifetime(life);
    }
    private static void ignite(ClientLevel level,Vec3 tail,Vec3 back,MotorStyle style,double distance){
        boolean haze=style.turbojet();
        var w=style.wake;
        float size=.55f+style.flash.size()*2.3f;
        double amount=density();
        if(!haze){
            FlashLight.add(tail,26+size*9,1.6f+size,style.plume.body,level.getGameTime(),5);
            add(level,STAR,TINT_LIGHT,tail,Vec3.ZERO,size*1.5f,size*2.1f,3.4f,1,style.plume.core,0);
            add(level,GLOW,TINT_LIGHT,tail,Vec3.ZERO,size*3.4f,size*2,5.5f,.9f,style.plume.body,0);
            for(int i=0;i<10*amount;i++)
                add(level,FIRE+rng.nextInt(4),TINT_FIRE,tail,back.scale(.35+rng.nextDouble()*.75).add(jitter(.35)),size*.42f,size*.8f,4+rng.nextFloat()*4,1,0xffffff,rng.nextDouble()*1.5);
            for(int i=0;i<(distance<90?14:5)*amount;i++)
                spark(tail,back.scale(.5+rng.nextDouble()*.9).add(jitter(.7)),.8f,7+rng.nextInt(7));
        }else add(level,GLOW,TINT_LIGHT,tail,Vec3.ZERO,size*2,size,6,.45f,style.plume.core,0);
        for(int i=0;i<(haze?9:20)*amount;i++){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,tail.add(jitter(.4)),back.scale(.2+rng.nextDouble()*.7).add(jitter(.34)),
                size*.62f,size*(1.3f+rng.nextFloat()),w.linger*(.6f+rng.nextFloat()*.4f),Math.min(1,.30f+w.opacity*.6f),vary(w.rgb,14),rng.nextDouble()*2);
            p.lift=.006f;
        }
    }

    /** Ejection of one flare: a short flash and a ring of sparks. */
    static void muzzle(net.minecraft.world.level.Level world,Vec3 at,Vec3 forward){
        if(!(world instanceof ClientLevel level))return;
        add(level,STAR,TINT_LIGHT,at.add(forward.scale(.2)),forward.scale(.1),.55f,.95f,1.6f,.95f,0xffe2a0,0);
        add(level,GLOW,TINT_LIGHT,at,Vec3.ZERO,1.2f,1.5f,2,.55f,0xffa850,0);
        if(rng.nextInt(3)==0){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at,forward.scale(.35),.16f,.75f,16,.30f,grey(170,30),0);
            p.drag=.2f;p.lift=.01f;
        }
    }
    /** Back blast behind a launch tube. */
    static void tube(net.minecraft.world.level.Level world,Vec3 at,Vec3 forward){
        if(!(world instanceof ClientLevel level))return;
        for(int i=0;i<14*density();i++){
            Vec3 v=forward.scale(-.35-rng.nextDouble()*.5).add(sphere(-1).scale(.12));
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at,v,.5f+rng.nextFloat()*.4f,1.6f+rng.nextFloat()*1.4f,34+rng.nextInt(40),.62f,grey(150,40),0);
            p.drag=.12f;p.lift=.012f;p.rise=3;
        }
        add(level,GLOW,TINT_LIGHT,at,Vec3.ZERO,2.6f,3.6f,5,.9f,0xffc070,0);
    }
    static void flareBurst(ClientLevel level,Vec3 at,Vec3 kick){
        if(world.get()!=level)return;
        add(level,STAR,TINT_LIGHT,at,Vec3.ZERO,.9f,1.5f,3.2f,1,0xfff4da,0);
        add(level,GLOW,TINT_LIGHT,at,Vec3.ZERO,2.2f,1.2f,5,.8f,0xffb867,0);
        for(int i=0;i<7*density();i++)spark(at,kick.scale(.55).add(jitter(.42)),.7f,6+rng.nextInt(7));
        for(int i=0;i<4*density();i++)
            add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at.add(jitter(.2)),kick.scale(.25).add(jitter(.12)),.28f,.9f,30+rng.nextFloat()*20,.6f,vary(0xe9e7e1,12),0);
    }
    /** Dense white magnesium smoke that sinks and curls, with drops of burning metal. */
    static void flareTrail(ClientLevel level,Vec3 from,Vec3 to,int age){
        if(world.get()!=level)return;
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(to);
        if(distance>520)return;
        double length=from.distanceTo(to),step=(distance<80?.34:distance<200?.7:1.6)/density();
        int count=Math.clamp((int)Math.ceil(length/step),1,9);
        float size=(float)(.15+.05*Math.sqrt(step/.34));
        for(int i=0;i<count;i++){
            double f=(i+rng.nextDouble())/count;
            var p=add(level,rng.nextInt(3)==0?CLOUD+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,from.lerp(to,f).add(jitter(.08)),jitter(.05),
                size,size*5.5f,58+rng.nextFloat()*44,.72f,vary(0xf0eee8,10),f-1);
            p.lift=-.002f+.006f*rng.nextFloat();p.rise=1.2f;
            if(i%2==0&&distance<140)add(level,FIRE+rng.nextInt(3),TINT_COLOR,new Vec3(p.x,p.y,p.z),Vec3.ZERO,size*1.1f,size*.5f,2.4f,.8f,0xffdf9c,f-1);
        }
        if(distance<160&&rng.nextInt(3)==0)spark(to,to.subtract(from).scale(.35).add(jitter(.14)).add(0,-.05,0),.5f,9+rng.nextInt(9));
    }

    /** Warhead picture. The sound and the shake arrive later, at the speed of sound. */
    static void blast(FlightLink.Burst b){
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(level==null||!Float.isFinite(b.power())||!Double.isFinite(b.center().lengthSqr()))return;
        if(world.get()!=level)tick(mc);
        double distance=mc.gameRenderer.getMainCamera().getPosition().distanceTo(b.center());
        MissileSound.blast(b);
        shakes.addLast(new Shake(b.center(),b.power(),level.getGameTime()+distance/MissileSound.SPEED));
        if(shakes.size()>8)shakes.removeFirst();
        boolean air=b.kind()==MissileBlast.AIR||b.kind()==MissileBlast.INTERCEPT;
        boolean water=b.kind()==MissileBlast.WATER;
        float s=(float)Math.clamp(b.power()/4.5,.45,1.8);
        double n=density()*(distance<120?1:distance<260?.7:.45);
        Vec3 c=b.center().add(0,air?0:.5*s,0);

        add(level,GLOW,TINT_LIGHT,c,Vec3.ZERO,s*(air?10:17),s*5,7,1,0xffc070,0);
        add(level,STAR,TINT_LIGHT,c,Vec3.ZERO,s*(air?6:9),s*3,2.6f,1,0xfff8e6,0);
        FlashLight.add(c.add(0,air?0:1.4*s,0),(air?46:78)*s+16,(air?4.2f:7f)*s,0xffb066,level.getGameTime(),air?9:14);
        FlashLight.add(c.add(0,air?0:3*s,0),(air?28:48)*s,(air?1.8f:3.0f)*s,0xff7a2c,level.getGameTime(),air?20:42);
        var ring=add(level,RING,TINT_LIGHT,c,Vec3.ZERO,s,s*(air?15:23),air?6:7,air?.26f:.34f,0xfff4e6,0);
        ring.flat=!air;ring.rise=.2f;
        Vec3 carry=b.kind()==MissileBlast.INTERCEPT?b.path().scale(.55*s):Vec3.ZERO;
        if(water)splash(level,c,s,n);
        else fireball(level,c,s,n,air,carry);
        if(b.kind()==MissileBlast.INTERCEPT)breakup(level,c,b.path(),s,n);
        if(!air)surface(level,b,c,s,n,water);
        int hot=(int)((b.kind()==MissileBlast.INTERCEPT?22:air?34:46)*n);
        for(int i=0;i<hot;i++)spark(c,sphere(air?-1:.02).scale(s*(.6+rng.nextDouble()*1.7)),1f+rng.nextFloat()*.9f,8+rng.nextInt(18));
        for(int i=0;i<(b.kind()==MissileBlast.INTERCEPT?0:air?6:15)*n&&embers.size()<150&&!water;i++){
            var e=new Ember();
            e.pos=c;
            e.motion=sphere(air?-.7:.30).scale(s*(.40+Math.pow(rng.nextDouble(),2)*1.15)).add(0,air?.05*s:.30*s,0);
            e.life=air?8+rng.nextInt(12):20+rng.nextInt(38);
            e.size=(.20f+rng.nextFloat()*.30f)*Math.max(.8f,s);
            embers.add(e);
        }
    }
    /**
     * The burning cloud. A few dozen lobes are thrown out together. Every lobe is a flame first and turns into its own
     * piece of smoke on the way, still lit from within. So the fire closes from the outside, as real ones do.
     */
    private static void fireball(ClientLevel level,Vec3 c,float s,double n,boolean air,Vec3 carry){
        int lobes=(int)((air?26:44)*n);
        for(int i=0;i<lobes;i++){
            Vec3 dir=sphere(air?-1:-.12);
            double reach=.55+.45*Math.cbrt(rng.nextDouble());
            Vec3 v=new Vec3(dir.x*s*(air?.50:.64)*reach,dir.y*s*(air?.50:.62)*reach+(air?.03:.26)*s,dir.z*s*(air?.50:.64)*reach).add(carry.scale(.4+rng.nextDouble()*.9));
            Vec3 at=c.add(dir.scale(s*.8*reach));
            float big=s*(1.35f+rng.nextFloat()*.95f),burn=(air?9:15)+rng.nextFloat()*(air?9:17)*s;
            float lift=air?.004f:.040f+.022f*rng.nextFloat();
            for(int k=0;k<2;k++){
                var f=add(level,FIRE+rng.nextInt(8),TINT_FIRE,at.add(jitter(s*.7)),v.scale(.9+rng.nextDouble()*.2),big*(k==0?1:.7f),big*(1.05f+rng.nextFloat()*.5f),burn*(k==0?1:.75f),1,0xffffff,rng.nextDouble()*1.4);
                f.drag=.150f;f.lift=lift;f.rise=.3f;
            }
            // Smoke of the same lobe. It carries on where the flame stops.
            var p=add(level,CLOUD+rng.nextInt(4),TINT_SMOKE,at,v,big*1.02f,big*(air?1.9f:2.6f)+s*rng.nextFloat()*1.6f,(air?150:290)+rng.nextFloat()*(air?120:230),.90f,shade(dir.y,air?74:62,34),burn*.30);
            p.drag=.150f;p.lift=lift;p.rise=burn*.42f;p.wind=1;p.late=air?0x9b999a:0x8b8580;p.ember=.95f;p.cool=burn*1.25f;
        }
        if(air){
            // Ragged rest of the round, torn off to one side.
            Vec3 away=sphere(-.4);
            for(int i=0;i<12*n;i++){
                Vec3 v=away.scale(s*(.2+rng.nextDouble()*.7)).add(jitter(s*.45));
                var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,c.add(v),v,s*(.9f+rng.nextFloat()*.7f),s*(2.2f+rng.nextFloat()*1.8f),110+rng.nextFloat()*90,.62f,grey(96,40),2+rng.nextDouble()*4);
                p.drag=.13f;p.lift=.004f;p.wind=1;p.late=0xa9aaad;p.ember=.5f;p.cool=9;
            }
            return;
        }
        // The stem: air rushes in below the rising fire and drags soot and soil after it.
        for(int i=0;i<38*n;i++){
            double f=rng.nextDouble(),a=rng.nextDouble()*Math.PI*2,r=s*(.35+rng.nextDouble()*.75);
            var p=add(level,rng.nextInt(3)==0?SMOKE+rng.nextInt(8):CLOUD+rng.nextInt(4),TINT_SMOKE,c.add(Math.cos(a)*r,-.2*s,Math.sin(a)*r),new Vec3(-Math.cos(a)*.03*s,s*(.08+.70*f),-Math.sin(a)*.03*s),
                s*(1.2f+rng.nextFloat()*.8f),s*(2.4f+rng.nextFloat()*2.2f),230+rng.nextFloat()*190,.82f,mix(grey(70,34),0x6d5c48,.35f),3+rng.nextDouble()*9);
            p.lift=.016f+.030f*(float)f;p.drag=.095f;p.rise=5;p.wind=.9f;p.late=0x958d85;p.ember=.6f*(float)(1-f);p.cool=16;
        }
        // Haze that stays over the place for half a minute.
        for(int i=0;i<18*n;i++){
            Vec3 dir=sphere(0);
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,c.add(dir.scale(s*2)),dir.scale(s*(.14+rng.nextDouble()*.36)),s*3f,s*(6+rng.nextFloat()*4),430+rng.nextFloat()*260,.30f,grey(132,30),12+rng.nextDouble()*20);
            p.lift=.010f;p.drag=.07f;p.rise=26;p.wind=1.2f;
        }
        if(pyres.size()>=10)pyres.removeFirst();
        var p=new Pyre();p.at=c.add(0,-.3*s,0);p.size=s;p.life=(int)(150+110*s);p.rgb=0x55504d;p.fire=true;pyres.addLast(p);
    }
    /** A round is hit in flight: a cross of light, a jet of fire the way it was going, and a shower of burning splinters. */
    private static void breakup(ClientLevel level,Vec3 c,Vec3 path,float s,double n){
        add(level,STAR,TINT_LIGHT,c,path.scale(.2),s*4.2f,s*4,4.5f,1,0xffe9b0,0);
        add(level,RING,TINT_LIGHT,c,Vec3.ZERO,s*.8f,s*9,5,.8f,0xffffff,.5);
        for(int i=0;i<20*n;i++){
            double f=rng.nextDouble();
            var p=add(level,FIRE+rng.nextInt(8),TINT_FIRE,c.add(path.scale(f*s*1.2)),path.scale(s*(.5+1.5*f)).add(sphere(-1).scale(s*.28*(1.2-f))),s*(1.0f-.55f*(float)f),s*.5f,7+rng.nextFloat()*9,1,0xffffff,f*2);
            p.drag=.12f;
        }
        for(int i=0;i<30*n;i++)spark(c,path.scale(s*.9*rng.nextDouble()).add(sphere(-1).scale(s*(.5+rng.nextDouble()*1.3))),1.2f+rng.nextFloat(),14+rng.nextInt(20));
        // A few glowing bits only. They burn out in the air, long before they could draw lines down to the ground.
        for(int i=0;i<5*n&&embers.size()<150;i++){
            var e=new Ember();e.pos=c;e.motion=path.scale(s*1.1*rng.nextDouble()).add(sphere(-.3).scale(s*(.3+rng.nextDouble()*.9)));e.life=9+rng.nextInt(15);e.size=.14f+rng.nextFloat()*.22f;embers.add(e);
        }
    }
    /** What is left in the motor goes off in the falling tail. */
    /** A closed streak from one tick to the next: stretched pieces along the path and loose tufts beside it. */
    static void streak(ClientLevel level,Vec3 from,Vec3 to,float size,float grow,float life,float alpha,int rgb,int late,float lift,double distance){
        if(world.get()!=level||alpha<.02f)return;
        double length=from.distanceTo(to);
        if(length<.02||length>40)return;
        Vec3 along=to.subtract(from).scale(1/length);
        double step=Math.max(size*2.6,distance<90?1.1:distance<200?2.2:4)/Math.sqrt(density());
        int count=Math.clamp((int)Math.ceil(length/step),1,8);
        // One piece covers its share of the way, whatever the speed.
        float half=(float)(length/count*.62);
        for(int i=0;i<count;i++){
            double f=(i+.5)/count;
            Vec3 at=from.lerp(to,f);
            var p=add(level,WISP+rng.nextInt(4),TINT_SMOKE,at,jitter(.012),size,grow*size*2,life*(.85f+rng.nextFloat()*.3f),alpha,vary(rgb,8),f-1);
            p.ax=(float)along.x;p.ay=(float)along.y;p.az=(float)along.z;p.stretch=Math.max(1.4f,half/size);
            p.late=late;p.rise=.5f;p.drag=.012f;p.wind=.4f;p.lift=lift;
            if(distance<150&&life>24&&i%2==0){
                var q=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at.add(jitter(size*1.4)),jitter(.03),size*.8f,grow*(.75f+rng.nextFloat()*.4f),life*.9f,alpha*.6f,vary(rgb,12),f-1);
                q.late=late;q.rise=2;q.drag=.014f;q.wind=.5f;q.lift=lift;
            }
        }
    }
    /** One loose puff that is blown away. */
    static void waft(ClientLevel level,Vec3 at,Vec3 push,float size,float grow,float life,float alpha,int rgb,int count){
        if(world.get()!=level)return;
        for(int i=0;i<count;i++){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at.add(jitter(.2)),push.add(jitter(.08)),size,grow,life*(.8f+rng.nextFloat()*.4f),alpha,vary(rgb,14),rng.nextDouble()-1);
            p.late=0xa8a6a6;p.lift=.008f;p.wind=.6f;p.drag=.08f;
        }
    }
    /** Colour of the dust of a block. */
    static int earth(ClientLevel level,BlockPos pos){
        var state=level.getBlockState(pos);
        int c=state.getMapColor(level,pos).col;
        if(state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK))c=0x8d7a5c;
        return mix(c,0xb9ae9c,.45f);
    }
    /** Dust that rolls away under a low aircraft, spray over water. */
    static void dust(ClientLevel level,Vec3 at,Vec3 v,Vec3 back,Vec3 across,float force,boolean ground,boolean water,int rgb){
        if(world.get()!=level)return;
        double n=(1.5+6*force)*density();
        int count=(int)n+(rng.nextDouble()<n-(int)n?1:0);
        for(int i=0;i<count;i++){
            double side=rng.nextDouble()*2-1,way=rng.nextDouble();
            Vec3 p0=at.add(across.scale(side*(ground?1.6:2.4))).subtract(ground?Vec3.ZERO:v.scale(way));
            Vec3 push=across.scale(side*(.10+.22*force)).add(back.scale(ground?.25+.5*force*rng.nextDouble():-.10)).add(0,(water?.16:.05)*force*(.4+rng.nextDouble()),0);
            var p=add(level,water?DUST+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,p0,push,.35f+.3f*force,(water?1.5f:2.4f)*(.6f+.6f*force)*(.7f+rng.nextFloat()*.6f),(water?16:34)+rng.nextFloat()*(water?14:34),Math.min(.9f,.34f+.5f*force),vary(rgb,18),-way);
            p.drag=.10f;p.lift=water?-.012f:.004f;p.wind=.5f;p.rise=2;
        }
    }
    /** One tick of cannon fire: flash, tongues of flame, gun gas and a brass case. */
    static void cannon(net.minecraft.world.level.Level world,Vec3 at,Vec3 forward,Vec3 v,float size,boolean aircraft){
        if(!(world instanceof ClientLevel level)||MissileFx.world.get()!=level)return;
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        if(distance>420)return;
        Vec3 base=at.subtract(v);
        add(level,STAR,TINT_LIGHT,base.add(forward.scale(.45)),v,(.55f+.35f*rng.nextFloat())*size,.95f*size,1.7f,1,0xffe6b0,0);
        add(level,GLOW,TINT_LIGHT,base.add(forward.scale(.3)),v,1.7f*size,1.3f*size,1.9f,.6f,0xffa448,0);
        for(int i=0;i<(!aircraft?1:distance<120?3:1);i++)
            add(level,FIRE+rng.nextInt(3),TINT_COLOR,base.add(forward.scale(.25+i*.48*size)),v.add(forward.scale(.25)).add(jitter(.05)),(.40f-.08f*i)*size,.34f*size,1.4f+rng.nextFloat()*1.2f,1,i==0?0xfff1c8:0xffcf86,0);
        if(rng.nextInt(2)==0)FlashLight.add(at,11*size,1.1f,0xffb060,level.getGameTime(),2);
        // The smoke and the cases of a vehicle come from BatteryFx.
        if(distance>200||!aircraft)return;
        // Gun gas, swept back along the aircraft.
        var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at,v.scale(.30).add(forward.scale(.05)).add(jitter(.10)),.22f*size,1.0f*size,16+rng.nextFloat()*10,.46f,grey(176,34),rng.nextDouble()-1);
        p.drag=.16f;p.lift=.006f;p.wind=.6f;p.late=0xd2d3d5;
        if(distance<56&&Minecraft.getInstance().options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL)
            level.addParticle(CASE,at.x-forward.x*1.1,at.y-.45,at.z-forward.z*1.1,v.x*.8+(rng.nextDouble()-.5)*.12,v.y*.8-.10,v.z*.8+(rng.nextDouble()-.5)*.12);
    }
    private static final net.minecraft.core.particles.ParticleOptions CASE=new net.minecraft.core.particles.ItemParticleOption(
        net.minecraft.core.particles.ParticleTypes.ITEM,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT));
    private static int noises;
    private static long noiseTick;
    /** A shell arrives: earth, chips and sparks, a column of water, the flash of its charge, and the whine when it skips off. */
    static void bullet(ClientLevel level,Avionics.Trace t){
        if(world.get()!=level)return;
        Vec3 at=t.end(),in=t.end().subtract(t.start());
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        if(distance>300)return;
        boolean skip=(t.flags()&4)!=0,water=(t.flags()&8)!=0,target=(t.flags()&16)!=0,charge=(t.flags()&32)!=0,close=distance<130;
        Vec3 n=target?in.normalize().scale(-1):Vec3.atLowerCornerOf(net.minecraft.core.Direction.from3DDataValue(t.face()).getNormal());
        var state=net.minecraft.world.level.block.Block.stateById(t.block());
        var pos=BlockPos.containing(at.subtract(n.scale(.1)));
        boolean hard=!target&&!water&&state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE);
        double much=density()*(close?1:.45);
        if(water){
            for(int i=0;i<6*much;i++){
                var p=add(level,DUST+rng.nextInt(4),TINT_SMOKE,at,new Vec3(0,.16+.30*rng.nextDouble(),0).add(jitter(.10)),.22f,.55f+.5f*rng.nextFloat(),13+rng.nextFloat()*9,.9f,vary(0xe9f3f8,10),rng.nextDouble()*1.5);
                p.drag=.09f;p.lift=-.016f;
            }
        }else if(!target){
            int rgb=hard?mix(state.getMapColor(level,pos).col,0xc4bcae,.35f):earth(level,pos);
            for(int i=0;i<(hard?4:7)*much;i++){
                Vec3 push=n.scale(.14+.48*rng.nextDouble()).add(jitter(.15)).add(skip?in.normalize().scale(.16):Vec3.ZERO);
                var p=add(level,i%2==0?DUST+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,at.add(n.scale(.08)),push,.24f,.8f+.9f*rng.nextFloat(),20+rng.nextFloat()*24,.92f,vary(rgb,20),rng.nextDouble());
                p.drag=.13f;p.lift=i%2==0?-.014f:.003f;p.wind=.5f;
            }
            if(close)for(int i=0;i<4;i++)level.addParticle(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,state),
                at.x,at.y,at.z,n.x*2+(rng.nextDouble()-.5)*3,n.y*3+rng.nextDouble(),n.z*2+(rng.nextDouble()-.5)*3);
        }
        if(hard||target||skip&&!water){
            Vec3 way=skip?in.normalize().subtract(n.scale(2*in.normalize().dot(n))):n;
            for(int i=0;i<(target?6:skip?7:4)*much;i++)spark(at,way.scale(.35+.55*rng.nextDouble()).add(jitter(.5)),.6f,5+rng.nextInt(9));
        }
        if(charge){
            add(level,STAR,TINT_LIGHT,at.add(n.scale(.15)),Vec3.ZERO,.6f,1.0f,2,1,0xffe0a0,0);
            for(int i=0;i<2*much;i++)add(level,FIRE+rng.nextInt(8),TINT_FIRE,at.add(n.scale(.15)),n.scale(.05).add(jitter(.10)),.34f,.35f,3+rng.nextFloat()*3,1,0xffffff,0);
            if(!water)add(level,CLOUD+rng.nextInt(4),TINT_SMOKE,at.add(n.scale(.2)),n.scale(.06).add(jitter(.05)),.32f,.95f,22+rng.nextFloat()*14,.8f,grey(86,40),1).late=0xaaa8a8;
        }
        // Three noises in one tick are enough for a whole burst.
        if(noiseTick!=level.getGameTime()){noiseTick=level.getGameTime();noises=0;}
        if(noises>=3||distance>120)return;
        float loud=(float)Math.pow(1-distance/120,1.5);
        int delay=(int)(distance/MissileSound.SPEED);
        if(skip&&!water&&rng.nextInt(3)>0){noises++;MissileSound.cue("bullet_ricochet",at,loud*.85f,.80f+rng.nextFloat()*.35f,delay);}
        else if(rng.nextInt(2)==0){noises++;MissileSound.cue(water?"bullet_water":target||hard?"bullet_hard":"bullet_earth",at,loud*.8f,.85f+rng.nextFloat()*.3f,delay);}
    }
    /** One tongue of flame that stays with a moving body. */
    static void lick(ClientLevel level,Vec3 at,Vec3 v,float size){
        if(world.get()!=level||rng.nextDouble()>density())return;
        // The aircraft is drawn between its last two places, so the flame starts at the earlier one.
        var p=add(level,FIRE+rng.nextInt(8),TINT_FIRE,at.subtract(v),v.scale(.97).add(0,.02,0),size,size*.4f,3+rng.nextFloat()*4,1,0xffffff,0);
        p.drag=0;p.lift=.01f;
    }
    /** A shell or a splinter goes through the skin. */
    static void strike(ClientLevel level,Vec3 at,Vec3 out,Vec3 v,float power,double distance){
        if(world.get()!=level||distance>420)return;
        at=at.subtract(v);
        add(level,STAR,TINT_LIGHT,at.add(out.scale(.15)),v,.35f+.4f*power,.5f+.5f*power,2.2f,1,0xffe3a8,0);
        for(int i=0;i<(4+7*power)*density();i++)spark(at,v.scale(.6).add(out.scale(.18+.3*rng.nextDouble())).add(jitter(.42)),.7f,6+rng.nextInt(8));
        for(int i=0;i<(1+3*power)*density();i++){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,at,v.scale(.35).add(out.scale(.10)).add(jitter(.10)),.18f+.14f*power,.7f+.7f*power,20+rng.nextFloat()*20,.8f,grey(70,40),0);
            p.late=0xa6a4a5;p.drag=.12f;p.wind=.6f;
        }
        if(power>.7f)for(int i=0;i<3*density();i++)add(level,FIRE+rng.nextInt(8),TINT_FIRE,at,v.scale(.7).add(jitter(.14)),.3f*power,.45f*power,4+rng.nextFloat()*4,1,0xffffff,0);
    }
    /** A wing or a tail comes off: fuel flashes, plates and sparks fly. */
    static void tear(ClientLevel level,Vec3 at,Vec3 v,float size){
        if(world.get()!=level)return;
        at=at.subtract(v);
        add(level,STAR,TINT_LIGHT,at,v.scale(.6),1.5f*size,2.2f*size,3.2f,1,0xffe9b0,0);
        FlashLight.add(at,24*size,2.2f,0xff9040,level.getGameTime(),7);
        for(int i=0;i<13*size*density();i++){
            Vec3 push=v.scale(.45+.4*rng.nextDouble()).add(sphere(-1).scale(.22*size));
            add(level,FIRE+rng.nextInt(8),TINT_FIRE,at,push,(.6f+rng.nextFloat()*.4f)*size,.9f*size,7+rng.nextFloat()*7,1,0xffffff,rng.nextDouble()).drag=.12f;
            var p=add(level,CLOUD+rng.nextInt(4),TINT_SMOKE,at,push,.7f*size,(1.7f+rng.nextFloat())*size,60+rng.nextFloat()*50,1,grey(52,26),3+rng.nextDouble()*4);
            p.drag=.12f;p.late=0x9b999a;p.ember=.8f;p.cool=9;p.wind=1;
        }
        for(int i=0;i<18*size*density();i++)spark(at,v.scale(.5).add(sphere(-1).scale(.3+rng.nextDouble()*.7)),1,9+rng.nextInt(12));
    }
    /** Ground under a point, or null when there is none within so many blocks. */
    private static net.minecraft.world.phys.BlockHitResult below(ClientLevel level,Vec3 at,double reach){
        var hit=level.clip(new net.minecraft.world.level.ClipContext(at,at.subtract(0,reach,0),net.minecraft.world.level.ClipContext.Block.COLLIDER,
            net.minecraft.world.level.ClipContext.Fluid.NONE,net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS?null:hit;
    }
    /** Dust that the pressure of a shot drives over the ground. Paved ground gives little. */
    private static void blast(ClientLevel level,Vec3 at,Vec3 way,double reach,double amount,float size){
        var hit=below(level,at,reach);
        if(hit==null)return;
        var state=level.getBlockState(hit.getBlockPos());
        double power=1-hit.getLocation().distanceTo(at)/(reach*1.25);
        if(state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE))power*=.38;
        int rgb=earth(level,hit.getBlockPos());
        double n=amount*power*density();
        for(int i=(int)n+(rng.nextDouble()<n-(int)n?1:0);i>0;i--){
            var p=add(level,rng.nextInt(3)==0?CLOUD+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,hit.getLocation().add(way.x*rng.nextDouble()*2.2+(rng.nextDouble()-.5)*.8,.25+.35*rng.nextDouble(),way.z*rng.nextDouble()*2.2+(rng.nextDouble()-.5)*.8),
                new Vec3(way.x,0,way.z).scale(.10+.42*rng.nextDouble()).add((rng.nextDouble()-.5)*.44,.02+.07*rng.nextDouble(),(rng.nextDouble()-.5)*.44),
                .5f*size,(2.0f+1.5f*rng.nextFloat())*size,55+rng.nextFloat()*50,(float)Math.min(.9,.45+.5*power),vary(rgb,18),rng.nextDouble());
            p.drag=.11f;p.lift=.003f;p.wind=.7f;p.late=mix(rgb,0xd8d2c6,.5f);
        }
    }
    /** One gun of an air defence vehicle fires for a tick: brown smoke ahead, above and below the brake, dust, and the hot breech behind. */
    static void battery(ClientLevel level,Vec3 muzzle,Vec3 breech,Vec3 f,Vec3 up,Vec3 out,Vec3 v){
        if(world.get()!=level)return;
        cannon(level,muzzle.subtract(f.scale(.15)),f,v,.46f,false);
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(muzzle);
        if(distance>300)return;
        double much=density()*(distance<120?1:.55);
        if(rng.nextDouble()<much){
            var p=add(level,rng.nextInt(3)==0?CLOUD+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,muzzle.add(f.scale(.5)),v.add(f.scale(.75+.65*rng.nextDouble())).add(jitter(.12)),.32f,2.0f+1.3f*rng.nextFloat(),38+rng.nextFloat()*30,.66f,vary(0x9c8775,18),rng.nextDouble()-1);
            p.drag=.13f;p.lift=.005f;p.wind=.7f;p.late=0xb8aba0;p.rise=2;
        }
        for(int k=-1;k<=1;k+=2)if(rng.nextDouble()<.55*much){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,muzzle.add(f.scale(.1)),v.add(up.scale(k*(.38+.34*rng.nextDouble()))).add(f.scale(.08)).add(jitter(.10)),.24f,1.5f+rng.nextFloat(),30+rng.nextFloat()*26,.58f,vary(0xa08c7a,18),rng.nextDouble()-1);
            p.drag=.13f;p.lift=.005f;p.wind=.7f;p.late=0xb8aba0;p.rise=2;
        }
        if(distance<160)blast(level,muzzle.add(f.scale(.6)),f,8,1.5,1);
        if(distance>110)return;
        // Hot gas and glow at the breech, cases thrown out to the side.
        if(rng.nextInt(3)>0)add(level,GLOW,TINT_LIGHT,breech.subtract(v),v,.40f+.25f*rng.nextFloat(),.4f,1.6f,.75f,0xff5a2a,0);
        if(rng.nextDouble()<.5*much){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,breech.add(jitter(.12)),v.scale(.6).subtract(f.scale(.05)).add(0,.04,0).add(jitter(.05)),.17f,.85f+.5f*rng.nextFloat(),26+rng.nextFloat()*22,.5f,vary(0xc9d2dc,12),0);
            p.lift=.010f;p.wind=.8f;p.rise=2;
        }
        if(distance<56&&Minecraft.getInstance().options.particles().get()!=net.minecraft.client.ParticleStatus.MINIMAL)for(int i=0;i<2;i++)
            chip(CASE,breech.add(0,-.2,0).add(out.scale(.25)),v.x+out.x*(.12+.12*rng.nextDouble())-f.x*.12,.07+.09*rng.nextDouble(),v.z+out.z*(.12+.12*rng.nextDouble())-f.z*.12,.55f,40);
    }
    /** A round leaves its tube on its own motor: fire and a thick pale cloud behind the tube, splinters of the cover in front. */
    static void backblast(ClientLevel level,Vec3 rear,Vec3 front,Vec3 f,Vec3 v){
        if(world.get()!=level)return;
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(rear);
        if(distance>700)return;
        double much=density()*(distance<220?1:.6);
        add(level,STAR,TINT_LIGHT,rear,v,1.5f,2.6f,3.4f,1,0xffe2a4,0);
        add(level,GLOW,TINT_LIGHT,rear,v,3.6f,2.6f,8,.9f,0xffa040,0);
        FlashLight.add(rear,30,2.4f,0xffa050,level.getGameTime(),8);
        shakes.addLast(new Shake(rear,.8f,level.getGameTime()+distance/MissileSound.SPEED));
        Vec3 back=f.scale(-1);
        for(int i=0;i<17*much;i++){
            Vec3 push=back.scale(.16+.55*rng.nextDouble()).add(0,.06+.20*rng.nextDouble(),0).add(jitter(.26));
            var p=add(level,FIRE+rng.nextInt(8),TINT_FIRE,rear.add(jitter(.3)),push,.6f+.4f*rng.nextFloat(),1.0f+.5f*rng.nextFloat(),7+rng.nextFloat()*9,1,0xffffff,rng.nextDouble()*3);
            p.drag=.14f;p.lift=.010f;
        }
        for(int i=0;i<36*much;i++){
            // Most of it goes back and up, some rolls forward over the roof.
            Vec3 push=i%5==0?f.scale(.10+.25*rng.nextDouble()).add(jitter(.30)):back.scale(.12+.62*rng.nextDouble()).add(0,.05+.26*rng.nextDouble(),0).add(jitter(.40));
            var p=add(level,CLOUD+rng.nextInt(4),TINT_SMOKE,rear.add(jitter(.5)),push,.85f,3.1f+2.3f*rng.nextFloat(),95+rng.nextFloat()*90,.94f,vary(0xe2d9c8,16),rng.nextDouble()*5);
            p.drag=.115f;p.lift=.010f;p.wind=.9f;p.late=0xd6cfc4;p.ember=.9f;p.cool=11;p.rise=1.5f;
        }
        for(int i=0;i<6*much;i++){
            var p=add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,front.add(jitter(.15)),f.scale(.15+.4*rng.nextDouble()).add(jitter(.16)),.3f,1.4f+rng.nextFloat(),40+rng.nextFloat()*30,.7f,vary(0xe2d9c8,16),rng.nextDouble()*2);
            p.drag=.12f;p.wind=.7f;
        }
        blast(level,rear,back,8,20,1.25f);
        if(distance<110)for(int i=0;i<12;i++){
            double go=.35+.55*rng.nextDouble();
            chip(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,net.minecraft.world.level.block.Blocks.GREEN_TERRACOTTA.defaultBlockState()),
                front,f.x*go+(rng.nextDouble()-.5)*.3,f.y*go+.25*rng.nextDouble(),f.z*go+(rng.nextDouble()-.5)*.3,1.1f,26+rng.nextInt(18));
        }
    }
    /** Rubber smoke of a wheel that meets the runway. */
    static void tyre(ClientLevel level,Vec3 at,Vec3 v){
        if(world.get()!=level)return;
        for(int i=0;i<11*density();i++){
            var p=add(level,i%3==0?CLOUD+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,at.subtract(v.scale(rng.nextDouble()*.6)).add(jitter(.25)),v.scale(.10+.14*rng.nextDouble()).multiply(1,0,1).add(jitter(.10)).add(0,.03,0),
                .26f,1.1f+rng.nextFloat()*.8f,26+rng.nextFloat()*26,.78f,vary(0xd9dadb,14),0);
            p.drag=.13f;p.lift=.007f;p.wind=.5f;
        }
    }
    /** Fire and black smoke of a burning aircraft. */
    static void wreck(ClientLevel level,Vec3 from,Vec3 to,float size,float fire,double distance){
        if(world.get()!=level||distance>560)return;
        double length=from.distanceTo(to);
        if(length>40)return;
        int count=Math.clamp((int)Math.ceil(length/((distance<160?.42:1.1)*Math.max(.5,size))*density()),1,12);
        for(int i=0;i<count;i++){
            double f=(i+rng.nextDouble())/count;
            Vec3 at=from.lerp(to,f);
            var p=add(level,rng.nextInt(3)<2?CLOUD+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,at.add(jitter(.3*size)),jitter(.06),(.6f+.25f*rng.nextFloat())*size,(2.3f+rng.nextFloat()*1.4f)*size,80+rng.nextFloat()*70,.95f,vary(0x322f30,14),f-1);
            p.lift=.013f;p.rise=1.5f;p.wind=1;p.late=0x9c999a;p.ember=fire;p.cool=7;
            if(rng.nextFloat()<fire*1.4f)add(level,FIRE+rng.nextInt(8),TINT_FIRE,at,jitter(.08),.72f*size,.5f*size,4+rng.nextFloat()*6,1,0xffffff,f-1);
        }
        if(fire>.3f&&distance<200&&rng.nextInt(2)==0)spark(to,to.subtract(from).scale(.45).add(jitter(.5)),.8f,9+rng.nextInt(10));
    }
    static void cookOff(ClientLevel level,Vec3 at,Vec3 motion){
        if(world.get()!=level)return;
        double n=density();
        add(level,STAR,TINT_LIGHT,at,motion.scale(.5),1.6f,1.8f,3.5f,1,0xffe9b0,0);
        add(level,GLOW,TINT_LIGHT,at,motion.scale(.5),4,3,5,.9f,0xffa040,0);
        FlashLight.add(at,30,2.6f,0xff9040,level.getGameTime(),8);
        for(int i=0;i<12*n;i++){
            Vec3 v=motion.scale(.6).add(sphere(-1).scale(.34));
            add(level,FIRE+rng.nextInt(8),TINT_FIRE,at,v,.75f+rng.nextFloat()*.4f,.7f,8+rng.nextFloat()*7,1,0xffffff,rng.nextDouble()).drag=.14f;
            var p=add(level,CLOUD+rng.nextInt(4),TINT_SMOKE,at,v,.8f,1.6f+rng.nextFloat(),70+rng.nextFloat()*50,1,grey(66,30),4+rng.nextDouble()*3);
            p.drag=.14f;p.late=0x9b999a;p.ember=.8f;p.cool=9;p.wind=1;
        }
        for(int i=0;i<14*n;i++)spark(at,motion.scale(.4).add(sphere(-1).scale(.4+rng.nextDouble()*.8)),1,10+rng.nextInt(12));
    }
    /** Over water: a white column that stands up, spreads and rains back. */
    private static void splash(ClientLevel level,Vec3 c,float s,double n){
        for(int i=0;i<64*n;i++){
            double f=Math.pow(rng.nextDouble(),.7),a=rng.nextDouble()*Math.PI*2,r=s*rng.nextDouble()*.8;
            var p=add(level,rng.nextInt(3)==0?SMOKE+rng.nextInt(8):CLOUD+rng.nextInt(4),TINT_SMOKE,c.add(Math.cos(a)*r,0,Math.sin(a)*r),new Vec3(Math.cos(a)*s*.16*(1.2-f),s*(.35+1.7*f),Math.sin(a)*s*.16*(1.2-f)),
                s*(1.1f+rng.nextFloat()*.7f),s*(2.2f+rng.nextFloat()*2f),60+rng.nextFloat()*70,.84f,vary(0xe9f2f6,12),rng.nextDouble()*3);
            p.drag=.10f;p.lift=-.020f*(float)f;p.rise=1.2f;p.wind=.6f;
        }
    }
    /** Fire and dirty smoke behind a falling hulk. The flame dies on the way down. */
    static void hulk(ClientLevel level,Vec3 from,Vec3 to,int age,boolean tail){
        if(world.get()!=level)return;
        double length=from.distanceTo(to),distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(to);
        if(distance>560)return;
        float hot=Math.max(0,1-age/(tail?120f:46f));
        int count=Math.clamp((int)Math.ceil(length/(distance<160?.55:1.3)*density()),1,9);
        for(int i=0;i<count;i++){
            double f=(i+rng.nextDouble())/count;
            Vec3 at=from.lerp(to,f);
            var p=add(level,rng.nextInt(3)==0?CLOUD+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,at.add(jitter(.15)),jitter(.05),
                (tail?.44f:.26f)+.18f*rng.nextFloat(),(tail?1.5f:.8f)+rng.nextFloat()*.8f,70+rng.nextFloat()*70,tail?1:.5f,mix(0x3c3a3b,0x8c8a8c,(1-hot)*.7f),f-1);
            p.lift=.012f;p.rise=1.5f;p.wind=1;p.late=0xa3a1a2;p.ember=hot;p.cool=5;
            if(hot>.1f)add(level,FIRE+rng.nextInt(8),TINT_FIRE,at,jitter(.06),(tail?.50f:.28f)*(.5f+hot),.24f,4+rng.nextFloat()*6,1,0xffffff,f-1);
        }
        if(hot>.2f&&distance<200&&rng.nextInt(3)==0)spark(to,to.subtract(from).scale(.5).add(jitter(.5)),.7f,9+rng.nextInt(10));
    }
    /** The hulk hits the ground: a knock, dust and a small fire, no crater. */
    static void thud(ClientLevel level,Vec3 at){
        if(world.get()!=level)return;
        for(int i=0;i<16*density();i++){
            double a=rng.nextDouble()*Math.PI*2,v=.12+rng.nextDouble()*.25;
            var p=add(level,DUST+rng.nextInt(4),TINT_SMOKE,at.add(0,.2,0),new Vec3(Math.cos(a)*v,.05+rng.nextDouble()*.18,Math.sin(a)*v),.5f+rng.nextFloat()*.4f,1.3f+rng.nextFloat(),40+rng.nextFloat()*40,.6f,vary(0x857a68,20),0);
            p.drag=.12f;p.wind=.5f;
        }
        for(int i=0;i<8;i++)spark(at.add(0,.3,0),sphere(.1).scale(.35+rng.nextDouble()*.4),.8f,10+rng.nextInt(10));
        if(pyres.size()>=10)pyres.removeFirst();
        var p=new Pyre();p.at=at.add(0,.1,0);p.size=.42f;p.life=120;p.rgb=0x3a393b;p.fire=true;pyres.addLast(p);
        MissileSound.thud(at);
    }
    /** One tick of a burning crater. The smoke gets thinner and paler until it stops. */
    private static boolean smoulder(ClientLevel level,Pyre p){
        if(++p.age>p.life)return false;
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(p.at);
        if(distance>700)return true;
        float left=1-p.age/(float)p.life;
        p.carry+=(.35+1.25*left)*density()*(distance<200?1:.6);
        while(p.carry>=1){
            p.carry--;
            Vec3 at=p.at.add((rng.nextDouble()-.5)*p.size*2.2,rng.nextDouble()*.4,(rng.nextDouble()-.5)*p.size*2.2);
            var puff=add(level,rng.nextInt(3)==0?SMOKE+rng.nextInt(8):CLOUD+rng.nextInt(4),TINT_SMOKE,at,new Vec3((rng.nextDouble()-.5)*.05,.10+.16*left*p.size,(rng.nextDouble()-.5)*.05),
                p.size*(.55f+.4f*rng.nextFloat()),p.size*(2.4f+1.8f*rng.nextFloat()),130+rng.nextFloat()*110,.30f+.55f*left,mix(p.rgb,0x8d8d90,(1-left)*.8f),rng.nextDouble());
            puff.lift=.055f;puff.drag=.05f;puff.rise=7;puff.wind=1;
        }
        if(p.fire&&left>.35f&&distance<240&&rng.nextInt(2)==0){
            Vec3 at=p.at.add((rng.nextDouble()-.5)*p.size*1.7,.1,(rng.nextDouble()-.5)*p.size*1.7);
            add(level,FIRE+rng.nextInt(8),TINT_FIRE,at,new Vec3(0,.05+rng.nextDouble()*.06,0),p.size*.42f*left,p.size*.6f*left,9+rng.nextFloat()*8,1,0xffffff,0).lift=.02f;
        }
        return true;
    }
    private static void surface(ClientLevel level,FlightLink.Burst b,Vec3 c,float s,double n,boolean water){
        BlockPos hit=BlockPos.containing(b.center().add(b.path().scale(.6)));
        BlockState state=level.getBlockState(hit);
        if(state.isAir())state=level.getBlockState(hit.below());
        int dust=water?0xdcebf2:0x8f7f69;
        if(!water&&!state.isAir()){
            int map=state.getMapColor(level,hit).col;
            if(map!=0)dust=mix(map,0xa79a86,.74f);
        }
        // The pressure wave lifts a flat skirt of dust that runs out along the ground.
        int pale=mix(dust,0xd8cfc0,.45f);
        for(int i=0;i<64*n;i++){
            double angle=rng.nextDouble()*Math.PI*2,speed=s*(.75+rng.nextDouble()*1.25);
            var p=add(level,rng.nextInt(3)==0?DUST+rng.nextInt(4):SMOKE+rng.nextInt(8),TINT_SMOKE,c.add(Math.cos(angle)*s,-.3*s,Math.sin(angle)*s),
                new Vec3(Math.cos(angle)*speed,.02+rng.nextDouble()*.06,Math.sin(angle)*speed),
                s*(.9f+rng.nextFloat()*.7f),s*(2.8f+rng.nextFloat()*2.4f),90+rng.nextFloat()*120,.62f,vary(dust,18),rng.nextDouble()*1.5);
            p.drag=.13f;p.lift=.003f;p.rise=1.2f;p.wind=.5f;p.late=pale;
        }
        // Soil and stones shoot up in separate spikes, slow down and fall apart.
        for(int k=0;k<(water?0:13*n);k++){
            Vec3 dir=sphere(.42);
            double force=s*(.75+rng.nextDouble()*1.05);
            int dark=mix(dust,0x3b3028,.48f);
            for(int i=0;i<9;i++){
                double f=(i+1)/9.;
                var p=add(level,DUST+rng.nextInt(4),TINT_SMOKE,c.add(dir.scale(s*.4*f)),dir.scale(force*f).add(jitter(.05*s)),
                    s*(.80f-.42f*(float)f),s*(1.35f-.7f*(float)f),34+rng.nextFloat()*34,.92f,vary(dark,16),rng.nextDouble()*.8);
                p.drag=.085f;p.lift=-.075f*(float)f;p.rise=.5f;p.late=dust;
            }
        }
        if(!state.isAir()&&!water){
            var type=new BlockParticleOption(ParticleTypes.BLOCK,state);
            for(int i=0;i<46*n;i++){
                Vec3 v=sphere(.35).scale(s*(.4+rng.nextDouble()*.9));
                level.addParticle(type,true,c.x,c.y+.6,c.z,v.x,v.y,v.z);
            }
        }else if(water)for(int i=0;i<60*n;i++){
            Vec3 v=sphere(.55).scale(s*(.4+rng.nextDouble()));
            level.addParticle(ParticleTypes.SPLASH,true,c.x,c.y+.4,c.z,v.x,v.y,v.z);
        }
    }
    private static boolean burn(ClientLevel level,Ember e){
        if(++e.age>e.life)return false;
        Vec3 next=e.pos.add(e.motion);
        var at=BlockPos.containing(next);
        if(!level.hasChunkAt(at)||!level.getBlockState(at).getCollisionShape(level,at).isEmpty())return false;
        for(int i=0;i<2;i++){
            Vec3 p=e.pos.lerp(next,(i+rng.nextDouble())/2);
            add(level,SMOKE+rng.nextInt(8),TINT_SMOKE,p,jitter(.03),e.size*.8f,e.size*2.6f,26+rng.nextFloat()*22,.6f,grey(58,30),0).lift=.012f;
        }
        if(e.age<e.life*.6)add(level,FIRE+rng.nextInt(4),TINT_FIRE,next,Vec3.ZERO,e.size,e.size*.4f,3.2f,1,0xffffff,0);
        e.pos=next;
        e.motion=e.motion.scale(.965).add(0,-.042,0);
        return true;
    }
    private static Vec3 sphere(double floor){
        double y=floor+rng.nextDouble()*(1-floor),a=rng.nextDouble()*Math.PI*2,r=Math.sqrt(Math.max(0,1-y*y));
        return new Vec3(Math.cos(a)*r,y,Math.sin(a)*r);
    }
    private static int vary(int rgb,int range){
        int d=rng.nextInt(range)-range/2;
        return Math.clamp((rgb>>16&255)+d,0,255)<<16|Math.clamp((rgb>>8&255)+d,0,255)<<8|Math.clamp((rgb&255)+d,0,255);
    }
    /** Lit from above: the top of a cloud is paler than its belly. */
    private static int shade(double up,int base,int range){return grey((int)(base+34*Math.max(0,up)-10*Math.max(0,-up)),range);}
    private static int grey(int base,int range){int v=base+rng.nextInt(range);return v<<16|v<<8|Math.min(255,v+4);}
    private static int mix(int a,int b,float t){
        int r=Math.round(Mth.lerp(t,a>>16&255,b>>16&255)),g=Math.round(Mth.lerp(t,a>>8&255,b>>8&255)),l=Math.round(Mth.lerp(t,a&255,b&255));
        return r<<16|g<<8|l;
    }

    // ---- Camera

    @SubscribeEvent public static void shake(ViewportEvent.ComputeCameraAngles event){
        var mc=Minecraft.getInstance();
        if(shakes.isEmpty()||mc.level==null||mc.isPaused())return;
        double now=mc.level.getGameTime()+event.getPartialTick(),sum=0;
        Vec3 eye=event.getCamera().getPosition();
        for(var s:shakes){
            double t=now-s.due;
            if(t<0||t>26)continue;
            sum+=s.power*.55*Math.exp(-t/6)*Math.exp(-s.at.distanceTo(eye)/46);
        }
        sum=Math.min(2.6,sum)*mc.options.screenEffectScale().get();
        if(sum<.01)return;
        event.setPitch(event.getPitch()+(float)(sum*Math.sin(now*2.9)));
        event.setYaw(event.getYaw()+(float)(sum*.7*Math.sin(now*3.7+1)));
        event.setRoll(event.getRoll()+(float)(sum*.8*Math.sin(now*2.3+2)));
    }

    // ---- Rendering

    private static float daylight(ClientLevel level,float t){return Mth.clamp(level.getSkyDarken(t)*1.18f-.15f,.10f,1);}

    /** Height of the clouds of the game, NaN without any. */
    private static float clouds(Minecraft mc){
        return mc.options.getCloudsType()==net.minecraft.client.CloudStatus.OFF?Float.NaN:mc.level.effects().getCloudHeight();
    }
    /**
     * The clouds of the game fill the depth buffer and would swallow everything drawn after them. What lies behind the
     * layer, or is seen from inside it, therefore comes first, all the rest after the clouds.
     */
    private static boolean veiled(float layer,double eye,double y){
        return !Float.isNaN(layer)&&(eye>layer-1&&eye<layer+5||eye<layer!=y<layer);
    }
    static void render(RenderLevelStageEvent event,boolean early){
        var mc=Minecraft.getInstance();
        if(mc.level==null||world.get()!=mc.level)return;
        if(!early){
            FlashLight.render(event,daylight(mc.level,event.getPartialTick().getGameTimeDeltaPartialTick(false)));
            streaks(event,mc);
        }
        if(puffs.isEmpty())return;
        float t=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now=mc.level.getGameTime()+t;
        var camera=event.getCamera();
        Vec3 eye=camera.getPosition();
        var matrix=event.getPoseStack().last().pose();
        Vec3 right=new Vec3(camera.getLeftVector()).reverse(),up=new Vec3(camera.getUpVector());
        float day=daylight(mc.level,t);
        float fogStart=RenderSystem.getShaderFogStart(),fogEnd=RenderSystem.getShaderFogEnd();
        if(!(fogEnd>fogStart+1)){fogStart=400;fogEnd=640;}

        float layer=clouds(mc);
        var list=puffs.toArray(new Puff[0]);
        var order=new long[list.length];
        int n=0;
        for(int i=0;i<list.length;i++){
            var p=list[i];
            double age=p.age(now);
            if(age<0||age>=p.life)continue;
            double s=p.spread(age);
            double w=wind(p,age),dx=p.x+p.vx*s+w*WIND_X-eye.x,dy=p.y+p.vy*s+lift(p,age)-eye.y,dz=p.z+p.vz*s+w*WIND_Z-eye.z;
            float d=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
            if(d>fogEnd||veiled(layer,eye.y,eye.y+dy)!=early)continue;
            // Descending distance, so that near smoke covers far smoke.
            order[n++]=(long)(0x7f800000-Float.floatToRawIntBits(d))<<32|i;
        }
        if(n==0)return;
        Arrays.sort(order,0,n);
        var soft=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        var lights=new int[n];
        int lit=0;
        for(int k=0;k<n;k++){
            int i=(int)order[k];
            if(list[i].tint==TINT_LIGHT){lights[lit++]=i;continue;}
            quad(soft,matrix,list[i],now,eye,right,up,day,fogStart,fogEnd);
        }
        draw(soft,false);
        if(lit>0){
            var glow=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            for(int k=0;k<lit;k++)quad(glow,matrix,list[lights[k]],now,eye,right,up,day,fogStart,fogEnd);
            draw(glow,true);
        }
    }
    private static void streaks(RenderLevelStageEvent event,Minecraft mc){
        if(sparks.isEmpty())return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 eye=event.getCamera().getPosition();
        var out=PlumeBatch.begin();
        var m=event.getPoseStack().last().pose();
        for(var s:sparks){
            double t=now-s.born;
            if(t<0||t>=s.life)continue;
            double fade=1-t/s.life,reach=-Math.expm1(-.07*t)/.07;
            Vec3 tip=s.origin.subtract(eye).add(s.motion.scale(reach)).add(0,-.019*t*t,0);
            Vec3 tail=tip.subtract(s.motion.scale(Math.exp(-.07*t)).add(0,-.038*t,0).scale(Math.min(t,.9)));
            double width=Math.max(s.width,tip.length()*.0011);
            Vec3 side=tip.cross(tail);
            if(side.lengthSqr()<1e-9)continue;
            side=side.normalize().scale(width*(.35+.65*fade));
            MotorPlume.ribbon(out,m,tail,tip,side,side.scale(3),((int)(80*fade)<<24)|0xff6a14);
            MotorPlume.ribbon(out,m,tail,tip,side.scale(.2),side,((int)(255*Math.min(1,fade*1.6))<<24)|0xffe9ad);
        }
        PlumeBatch.end(out);
    }
    private static final double WIND_X=.052,WIND_Z=.026;
    /** Tall smoke leans with a light breeze, the longer it hangs the further it goes. */
    private static double wind(Puff p,double age){return p.wind<=0?0:p.wind*age*Math.min(1,age/70);}
    private static double lift(Puff p,double age){return p.lift*age*Math.min(1,age/14);}
    private static void quad(BufferBuilder out,Matrix4f m,Puff p,double now,Vec3 eye,Vec3 right,Vec3 up,float day,float fogStart,float fogEnd){
        double age=p.age(now),s=p.spread(age);
        float f=(float)(age/p.life);
        double g=wind(p,age),x=p.x+p.vx*s+g*WIND_X-eye.x,y=p.y+p.vy*s+lift(p,age)-eye.y,z=p.z+p.vz*s+g*WIND_Z-eye.z;
        double d=Math.sqrt(x*x+y*y+z*z);
        float size=p.size+p.grow*(float)(1-Math.pow(1-f,p.tint==TINT_SMOKE?2.4:1.7));
        size*=(float)Math.min(1,.6+.4*age/Math.max(.01,p.rise));
        float fade=(float)Math.min(1,age/Math.max(.01,p.rise))*switch(p.tint){
            case TINT_SMOKE -> (float)Math.pow(1-f,1.15);
            case TINT_FIRE,TINT_COLOR -> f<.62f?1:1-(f-.62f)/.38f;
            default -> (1-f)*(1-f);
        };
        // Do not fill the screen when the camera flies through a cloud.
        fade*=(float)Math.clamp((d-size*.35)/(size*.9+.6),0,1);
        fade*=1-Mth.clamp((float)(d-fogStart)/(fogEnd-fogStart),0,1);
        // Sixteen steps of opacity and flat tones keep the look of the game.
        int alpha=Math.min(255,Math.round(16*Mth.clamp(p.alpha*fade,0,1))*16);
        if(alpha<2)return;
        int rgb=p.rgb;
        if(p.tint==TINT_SMOKE){
            float light=Mth.clamp(Math.max(p.block*.9f,p.sky*day),.09f,1);
            if(p.late>=0)rgb=mix(rgb,p.late,Mth.clamp(f*1.7f,0,1));
            rgb=scale(rgb,light);
            if(p.ember>0&&age<p.cool){float k=p.ember*(float)Math.pow(1-age/p.cool,1.5);rgb=mix(rgb,k>.55f?0xffc060:0xff7426,Math.min(.92f,k));}
        }else if(p.tint==TINT_LIGHT&&p.cell==GLOW){
            // A halo that dominates the night only tints the air at noon.
            alpha=Math.round(alpha*(1-.62f*day*p.sky));
        }else if(p.tint==TINT_FIRE)rgb=heat(f);
        // A flame changes into its cracked, sooty picture while it cools.
        int cell=p.tint==TINT_FIRE&&f>.42f&&p.cell<OLD?p.cell+OLD-FIRE:p.cell;
        if(p.tint!=TINT_LIGHT)rgb=(Math.min(255,(rgb>>16&255)+6)/12*12)<<16|(Math.min(255,(rgb>>8&255)+6)/12*12)<<8|Math.min(255,(rgb&255)+6)/12*12;
        double cos=Math.cos(p.roll+p.spin*age)*size,sin=Math.sin(p.roll+p.spin*age)*size;
        double ax,ay,az,bx,by,bz;
        if(p.flat){ax=size;ay=0;az=0;bx=0;by=0;bz=size;}
        else if(p.stretch>1){
            // Streak along the path, turned towards the camera.
            double cx=p.ay*z-p.az*y,cy=p.az*x-p.ax*z,cz=p.ax*y-p.ay*x,c=Math.sqrt(cx*cx+cy*cy+cz*cz);
            if(c<d*.18){ax=right.x*size;ay=right.y*size;az=right.z*size;bx=up.x*size;by=up.y*size;bz=up.z*size;}
            else{
                double l=size*(p.stretch-(p.stretch-1)*f);
                ax=p.ax*l;ay=p.ay*l;az=p.az*l;bx=cx/c*size;by=cy/c*size;bz=cz/c*size;
            }
        }
        else{
            ax=right.x*cos+up.x*sin;ay=right.y*cos+up.y*sin;az=right.z*cos+up.z*sin;
            bx=up.x*cos-right.x*sin;by=up.y*cos-right.y*sin;bz=up.z*cos-right.z*sin;
        }
        float u=(cell%COLUMNS)/(float)COLUMNS,v=(cell/COLUMNS)/(float)ROWS,w=1f/COLUMNS,h=1f/ROWS;
        if(p.mirror){u+=w;w=-w;}
        int color=alpha<<24|rgb;
        vertex(out,m,x-ax-bx,y-ay-by,z-az-bz,u,v+h,color);
        vertex(out,m,x+ax-bx,y+ay-by,z+az-bz,u+w,v+h,color);
        vertex(out,m,x+ax+bx,y+ay+by,z+az+bz,u+w,v,color);
        vertex(out,m,x-ax+bx,y-ay+by,z-az+bz,u,v,color);
    }
    private static void vertex(BufferBuilder out,Matrix4f m,double x,double y,double z,float u,float v,int color){
        out.addVertex(m,(float)x,(float)y,(float)z).setUv(u,v).setColor(color);
    }
    private static int scale(int c,float k){
        return Math.round((c>>16&255)*k)<<16|Math.round((c>>8&255)*k)<<8|Math.round((c&255)*Math.min(1,k*1.06f));
    }
    private static final int[] HEAT={0xffffff,0xffffff,0xfff0dc,0xffffff,0xf2dccb,0xb9a093,0x7d6f69};
    static int heat(float f){
        float at=Mth.clamp(f,0,.999f)*(HEAT.length-1);
        int i=(int)at;
        return mix(HEAT[i],HEAT[i+1],at-i);
    }
    private static void draw(BufferBuilder buffer,boolean additive){
        var mesh=buffer.build();
        if(mesh==null)return;
        var shader=RenderSystem.getShader();
        int texture=RenderSystem.getShaderTexture(0);
        try{
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0,ATLAS);
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            if(additive)RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
            else RenderSystem.defaultBlendFunc();
            BufferUploader.drawWithShader(mesh);
        }finally{
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.setShaderTexture(0,texture);
            RenderSystem.setShader(()->shader);
        }
    }
}
