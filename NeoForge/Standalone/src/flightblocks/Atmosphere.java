package flightblocks;

import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT)
public final class Atmosphere {
    private static final WeakHashMap<Jet, Atmosphere> states = new WeakHashMap<>();
    private final EngineLights lights;
    private final JetAudio audio;
    @SubscribeEvent public static void onLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event){
        if(!event.getLevel().isClientSide||!(event.getEntity() instanceof Jet jet))return;
        silence(states.remove(jet));
    }
    private boolean destroyed;
    static void crash(Jet jet){
        Atmosphere state=states.computeIfAbsent(jet,Atmosphere::new);
        state.destroyed=true;
        silence(state);
        JetAudio.crash(jet);
    }
    private static void silence(Atmosphere state){
        if(state==null)return;
        // A replacement may start playing before the usual stale-source fade ends.
        var manager=Minecraft.getInstance().getSoundManager();
        if(state.airflow!=null)manager.stop(state.airflow);
        if(state.flyby!=null)manager.stop(state.flyby);
        state.audio.stopEngineLoops();
    }
    static void cannon(Jet jet){
        states.computeIfAbsent(jet,Atmosphere::new).audio.shot(jet);
    }
    static EngineLights lights(Jet p) {
        return states.computeIfAbsent(p,Atmosphere::new).lights;
    }

    private final FlybyMix mix=new FlybyMix();
    private FlybySound flyby;
    private AirflowSound airflow;
    private final SonicPass sonic = new SonicPass();

    private void updateAirSound(Jet plane, Minecraft mc, Vec3 pos, double distance,
                                double closing, boolean crew) {
        var manager = mc.getSoundManager();
        boolean airborne = !plane.onGround() && !plane.isInWater();
        double speed = plane.flightVelocity().length();
        if (crew && airborne && speed > .65 && !Tactical.follow && distance < 32) {
            if (airflow == null || airflow.isStopped() ||
                    (plane.tickCount % 20 == 0 && !manager.isActive(airflow))) {
                airflow = new AirflowSound(plane.variant);
                manager.play(airflow);
            }
            airflow.update(speed);
        }
        if (!sonic.update(speed, distance, closing, crew, airborne)) return;
        float volume = crew ? .22f : (float)(.92 * Math.pow(1 - distance / 192, 1.4));
        if (volume < .01f) return;
        float pitch = plane.variant<2 ? 1.08f : plane.variant<4 ? .89f : .98f;
        var sound = new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("flightblocks", "sonic_boom"),
                net.minecraft.sounds.SoundSource.NEUTRAL, volume, pitch, plane.getRandom(), false, 0,
                net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,
                crew ? 0 : pos.x, crew ? 0 : pos.y, crew ? 0 : pos.z, crew);
        int delay = crew ? 0 : SonicPass.delay(distance);
        if (delay == 0) manager.play(sound);
        else manager.playDelayed(sound, delay);
    }
    private Vec3 lastPosition, lastListener;

    private void updateFlyby(Jet p,Minecraft mc){
        Vec3 pos=p.position(), listener=mc.gameRenderer.getMainCamera().getPosition();
        Vec3 velocity=lastPosition==null?Vec3.ZERO:pos.subtract(lastPosition);
        Vec3 listenerVelocity=lastListener==null?Vec3.ZERO:listener.subtract(lastListener);
        lastPosition=pos;
        lastListener=listener;
        Vec3 delta=listener.subtract(pos);
        double distance=delta.length();
        boolean own=mc.player==null || mc.player.getRootVehicle()==p;
        double closing = velocity.subtract(listenerVelocity).dot(delta) / Math.max(1, distance);
        boolean jump = velocity.lengthSqr() > 1024 || listenerVelocity.lengthSqr() > 1024;
        if (jump || mc.player == null) sonic.update(0, 0, 0, false, false);
        else if(!Tactical.quiet)updateAirSound(p, mc, pos, distance, closing, own);
        float doppler=own||jump||net.neoforged.fml.ModList.get().isLoaded("doppler")?1:mix.pitch;
        if(mc.player!=null)audio.tick(p,own,distance,doppler);
        if(own || jump || Tactical.quiet || JetAudio.engines==0){
            if(flyby!=null)mc.getSoundManager().stop(flyby);
            flyby=null;
            mix.volume=0;
            mix.pitch=1;
            return;
        }
        mix.update(distance,velocity.length(),closing,!p.onGround() && !p.isInWater());
        if(mix.volume<.004f){
            if(flyby!=null)mc.getSoundManager().stop(flyby);
            flyby=null;
            return;
        }
        var manager=mc.getSoundManager();
        if(flyby==null || flyby.isStopped() || (p.tickCount%20==0 && !manager.isActive(flyby))){
            String id=FlightAlerts.engine(p.variant);
            flyby=new FlybySound(id);
            flyby.follow(pos,mix,audio.transmission());
            manager.play(flyby);
        }else flyby.follow(pos,mix,audio.transmission());
    }

    private boolean ground, gearDown;
    private double vertical;
    private int airTicks, cooldown;

    private Atmosphere(Jet p) {
        lights=new EngineLights(p.power>.2f);
        audio=new JetAudio(p.variant);
        ground = p.onGround();
        gearDown = (1-p.gear) < .5f;
    }

    @SubscribeEvent public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Jet p) || !p.level().isClientSide) return;
        Atmosphere a=states.computeIfAbsent(p,Atmosphere::new);
        if(!p.isRemoved()&&!a.destroyed)a.step(p);
    }

    private static void actuator(Jet p,String key,float gain){
        p.level().playLocalSound(p.getX(),p.getY()+Jet.AXIS,p.getZ(),FlightBlocks.AUDIO.get(key).get(),
            net.minecraft.sounds.SoundSource.NEUTRAL,gain,1f,false);
    }
    private void step(Jet p) {
        if(p.tickCount>2&&!Tactical.quiet){
            if(audio.bank==null&&p.oldGear!=p.gear){
                if(p.oldGear==0||p.oldGear==1)actuator(p,"gear_servo",.52f);
                if(p.gear==0||p.gear==1)actuator(p,"gear_latch",.6f);
            }
            float brake=p.playback.brake(0);
            if((brake==0||brake==1)&&p.playback.brake(1)!=brake&&Airbrake.degrees(p.variant,"",1)!=0)
                actuator(p,"brake_servo",.33f);
        }
        boolean running=p.engineOutput()>.001f && p.systems.fuel>0;
        lights.tick(p.isVehicle(),running);
        lights.tickHeat(p.engineOutput(),running,p.systems.engines.offline(0),p.systems.engines.offline(1));
        damageTrail(p);
        wake(p);
        var mc=Minecraft.getInstance();
        updateFlyby(p,mc);
        var motion=p.flightVelocity();
        double speed = motion.length();
        boolean down = (1-p.gear) < (gearDown ? .58f : .42f);
        if (cooldown > 0) cooldown--;
        boolean landing = p.onGround() && !ground && airTicks >= 6 && cooldown == 0 && down
                && (vertical < -.06 || speed > .35);
        oldCompression=compression;
        compression=landing?(float)Math.min(.125,Math.abs(vertical)*.32):compression*.77f;
        if(!p.onGround()||p.gear<.999f)compression=0;
        if (landing && mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position()) < 128*128) {
            cooldown = 24;
            if(audio.bank!=null)AirframeAudio.play(p,"touch",.7f);
            touchdown(p);
        }
        ground = p.onGround();
        airTicks = ground ? 0 : airTicks+1;
        vertical = motion.y;
        gearDown = down;
    }

    // Nozzle origins come from the rendered mesh, including each variant's engine spacing.
    final Vec3[] exhausts=new Vec3[2];
    static void nozzle(Jet jet,int side,float x,float y,float z){
        var a=states.computeIfAbsent(jet,Atmosphere::new);
        if(a.exhausts[side]==null)a.exhausts[side]=new Vec3(x,y,z);
    }
    private float oldMist,mist,oldShock,shock,oldCompression,compression;
    static float shock(Jet jet,float t){
        var a=states.get(jet);
        return a==null?0:a.oldShock+(a.shock-a.oldShock)*t;
    }
    static float compression(Jet jet,float t){
        var a=states.get(jet);
        return a==null?0:a.oldCompression+(a.compression-a.oldCompression)*t;
    }
    static float condensation(Jet jet,float time){
        var state=states.get(jet);
        return state==null?0:state.oldMist+(state.mist-state.oldMist)*time;
    }
    private final Vapor vapor=new Vapor();
    private int startSmoke;
    private void wake(Jet p){
        if(p.oldPower<=.01f&&p.power>.01f&&p.onGround())startSmoke=15;
        if(startSmoke>0&&--startSmoke%3==0){
            for(var port:exhausts)if(port!=null){
                var pos=p.position().add(Jet.transform(port,p.rotation(1)));
                var flow=p.getLookAngle().scale(-.13);
                p.level().addParticle(ParticleTypes.SMOKE,pos.x,pos.y,pos.z,flow.x,.035,flow.z);
            }
        }
        var v=p.flightVelocity();
        double speed=v.length();
        boolean air=!p.onGround()&&!p.isInWater();
        oldMist=mist;
        float target=air?AircraftEffects.mist((float)speed,p.load,p.level().isRaining()):0;
        mist+=(target-mist)*(target>mist?.28f:.16f);
        oldShock=shock;
        shock=vapor.cross(speed,air)?1:air?Math.max(0,shock-.08f):0;
        if(!air||Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position())>180*180)return;
        var pose=p.rotation(1);
        if(p.systems.faults.leak()>0&&p.systems.fuel>0&&p.tickCount%2==0){
            var pt=p.position().add(Jet.transform(new Vec3(0,Jet.AXIS-1,1),pose));
            p.level().addParticle(ParticleTypes.FALLING_WATER,pt.x,pt.y,pt.z,0,-.08,0);
        }
        var layout=WingDamage.layout(p.variant);
        for(int side=0;side<2;side++){
            long damage=p.systems.wings;
            boolean smoke=WingDamage.worst(damage,side)>=50;
            if(WingDamage.missing(damage,side)||p.systems.fold>.05f||!smoke)continue;
            double r=WingDamage.broken(damage,side)?layout.cut-.17:layout.span-.25;
            var pt=p.position().add(Jet.transform(p.wingPoint(side,r),pose));
            p.level().addParticle(ParticleTypes.SMOKE,pt.x,pt.y,pt.z,-v.x*.015,.005,-v.z*.015);
        }
    }
    private void damageTrail(Jet p){
        var engines=p.systems.engines;
        if(!engines.needsService()||Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position())>192*192)return;
        for(int side=0;side<2;side++){
            boolean fire=engines.burning(side);
            if(exhausts[side]==null||!fire&&engines.health(side)>48)continue;
            var nozzle=p.position().add(Jet.transform(exhausts[side],p.rotation(1)));
            var r=p.getRandom();
            var motion=p.flightVelocity();
            int count=fire?6:2;
            for(int i=0;i<count;i++){
                var pt=nozzle.subtract(motion.scale((i+r.nextDouble())/count));
                double dx=r.nextGaussian()*.17,dz=r.nextGaussian()*.17;
                p.level().addParticle(ParticleTypes.LARGE_SMOKE,pt.x+dx,pt.y+.19,pt.z+dz,dx*.14,.08,dz*.14);
                if(fire){
                    p.level().addParticle(ParticleTypes.FLAME,pt.x+dx,pt.y,pt.z+dz,dx*.22,.08,dz*.22);
                    if(i==0)p.level().addParticle(ParticleTypes.LAVA,pt.x,pt.y,pt.z,0,0,0);
                }
            }
        }
    }

    private static void touchdown(Jet p) {
        var matrix = p.rotation(1);
        boolean mig = p.variant<2;
        boolean fencer = (p.variant==2||p.variant==3);
        for (int side : new int[]{-1,1}) {
            var wheel = p.position().add(Jet.transform(new Vec3(side*(mig?1.55:fencer?1.77:2.05),.1,mig?.85:fencer?2.28:1.8),matrix));
            for (int i=0; i<9; i++) {
                var r = p.getRandom();
                p.level().addParticle(i<6 ? ParticleTypes.SMOKE : ParticleTypes.POOF,
                        wheel.x,wheel.y,wheel.z, r.nextGaussian()*.06,.025+r.nextDouble()*.055,r.nextGaussian()*.06);
            }
        }
    }
}
