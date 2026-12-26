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
    static float engines=1,cabins=1,guns=1,radio=1;
    private final JetMix mix=new JetMix();
    final AirframeAudio bank;
    private final String profile;
    private final float tuning;
    private Emitter turbine,intake,exhaust,burner,fault,reflection;
    private Vec3 wall;
    private int nextProbe;
    private SoundInstance spool;
    private boolean firing;
    private float transmission=1,clear=1;
    float transmission(){return transmission;}
    private void path(Jet jet,boolean crew,double distance){
        if(crew||distance<3||distance>192)clear=1;
        else if((jet.tickCount+jet.getId())%8==0){
            var ray=new ClipContext(listener(),jet.position().add(0,Jet.AXIS,0),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,jet);
            clear=jet.level().clip(ray).getType()==HitResult.Type.BLOCK?.32f:1;
        }
        transmission+=(clear-transmission)*.22f;
    }
    private int lastShot=-100,echoUntil;

    JetAudio(int variant){
        bank=AirframeAudio.supports(variant)?new AirframeAudio():null;
        profile=JetMix.profile(variant);
        tuning=switch(variant){
            case 4 -> .98f;
            case 5 -> 1.02f;
            case 6 -> .94f;
            default -> 1f;
        };
    }

    void stopEngineLoops(){
        var manager=Minecraft.getInstance().getSoundManager();
        if(spool!=null)manager.stop(spool);
        spool=null;
        for(var sound:emitters){
            sound.finish();
            manager.stop(sound);
        }
        emitters.clear();
        turbine=intake=exhaust=burner=fault=reflection=null;
    }

    private void spool(String id,Vec3 pos,float gain){
        var manager=Minecraft.getInstance().getSoundManager();
        if(spool!=null)manager.stop(spool);
        spool=new SimpleSoundInstance(FlightBlocks.id(id),SoundSource.NEUTRAL,gain,1,
            SoundInstance.createUnseededRandom(),false,0,SoundInstance.Attenuation.NONE,pos.x,pos.y,pos.z,false);
        manager.play(spool);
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
        private final String sample;
        Emitter(String id){
            super(AirframeAudio.event(id),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
            sample=id;
            looping=true;
            attenuation=Attenuation.NONE;
            volume=.005f;
        }
        void finish(){gain=volume=0;stop();}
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

    // Keep fading perspective changes reachable until their channel stops.
    private final java.util.List<Emitter> emitters=new java.util.ArrayList<>();
    private Emitter loop(Emitter e,String id,Vec3 pos,float volume,float pitch,int tick){
        var manager=Minecraft.getInstance().getSoundManager();
        if(e!=null&&!id.equals(e.sample)){
            // Let the previous perspective fade out via the stale timer.
            e=null;
        }
        if(e!=null&&(e.isStopped()||tick%40==0&&!manager.isActive(e)))e=null;
        if(e==null&&volume<.005f)return null;
        boolean start=e==null;
        if(start){e=new Emitter(id);emitters.add(e);}
        e.follow(pos,volume,pitch);
        if(start)manager.play(e);
        return e;
    }

    void tick(Jet jet,boolean crew,double distance,float doppler){
        path(jet,crew,distance);
        float power=jet.systems.fuel>0?jet.engineOutput():0;
        emitters.removeIf(Emitter::isStopped);
        var transition=mix.transition(power);
        if(firing&&jet.tickCount-lastShot>=4){
            String gun=JetMix.gun(jet.variant);
            cue(gun+"_release",muzzle(jet),guns*.58f*JetMix.range(distance,54,130),1,0);
            if(gun.equals("vulcan"))cue("vulcan_down",muzzle(jet),guns*.52f*JetMix.range(distance,54,130),1,0);
            firing=false;
        }
        if(bank!=null)bank.update(jet,crew);
        if(distance>90&&!crew){
            if(spool!=null)Minecraft.getInstance().getSoundManager().stop(spool);
            spool=null;
            return;
        }
        boolean cabin=crew&&AirframeAudio.inside()&&!Tactical.follow;
        Vec3 centre=jet.position().add(0,Jet.AXIS,0);
        Vec3 axis=jet.getLookAngle();
        float facing=(float)listener().subtract(centre).normalize().dot(axis);
        mix.update(power,jet.speed(),facing,jet.systems.engines);
        float gain=(cabin?cabins:engines)*(crew?Tactical.engineGain(jet):JetMix.range(distance,38,128)*.78f);
        Vec3 nose=centre.add(axis.scale(2)),tail=centre.subtract(axis.scale(5));
        gain*=transmission;
        float pitch=crew?1:doppler;
        int delay=crew?0:JetMix.delay(distance);
        float beam=1-facing*facing;
        if(!cabin)mix.turbine*=.88f+.42f*beam;

        // Leave the distant pass to FlybySound. Avoid five voices per remote jet.
        if(!crew)gain*=Math.clamp((86f-(float)distance)/24f,0f,1f);
        if(Tactical.quiet)gain=0;
        if(power<=.005f)mix.exhaust=0;
        String auxiliary=bank==null?null:FlightAlerts.engine(jet.variant);
        turbine=loop(turbine,profile+(cabin?"_cab_idle":"_engine"),centre,gain*mix.turbine,tuning*mix.pitch*pitch,jet.tickCount);
        intake=loop(intake,profile+"_intake",nose,cabin?0:gain*mix.intake*transmission,tuning*mix.pitch*pitch,jet.tickCount);
        exhaust=loop(exhaust,profile+(cabin?"_cab_max":"_exhaust"),tail,gain*(mix.exhaust+(cabin?mix.intake*.65f:0)),tuning*(.8f+.2f*power)*pitch,jet.tickCount);
        burner=loop(burner,profile+(cabin?"_cab_hot":"_hot"),tail,gain*mix.burner,tuning*pitch,jet.tickCount);
        // Keep one quieter reflected loop near solid walls. Avoid replaying an ignition sound.
        if(!cabin&&gain>.03f&&distance<65&&power>.15f){
            if(jet.tickCount>=nextProbe){
                wall=nearestWall(jet,tail);
                nextProbe=jet.tickCount+12;
            }
            if(wall!=null&&wall.distanceToSqr(tail)<48*48){
                float reflected=gain*mix.exhaust*.34f*JetMix.range(wall.distanceTo(listener()),34,96);
                reflection=loop(reflection,profile+"_exhaust",wall,reflected,tuning*pitch*.89f,jet.tickCount);
            }
        }
        fault=loop(fault,auxiliary==null?"engine_fault":auxiliary+"_fault",tail,gain*mix.fault,mix.pitch*pitch,jet.tickCount);
        switch(transition){
            case START -> spool(profile+(cabin?"_cab_start":"_start"),centre,.48f*gain);
            case STOP -> spool(profile+(cabin?"_cab_stop":"_stop"),centre,.57f*gain);
            case LIGHT -> {
                cue(profile+"_light",tail,.81f*gain,tuning,delay);
                if(!cabin&&distance<65&&gain>.03f)echo(jet,tail,profile+"_light",gain,tuning,delay);
            }
            case CUT -> cue(auxiliary==null?"burner_off":auxiliary+"_burn_off",tail,.64f*gain,tuning,delay);
            case DECEL -> cue(auxiliary==null?"throttle_down":auxiliary+"_decel",nose,.53f*gain,tuning,delay);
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
        }
        boolean first=jet.tickCount-lastShot>=4;
        firing=d<95;
        lastShot=jet.tickCount;
        int delay=crew?0:JetMix.delay(d);
        boolean cabin=crew&&AirframeAudio.inside()&&!Tactical.follow;
        if(cabin)cue(gun.equals("vulcan")?"vulcan_cabin":"gun_cabin",muzzle,gain*.58f,pitch,0);
        cue(d>65?gun+"_far":first?gun+"_attack":gun,muzzle,cabin?gain*.62f:gain,pitch,delay);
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
        if(AirframeAudio.supports(jet.variant)){
            cue(FlightAlerts.engine(jet.variant,"crash"),pos,gain,distance>70?.79f:1f,delay);
            return;
        }
        cue(distance>70?"blast_far":"aircraft_crash",pos,gain,1,delay);
        if(distance<100)echo(jet,pos,"blast_far",gain,.88f,delay);
    }

    // One early reflection from the nearest wall or ceiling, never the runway.
    private static void echo(Jet jet,Vec3 pos,String id,float gain,float pitch,int delay){
        Vec3 bounce=nearestWall(jet,pos);
        if(bounce!=null)cue(id,bounce,gain*.23f,pitch*.9f,delay+1+(int)(bounce.distanceTo(pos)/9));
    }
    private static Vec3 nearestWall(Jet jet,Vec3 pos){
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
        return bounce;
    }
}
