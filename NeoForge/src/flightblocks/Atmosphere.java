package flightblocks;

import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT)
public final class Atmosphere {
    private static final WeakHashMap<FlightPlane, Atmosphere> states = new WeakHashMap<>();
    private boolean ground, parked, gearDown;
    private double vertical;
    private int airTicks, cooldown;
    private Wind wind;

    private Atmosphere(FlightPlane p) {
        ground = p.onGround();
        parked = parked(p);
        gearDown = p.getSynchedGearRot() < .5f;
    }

    private static boolean parked(FlightPlane p) {
        return p.onGround() && !p.isVehicle() && p.getDeltaMovement().length() < .035;
    }

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks", name));
    }

    private static boolean aboard(FlightPlane p) {
        var mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getVehicle() == p && !FlightMap.active();
    }

    static float engineGain(FlightPlane p) {
        if (!aboard(p)) return 1f;
        float gain = Minecraft.getInstance().options.getCameraType().isFirstPerson() ? .46f : 1f;
        return VoiceOverlay.speaking(p) ? gain * .35f : gain;
    }

    private static final class Wind extends AbstractTickableSoundInstance {
        private final java.lang.ref.WeakReference<FlightPlane> owner;
        Wind(FlightPlane p) {
            super(sound("airflow"), SoundSource.AMBIENT, RandomSource.create());
            owner = new java.lang.ref.WeakReference<>(p);
            relative = true;
            attenuation = Attenuation.NONE;
            looping = true;
            volume = .01f;
        }
        @Override public void tick() {
            FlightPlane p = owner.get();
            if (p == null || p.isRemoved() || p.isWreck() || !aboard(p)) {
                stop();
                return;
            }
            float speed = FlightMotion.ease((float)(p.getDeltaMovement().length()-.12)/2.6f);
            float gain = Minecraft.getInstance().options.getCameraType().isFirstPerson() ? .22f : .45f;
            volume += (speed * gain * (VoiceOverlay.speaking(p) ? .22f : 1f) - volume) * .18f;
            pitch = .72f + speed * .58f;
            if (speed == 0 && volume < .003f) stop();
        }
    }

    @SubscribeEvent public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof FlightPlane p) || !p.level().isClientSide) return;
        if (p.isWreck() || p.isRemoved()) {
            states.remove(p);
            return;
        }
        states.computeIfAbsent(p, Atmosphere::new).step(p);
    }

    private static void play(FlightPlane p, String name, float gain) {
        float pitch = p.getType() == FlightBlocks.MIG.get() ? 1.07f :
                p.getType() == FlightBlocks.FENCER.get() ? .93f : 1f;
        p.level().playLocalSound(p.getX(), p.getY()+1, p.getZ(), sound(name),
                SoundSource.AMBIENT, gain, pitch, false);
    }

    private void step(FlightPlane p) {
        var mc = Minecraft.getInstance();
        var motion = p.getDeltaMovement();
        double speed = motion.length();
        if (aboard(p) && speed > .26 && (wind == null || wind.isStopped() ||
                (p.tickCount % 20 == 0 && !mc.getSoundManager().isActive(wind)))) {
            wind = new Wind(p);
            mc.getSoundManager().play(wind);
        }
        boolean down = p.getSynchedGearRot() < (gearDown ? .58f : .42f);
        boolean idle = parked(p);
        if (cooldown > 0) cooldown--;
        boolean landing = p.onGround() && !ground && airTicks >= 6 && cooldown == 0 && down
                && (vertical < -.06 || speed > .35);
        if (mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position()) < 128*128) {
            if (idle != parked) play(p, idle ? "hood_open" : "hood_close", .54f);
            if (down != gearDown) play(p, "gear_travel", .67f);
            if (landing) {
                play(p, "touchdown", .82f);
                cooldown = 24;
                touchdown(p);
            }
            if (!p.onGround() && !p.folded() && speed > 1.65) vapor(p, speed);
        }
        ground = p.onGround();
        airTicks = ground ? 0 : airTicks+1;
        vertical = motion.y;
        gearDown = down;
        parked = idle;
    }

    private static void touchdown(FlightPlane p) {
        var matrix = p.getVehicleTransform(1);
        boolean mig = p.getType() == FlightBlocks.MIG.get();
        boolean fencer = p.getType() == FlightBlocks.FENCER.get();
        for (int side : new int[]{-1,1}) {
            var wheel = p.transformPosition(matrix, side*(mig?1.55:fencer?1.77:2.05), .1, mig?-.85:fencer?-2.28:-1.8);
            for (int i=0; i<9; i++) {
                var r = p.getRandom();
                p.level().addParticle(i<6 ? ParticleTypes.SMOKE : ParticleTypes.POOF,
                        wheel.x,wheel.y,wheel.z, r.nextGaussian()*.06,.025+r.nextDouble()*.055,r.nextGaussian()*.06);
            }
        }
    }

    private static void vapor(FlightPlane p, double speed) {
        boolean mig = p.getType() == FlightBlocks.MIG.get();
        double span = mig ? 5.79 : 7.41, height = mig ? 2.5 : 2.73, aft = mig ? 3.6 : 4.3;
        if (p.getType() == FlightBlocks.FENCER.get()) {
            double a = .49*p.sweep(1);
            span = 2.56 + 6.39*(Math.cos(a)-.46*Math.sin(a));
            aft = 5.95 + 6.39*(Math.sin(a)+.46*(Math.cos(a)-1));
            height = 2.85;
        }
        var matrix = p.getVehicleTransform(1);
        for (int sign=-1; sign<=1; sign+=2) {
            var tip = p.transformPosition(matrix, sign*span,height,-aft);
            p.level().addParticle(ParticleTypes.CLOUD,tip.x,tip.y,tip.z,0,-.01,0);
        }
        if (speed > 2.65 && p.tickCount % 3 == 0) {
            for (int i=0;i<12;i++) {
                double angle = i*Math.PI/6;
                var point = p.transformPosition(matrix,2.4*Math.cos(angle),height+Math.sin(angle),-.6);
                p.level().addParticle(ParticleTypes.POOF,point.x,point.y,point.z,0,0,0);
            }
        }
    }
}
