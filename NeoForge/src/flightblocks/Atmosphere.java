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
    private static final WeakHashMap<FlightPlane, Atmosphere> states = new WeakHashMap<>();
    private final EngineLights lights;
    private final CrashEffects effects=new CrashEffects();

    static CrashEffects effects(FlightPlane p){
        return states.computeIfAbsent(p,Atmosphere::new).effects;
    }

    @SubscribeEvent public static void onLeave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event){
        if(event.getEntity() instanceof FlightPlane p && p.level().isClientSide){
            Atmosphere a=states.remove(p);
            if(a!=null && (p.isWreck() || p.getHealth()<=0))a.effects.tick(p);
        }
    }

    static EngineLights lights(FlightPlane p) {
        return states.computeIfAbsent(p,Atmosphere::new).lights;
    }

    private final FlybyMix mix=new FlybyMix();
    private FlybySound flyby;
    private Vec3 lastPosition, lastListener;

    private void updateFlyby(FlightPlane p,Minecraft mc){
        Vec3 pos=p.position(), listener=mc.gameRenderer.getMainCamera().getPosition();
        Vec3 velocity=lastPosition==null?Vec3.ZERO:pos.subtract(lastPosition);
        Vec3 listenerVelocity=lastListener==null?Vec3.ZERO:listener.subtract(lastListener);
        lastPosition=pos;
        lastListener=listener;
        Vec3 delta=listener.subtract(pos);
        double distance=delta.length();
        boolean own=mc.player==null || mc.player.getRootVehicle()==p;
        if(own || velocity.lengthSqr()>1024 || listenerVelocity.lengthSqr()>1024){
            if(flyby!=null)mc.getSoundManager().stop(flyby);
            flyby=null;
            mix.volume=0;
            mix.pitch=1;
            return;
        }
        double closing=velocity.subtract(listenerVelocity).dot(delta)/Math.max(1,distance);
        mix.update(distance,velocity.length(),closing,!p.onGround() && !p.isInWater());
        if(mix.volume<.004f){
            if(flyby!=null)mc.getSoundManager().stop(flyby);
            flyby=null;
            return;
        }
        var manager=mc.getSoundManager();
        if(flyby==null || flyby.isStopped() || (p.tickCount%20==0 && !manager.isActive(flyby))){
            String id=p.isMig()?"mig_29":p.getType()==FlightBlocks.FLANKER.get()?"su_33":"su_24m";
            flyby=new FlybySound(id);
            flyby.follow(pos,mix);
            manager.play(flyby);
        }else flyby.follow(pos,mix);
    }

    private boolean ground, gearDown;
    private double vertical;
    private int airTicks, cooldown;

    private Atmosphere(FlightPlane p) {
        lights=new EngineLights(p.getPower()>.2f);
        ground = p.onGround();
        gearDown = p.getSynchedGearRot() < .5f;
    }

    @SubscribeEvent public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof FlightPlane p) || !p.level().isClientSide) return;
        Atmosphere a=states.computeIfAbsent(p,Atmosphere::new);
        a.effects.tick(p);
        if(!p.isWreck() && !p.isRemoved())a.step(p);
    }

    private void step(FlightPlane p) {
        // Remote clients may only have synchronised throttle, without the local start flag.
        boolean running = p.getEnergy() > 0 && (p.getEngineStart() || p.getPower() >= .0004f);
        lights.tick(p.isVehicle(), running);
        lights.tickHeat(p.getPower(), running, p.getMainEngineDamaged(), p.getSubEngineDamaged());
        var mc = Minecraft.getInstance();
        updateFlyby(p,mc);
        var motion = p.getDeltaMovement();
        double speed = motion.length();
        boolean down = p.getSynchedGearRot() < (gearDown ? .58f : .42f);
        if (cooldown > 0) cooldown--;
        boolean landing = p.onGround() && !ground && airTicks >= 6 && cooldown == 0 && down
                && (vertical < -.06 || speed > .35);
        if (landing && mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position()) < 128*128) {
            cooldown = 24;
            touchdown(p);
        }
        ground = p.onGround();
        airTicks = ground ? 0 : airTicks+1;
        vertical = motion.y;
        gearDown = down;
    }

    private static void touchdown(FlightPlane p) {
        var matrix = p.getVehicleTransform(1);
        boolean mig = p.isMig();
        boolean fencer = p.isSu24();
        for (int side : new int[]{-1,1}) {
            var wheel = p.transformPosition(matrix, side*(mig?1.55:fencer?1.77:2.05), .1, mig?-.85:fencer?-2.28:-1.8);
            for (int i=0; i<9; i++) {
                var r = p.getRandom();
                p.level().addParticle(i<6 ? ParticleTypes.SMOKE : ParticleTypes.POOF,
                        wheel.x,wheel.y,wheel.z, r.nextGaussian()*.06,.025+r.nextDouble()*.055,r.nextGaussian()*.06);
            }
        }
    }
}
