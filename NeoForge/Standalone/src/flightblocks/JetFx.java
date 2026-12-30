package flightblocks;

import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What an aircraft leaves in the air and on the ground: vortices, contrails, engine smoke, dust, spray, tyre smoke and fire.
 * Everything is made of the same pixel clouds as the missiles and the blasts, see {@link MissileFx}.
 */
final class JetFx {
    private static final WeakHashMap<Jet,JetFx> states=new WeakHashMap<>();
    private static final double FAR=420;
    private static final int WATER=0xe6f0f6;

    private Vec3[] ports,tips;
    private int last=-10,puffing;
    private boolean ground=true;
    /** Last known damage, to notice a new wound, and the ticks a torn edge goes on burning. */
    private int[] marks;
    private long wings;
    private int lost;
    private final int[] burning=new int[6];
    private float power;

    static void clear(){states.clear();}
    static void tick(Jet jet,Vec3[] exhausts){
        if(jet.level() instanceof ClientLevel level)states.computeIfAbsent(jet,k->new JetFx()).step(level,jet,exhausts);
    }

    private void step(ClientLevel level,Jet jet,Vec3[] exhausts){
        double distance=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(jet.position());
        boolean joined=jet.tickCount-last>2||distance>FAR;
        last=jet.tickCount;
        var pose=jet.rotation(1);
        Vec3[] now=new Vec3[2],wing=new Vec3[2];
        for(int side=0;side<2;side++){
            if(exhausts[side]!=null)now[side]=jet.position().add(Jet.transform(exhausts[side].add(0,0,.7),pose));
            var layout=WingDamage.layout(jet.variant);
            if(!WingDamage.missing(jet.systems.wings,side))
                wing[side]=jet.position().add(Jet.transform(jet.wingPoint(side,WingDamage.broken(jet.systems.wings,side)?layout.cut-.15:layout.span-.12),pose));
        }
        boolean landed=jet.onGround()&&!ground;
        ground=jet.onGround();
        if(!joined&&!jet.isInWater()){
            var v=jet.flightVelocity();
            double speed=v.length();
            if(landed&&speed>1.1)tyres(level,jet,pose,v);
            for(int side=0;side<2;side++){
                if(ports!=null&&ports[side]!=null&&now[side]!=null)engine(level,jet,side,ports[side],now[side],v,speed,distance);
                if(tips!=null&&tips[side]!=null&&wing[side]!=null)wing(level,jet,side,tips[side],wing[side],speed,distance);
            }
            surface(level,jet,v,speed,distance);
            hull(level,jet,pose,v,speed,distance);
        }
        wounds(level,jet,pose,distance,joined);
        if(!joined)tanks(level,jet,pose,distance);
        power=jet.power;
        ports=now;tips=wing;
    }

    /** Flash and sparks of a fresh hit, fire where something has just been torn off. */
    private void wounds(ClientLevel level,Jet jet,org.joml.Quaternionf pose,double distance,boolean joined){
        var systems=jet.systems;
        int[] now=systems.damage.marks;
        int gone=systems.damage.lost();
        Vec3 v=jet.flightVelocity();
        if(marks!=null&&!joined){
            int fresh=0;
            for(int mark:now){
                boolean known=false;
                for(int old:marks)known|=old==mark;
                if(known||fresh++>5)continue;
                var local=new Vec3(AirframeDamage.coordinate(mark,0),AirframeDamage.coordinate(mark,1),AirframeDamage.coordinate(mark,2));
                Vec3 out=Jet.transform(new Vec3(local.x*.5,Jet.AXIS+(local.y-Jet.AXIS)*.8+.2,0),pose).subtract(0,Jet.AXIS,0);
                MissileFx.strike(level,jet.position().add(Jet.transform(local,pose)),out.normalize(),v,(mark>>>30)*.35f+.5f,distance);
            }
            for(int part=0;part<6;part++){
                boolean torn=part<2?WingDamage.missing(systems.wings,part)&&!WingDamage.missing(wings,part)
                    ||WingDamage.broken(systems.wings,part)&&!WingDamage.broken(wings,part):(gone&~lost&1<<part-2)!=0;
                if(!torn)continue;
                burning[part]=part<2?170:70;
                MissileFx.tear(level,jet.position().add(Jet.transform(stump(jet,part),pose)),v,part<2?1:.65f);
            }
        }
        for(int part=0;part<6;part++)if(burning[part]>0){
            burning[part]--;
            Vec3 at=jet.position().add(Jet.transform(stump(jet,part),pose));
            float left=burning[part]/(part<2?170f:70f);
            if(v.length()>.3)MissileFx.wreck(level,at.subtract(v),at,(part<2?.75f:.5f)*(.5f+.5f*left),.75f*left,distance);
            else if(jet.tickCount%5==0)MissileFx.wreck(level,at,at.add(0,.12,0),.5f*(.5f+.5f*left),.75f*left,distance);
        }
        marks=now.clone();wings=systems.wings;lost=gone;
    }
    /** Fuel mist behind a holed tank, and the flames that creep over the wing or the back. */
    private void tanks(ClientLevel level,Jet jet,org.joml.Quaternionf pose,double distance){
        var blaze=jet.systems.blaze;
        var plan=WingDamage.layout(jet.variant);
        Vec3 v=jet.flightVelocity();
        for(int tank=0;tank<Blaze.TANKS;tank++){
            boolean body=tank==Blaze.BODY;
            if(!body&&WingDamage.missing(jet.systems.wings,tank))continue;
            float fire=blaze.fire[tank]/100,leak=blaze.leak[tank]/100;
            if(fire<=0&&(leak<.04f||jet.systems.fuel<=0))continue;
            double r=plan.root+(plan.mid-plan.root)*.55;
            Vec3 edge=body?new Vec3(.2,Jet.AXIS+.7,2.6):jet.wingPoint(tank,r).add(0,.12,2.4);
            Vec3 at=jet.position().add(Jet.transform(edge,pose));
            if(fire<=0){
                if(v.length()>.5)MissileFx.streak(level,at.subtract(v),at,.13f+.12f*leak,1.3f+leak,20+16*leak,.30f+.35f*leak,0xdfe6ea,0xf0f4f7,-.004f,distance);
                else if(jet.tickCount%6==0)level.addParticle(net.minecraft.core.particles.ParticleTypes.FALLING_WATER,at.x,at.y-.3,at.z,0,0,0);
                continue;
            }
            float size=.35f+.95f*fire;
            Vec3 from=v.length()>.3?at.subtract(v):at.subtract(0,.16,0);
            if(v.length()>.3||jet.tickCount%5==0)MissileFx.wreck(level,from,at,size,.35f+.6f*fire,distance);
            // Flames on the skin move with the aircraft.
            for(int i=0;i<1+Math.round(4*fire);i++){
                double along=random(),out=random();
                Vec3 spot=body?new Vec3((out-.5)*1.1,Jet.AXIS+.65,-1.2+along*3.6)
                    :jet.wingPoint(tank,plan.root+(plan.mid-plan.root)*(out*.35+.65*out*fire+.1)).add(0,.14,along*2.3);
                MissileFx.lick(level,jet.position().add(Jet.transform(spot,pose)),v,.22f+.42f*fire);
            }
        }
    }
    private static double random(){return java.util.concurrent.ThreadLocalRandom.current().nextDouble();}
    /** Where the wing or the tail part was attached. Parts: two wings, two tailplanes, two fins. */
    private static Vec3 stump(Jet jet,int part){
        var plan=WingDamage.layout(jet.variant);
        int side=part%2;
        if(part<2)return jet.wingPoint(side,WingDamage.missing(jet.systems.wings,side)?plan.root+.15:plan.cut).add(0,0,1.1);
        double x=side==0?-1:1;
        boolean raptor=jet.variant==FlightBlocks.F22,small=jet.variant==FlightBlocks.F16C||jet.variant==FlightBlocks.RAFALE,mig=jet.variant<2;
        if(part<4)return new Vec3(x*(small?1.2:mig?1.75:2.1),2,small?5.4:raptor?7:mig?6:7.6);
        boolean single=small||jet.variant==2||jet.variant==3;
        return new Vec3(single?0:x*(raptor?1.6:mig?1.5:1.85),3.1,small?5:mig?4.2:raptor?5:6.4);
    }

    /** Smoke of the engines, a contrail high up, fire when one burns. */
    private void engine(ClientLevel level,Jet jet,int side,Vec3 from,Vec3 to,Vec3 v,double speed,double distance){
        var engines=jet.systems.engines;
        if(engines.burning(side)){
            MissileFx.wreck(level,from,to,1.15f,.8f,distance);
            return;
        }
        if(engines.health(side)<=48){
            MissileFx.streak(level,from,to,.34f,2.6f,46,.62f,0x4c4a4b,0x9a9899,.012f,distance);
            return;
        }
        float burn=Atmosphere.lights(jet).burn(side==1,1),heat=Atmosphere.lights(jet).heat(side==1,1);
        // Spooling up throws a dark puff on the apron.
        if(side==0&&jet.power>power+.012f&&jet.power<.7f&&puffing<12)puffing+=2;
        if(puffing>0){
            if(side==0)puffing--;
            MissileFx.waft(level,to,jet.getLookAngle().scale(-.22-.2*heat),.30f,1.7f,34,.40f,0x55524f,1);
        }
        if(ground)return;
        // The smoky engines of the MiG on dry power. The others burn clean.
        float soot=jet.variant<2?.40f:jet.variant<4?.20f:.07f;
        soot*=EngineLights.ease((jet.power-.45f)/.4f)*(1-burn);
        if(soot>.03f&&speed>.8)MissileFx.streak(level,from,to,.28f,1.8f,jet.variant<4?36:18,soot*1.25f,0x5a5552,0x9b989a,.004f,distance);
        double high=EngineLights.ease((float)(jet.getY()-150)/50);
        if(high>.05&&speed>2.2)
            MissileFx.streak(level,from,to,.42f,3.4f,(float)(70+160*high),(float)(.86*high),0xf6f9fc,0xe3ebf3,0,distance);
    }

    /** White threads off the wing tips while the wing pulls hard, longer and denser in damp air. */
    private void wing(ClientLevel level,Jet jet,int side,Vec3 from,Vec3 to,double speed,double distance){
        long damage=jet.systems.wings;
        if(WingDamage.worst(damage,side)>=50){
            MissileFx.streak(level,from,to,.20f,1.4f,30,.48f,0x5a585a,0xa3a1a3,.006f,distance);
            return;
        }
        if(ground||jet.systems.fold>.02f)return;
        boolean damp=level.isRaining();
        float pull=EngineLights.ease((Math.abs(jet.load)-(damp?1.8f:3f))/3.6f)*EngineLights.ease((float)(speed-1.7)/1.1f);
        if(pull>.04f)MissileFx.streak(level,from,to,.15f+.09f*pull,.75f+.5f*pull,14+26*pull,.45f+.55f*pull,0xffffff,0xeaf1f8,0,distance);
    }

    /** Dust and spray under an aircraft that runs or flies just above the ground. */
    private void surface(ClientLevel level,Jet jet,Vec3 v,double speed,double distance){
        double reach=9;
        if(distance>230||jet.power<.25f&&speed<1.2)return;
        Vec3 belly=jet.position().add(0,1,0);
        var hit=level.clip(new ClipContext(belly,belly.add(0,-reach-1,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,jet));
        if(hit.getType()!=HitResult.Type.BLOCK)return;
        BlockPos pos=hit.getBlockPos();
        var state=level.getBlockState(pos);
        boolean water=!level.getFluidState(pos).isEmpty();
        float near=1-(float)((belly.y-1-hit.getLocation().y)/reach);
        float blast=ground?Math.max(0,jet.power-.55f)*1.5f:0,rush=EngineLights.ease((float)(speed-1.6)/2.4f)*near;
        float force=1.5f*Math.max(water?rush:rush,blast);
        if(force<.06f)return;
        // Hard floors hold little dust.
        boolean loose=water||state.is(net.minecraft.tags.BlockTags.DIRT)||state.is(net.minecraft.tags.BlockTags.SAND)||state.is(net.minecraft.tags.BlockTags.SNOW)
            ||state.getSoundType()==net.minecraft.world.level.block.SoundType.GRAVEL||state.getSoundType()==net.minecraft.world.level.block.SoundType.SNOW;
        if(!loose)force*=.30f;
        int colour=water?WATER:MissileFx.earth(level,pos);
        Vec3 back=jet.getLookAngle().multiply(-1,0,-1);
        back=back.lengthSqr()<.01?new Vec3(0,0,1):back.normalize();
        Vec3 across=new Vec3(-back.z,0,back.x);
        double top=hit.getLocation().y+.15,tail=ground?8:3;
        MissileFx.dust(level,new Vec3(jet.getX(),top,jet.getZ()).add(back.scale(tail)),v,back,across,force,ground,water,colour);
    }

    private void tyres(ClientLevel level,Jet jet,org.joml.Quaternionf pose,Vec3 v){
        double x=jet.variant==FlightBlocks.F16C||jet.variant==FlightBlocks.RAFALE?.9:jet.variant<2?1.5:jet.variant<4?1.1:2.1,z=jet.variant<2?1.7:jet.variant<4?2:3.3;
        for(int side=-1;side<=1;side+=2)
            MissileFx.tyre(level,jet.position().add(Jet.transform(new Vec3(side*x,.12,z),pose)),v);
    }

    /** A shot-up airframe trails smoke long before it falls. */
    private void hull(ClientLevel level,Jet jet,org.joml.Quaternionf pose,Vec3 v,double speed,double distance){
        float hull=jet.systems.hull;
        if(hull>=45||ground&&speed<.5)return;
        Vec3 at=jet.position().add(Jet.transform(new Vec3(.25,Jet.AXIS+.35,2.2),pose));
        Vec3 from=at.subtract(v);
        if(hull<22)MissileFx.wreck(level,from,at,.85f,.35f,distance);
        else MissileFx.streak(level,from,at,.28f,2.1f,40,.30f+.012f*(45-hull),0x6a6769,0xb0aeb0,.010f,distance);
    }
}
