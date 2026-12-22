package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Positional mono sources. Do not retain Jet references in the Atmosphere weak map. */
final class JetAudio {
    static float engines=1,guns=1,radio=1;
    private final JetMix mix=new JetMix();
    private final String turbineId,startId;
    private final float tuning,turbineGain;
    private Emitter turbine,intake,exhaust,burner,fault;
    private boolean spinning;
    private int lastShot=-100,echoUntil;

    JetAudio(int variant){
        turbineId=FlightAlerts.engine(variant,"engine");
        startId=FlightAlerts.engine(variant,"start");
        // The original six-second loops have almost twice the RMS of the newer beds.
        turbineGain=variant<=3||variant==5?.56f:variant==7?.82f:1;
        tuning=switch(variant){
            case 0,1 -> 1.09f;
            case 2,3 -> .81f;
            case 4 -> .96f;
            case 5 -> 1.01f;
            case 6 -> .88f;
            case FlightBlocks.RAFALE -> 1.13f;
            case FlightBlocks.F16C -> 1.19f;
            default -> .92f;
        };
    }

    private static Vec3 listener(){
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    private static void cue(String id,Vec3 pos,float volume,float pitch,int delay){
        if(volume<.004f)return;
        var sound=new SimpleSoundInstance(FlightBlocks.id(id),SoundSource.NEUTRAL,volume,pitch,
            SoundInstance.createUnseededRandom(),false,0,SoundInstance.Attenuation.NONE,pos.x,pos.y,pos.z,false);
        var manager=Minecraft.getInstance().getSoundManager();
        if(delay>0)manager.playDelayed(sound,delay);
        else manager.play(sound);
    }

    private static final class Emitter extends AbstractTickableSoundInstance {
        private float gain,tone;
        private int stale;
        Emitter(String id){
            super(FlightBlocks.AUDIO.get(id).get(),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
            looping=true;
            attenuation=Attenuation.NONE;
            volume=.005f;
        }
        void follow(Vec3 pos,float volume,float pitch){
            x=pos.x;y=pos.y;z=pos.z;
            gain=volume;tone=pitch;stale=0;
        }
        @Override public void tick(){
            if(++stale>3)gain=0;
            volume+=(gain-volume)*.32f;
            pitch+=(tone-pitch)*.19f;
            if(gain<.004f&&volume<.004f)stop();
        }
    }

    private static Emitter loop(Emitter e,String id,Vec3 pos,float volume,float pitch,int tick){
        var manager=Minecraft.getInstance().getSoundManager();
        if(e!=null&&(e.isStopped()||tick%40==0&&!manager.isActive(e)))e=null;
        if(e==null&&volume<.005f)return null;
        boolean start=e==null;
        if(start)e=new Emitter(id);
        e.follow(pos,volume,pitch);
        if(start)manager.play(e);
        return e;
    }

    void tick(Jet jet,boolean crew,double distance,float doppler){
        float power=jet.systems.fuel>0?jet.power:0;
        var transition=mix.transition(power);
        if(spinning&&jet.tickCount-lastShot>=4){
            cue("vulcan_down",muzzle(jet),guns*.52f*JetMix.range(distance,54,130),1,0);
            spinning=false;
        }
        if(distance>90&&!crew)return;
        Vec3 centre=jet.position().add(0,Jet.AXIS,0);
        Vec3 axis=jet.getLookAngle();
        float facing=(float)listener().subtract(centre).normalize().dot(axis);
        mix.update(power,jet.speed(),facing,jet.systems.engines);
        float gain=engines*(crew?Tactical.engineGain(jet):JetMix.range(distance,38,128)*.78f);
        Vec3 nose=centre.add(axis.scale(2)),tail=centre.subtract(axis.scale(5));
        float pitch=crew?1:doppler;
        // Leave the distant pass to FlybySound. Avoid five voices per remote jet.
        if(!crew)gain*=Math.clamp((86f-(float)distance)/24f,0f,1f);
        turbine=loop(turbine,turbineId,centre,gain*mix.turbine*turbineGain,mix.pitch*pitch,jet.tickCount);
        intake=loop(intake,"intake",nose,gain*mix.intake,tuning*mix.pitch*pitch,jet.tickCount);
        exhaust=loop(exhaust,"jet_roar",tail,gain*mix.exhaust,tuning*(.8f+.2f*power)*pitch,jet.tickCount);
        burner=loop(burner,"burner",tail,gain*mix.burner,tuning*pitch,jet.tickCount);
        fault=loop(fault,"engine_fault",tail,gain*mix.fault,mix.pitch*pitch,jet.tickCount);
        switch(transition){
            case START -> cue(startId,centre,.36f*gain,1,0);
            case STOP -> cue("spool_stop",centre,.57f*gain,tuning,0);
            case LIGHT -> cue("burner_on",tail,.81f*gain,tuning,0);
            case CUT -> cue("burner_off",tail,.64f*gain,tuning,0);
            case DECEL -> cue("throttle_down",nose,.53f*gain,tuning,0);
            default -> {}
        }
    }

    private static Vec3 muzzle(Jet jet){
        return jet.position().add(Jet.transform(Cannon.muzzle(jet.variant),jet.rotation(1)));
    }

    void shot(Jet jet){
        Vec3 muzzle=muzzle(jet);
        double d=listener().distanceTo(muzzle);
        boolean crew=Minecraft.getInstance().player!=null&&Minecraft.getInstance().player.getVehicle()==jet;
        float gain=guns*(crew?.80f:JetMix.range(d,56,192));
        if(gain<.005f)return;
        String gun=JetMix.gun(jet.variant);
        float pitch=.97f+.06f*jet.getRandom().nextFloat();
        if(gun.equals("vulcan")&&d<95){
            if(jet.tickCount-lastShot>=4)cue("vulcan_up",muzzle,gain*.52f,1,0);
            spinning=true;
        }
        lastShot=jet.tickCount;
        int delay=crew?0:JetMix.delay(d);
        cue(d>65?gun+"_far":gun,muzzle,gain,pitch,delay);
        if(jet.tickCount>=echoUntil&&d<75){
            echoUntil=jet.tickCount+9;
            echo(jet,muzzle,gun+"_far",gain,pitch,delay);
        }
    }

    static void crash(Jet jet){
        Vec3 pos=jet.position().add(0,1,0);
        double distance=listener().distanceTo(pos);
        float gain=JetMix.range(distance,85,256);
        int delay=JetMix.delay(distance);
        cue(distance>70?"blast_far":"aircraft_crash",pos,gain,1,delay);
        if(distance<100)echo(jet,pos,"blast_far",gain,.88f,delay);
    }

    // One early reflection from the nearest wall or ceiling, never the runway.
    private static void echo(Jet jet,Vec3 pos,String id,float gain,float pitch,int delay){
        Vec3 bounce=null;
        double nearest=49;
        for(var dir:new Vec3[]{new Vec3(48,0,0),new Vec3(-48,0,0),new Vec3(0,0,48),
                new Vec3(0,0,-48),new Vec3(0,32,0)}){
            var hit=jet.level().clip(new ClipContext(pos,pos.add(dir),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,jet));
            double d=pos.distanceTo(hit.getLocation());
            if(hit.getType()==HitResult.Type.BLOCK&&d>1&&d<nearest){
                nearest=d;
                bounce=hit.getLocation();
            }
        }
        if(bounce!=null)cue(id,bounce,gain*.23f,pitch*.9f,delay+1+(int)(nearest/9));
    }
}
