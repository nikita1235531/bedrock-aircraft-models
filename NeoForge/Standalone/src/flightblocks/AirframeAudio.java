package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Client-only sound bank. All edges come from replicated state, never pilot packets. */
final class AirframeAudio {
    static boolean supports(int variant){
        return FlightAlerts.eastern(variant)||variant==FlightBlocks.F16C||variant==FlightBlocks.F22||variant==FlightBlocks.RAFALE;
    }
    static SoundEvent event(String id){
        var registered=FlightBlocks.AUDIO.get(id);
        return registered!=null?registered.get():SoundEvent.createVariableRangeEvent(FlightBlocks.id(id));
    }
    static boolean cabinMix;
    static boolean inside(){
        return !Tactical.follow&&(cabinMix||Minecraft.getInstance().options.getCameraType().isFirstPerson());
    }
    static void panel(Jet jet,String key,float gain){
        if(!Tactical.quiet&&gain>.001f)
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                event(FlightAlerts.engine(jet.variant,key)),1,gain));
    }

    private float hull=-1;
    private int gear,hood,mode=-1,hitDelay,lastFlash;
    private Moving gearMotor,hoodMotor,spool;
    private boolean aboard;

    void update(Jet jet,boolean crew){
        int nextMode=jet.systems.gunMode?0:jet.systems.selected+1;
        boolean ready=hull>=0&&jet.tickCount>2&&!Tactical.quiet;
        if(hitDelay>0)hitDelay--;
        // Ongoing engine fires drain hull periodically without a new impact.
        boolean impact=!jet.systems.engines.fire()||jet.systems.hitFlash>lastFlash;
        lastFlash=jet.systems.hitFlash;
        if(ready&&impact&&jet.systems.hull<hull&&jet.systems.hull>0&&hitDelay==0){
            play(jet,"hit",.83f);
            hitDelay=5;
        }
        hull=jet.systems.hull;
        if(ready&&crew&&aboard&&FlightAlerts.eastern(jet.variant)&&inside()
                &&jet.oldPower<=.005f&&jet.power>.005f&&jet.systems.fuel>0)
            panel(jet,"ready",.28f*JetAudio.radio);
        boolean click=mode!=nextMode;
        mode=nextMode;
        int g=Float.compare(jet.gear,jet.oldGear),h=Float.compare(jet.hood,jet.oldHood);
        if(ready&&g!=0&&g!=gear){
            gearMotor=replace(gearMotor,jet,g>0?"gear_open":"gear_close",.63f);
            click=true;
        }
        if(ready&&h!=0&&h!=hood)
            hoodMotor=replace(hoodMotor,jet,h>0?"hood_open":"hood_close",.51f);
        if(ready&&((g!=0&&(jet.gear==0||jet.gear==1))||(h!=0&&(jet.hood==0||jet.hood==1))))
            play(jet,"latch",.58f);
        // Packet gaps can leave the actuator stationary for a few frames mid-travel.
        if(g!=0)gear=g;
        if(h!=0)hood=h;
        if(ready&&click&&crew&&aboard&&!Tactical.follow)panel(jet,"switch",inside()?.35f:.22f);
        aboard=crew;
    }

    void transition(Jet jet,JetMix.Cue cue){
        if(Tactical.quiet)return;
        switch(cue){
            case START,STOP -> spool=replace(spool,jet,cue==JetMix.Cue.START?"start":"stop",.61f*JetAudio.engines);
            case LIGHT -> play(jet,"burn_on",.64f*JetAudio.engines);
            case CUT -> play(jet,"burn_off",.48f*JetAudio.engines);
            case DECEL -> play(jet,"decel",.31f*JetAudio.engines);
            default -> {}
        }
    }

    private static Moving replace(Moving old,Jet jet,String name,float volume){
        if(old!=null)old.fade=true;
        return play(jet,name,volume);
    }
    static Moving play(Jet jet,String name,float volume){
        var sound=new Moving(jet,name,volume);
        if(!sound.audible()||Tactical.quiet)return null;
        Minecraft.getInstance().getSoundManager().play(sound);
        return sound;
    }

    // Follow the airframe for the entire sample, including fast passes.
    private static final class Moving extends AbstractTickableSoundInstance {
        private final java.lang.ref.WeakReference<Jet> owner;
        private final float gain;
        private boolean fade;
        Moving(Jet jet,String name,float gain){
            super(event(FlightAlerts.engine(jet.variant,name)),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
            owner=new java.lang.ref.WeakReference<>(jet);
            this.gain=gain;
            attenuation=Attenuation.NONE;
            volume=follow(jet);
        }
        boolean audible(){return volume>=.004f;}
        private float follow(Jet jet){
            var mc=Minecraft.getInstance();
            x=jet.getX();y=jet.getY()+Jet.AXIS;z=jet.getZ();
            if(mc.player!=null&&mc.player.getRootVehicle()==jet)
                return gain*(inside()?.64f:Tactical.follow?.08f:1);
            return gain*JetMix.range(mc.gameRenderer.getMainCamera().getPosition().distanceTo(jet.position()),30,96);
        }
        @Override public void tick(){
            Jet jet=owner.get();
            if(jet==null||jet.isRemoved()||jet.level()!=Minecraft.getInstance().level){stop();return;}
            volume+=((fade||Tactical.quiet?0:follow(jet))-volume)*.46f;
            if(volume<.003f)stop();
        }
    }
}
