package flightblocks;

import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Station sounds are anchored to world positions even outside entity tracking range. */
final class StationSound extends AbstractTickableSoundInstance {
    private static final HashMap<Integer,StationSound> active=new HashMap<>();
    private final Object level;
    private final Vec3 at;
    private int lease=26;
    private float envelope;

    private StationSound(Fleet.Signal msg){
        super(FlightBlocks.AUDIO.get(msg.cue()==FleetAudio.RUN?"fleet_radar_run":msg.cue()==FleetAudio.EJECT?"fleet_eject":"fleet_launch").get(),
            SoundSource.NEUTRAL,RandomSource.create());
        level=Minecraft.getInstance().level;
        at=msg.pos();
        x=at.x;y=at.y;z=at.z;
        looping=msg.cue()==FleetAudio.RUN;
        pitch=1;
        envelope=looping?.09f:1;
        volume=gain();
    }
    private float gain(){
        double d=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(at);
        return (looping?.58f:.98f)*envelope*FleetAudio.trim(d);
    }
    static void receive(Fleet.Signal msg){
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        if(msg.cue()==FleetAudio.HIT){TargetCamera.hit(msg.id());return;}
        if(msg.cue()==FleetAudio.RUN||msg.cue()==FleetAudio.STOP){
            var old=active.get(msg.id());
            if(old!=null&&!old.isStopped()&&old.level==mc.level&&old.at.distanceToSqr(msg.pos())<.25){
                old.lease=msg.cue()==FleetAudio.RUN?26:0;
                return;
            }
            if(old!=null)old.stop();
            if(msg.cue()==FleetAudio.STOP)return;
        }
        var sound=new StationSound(msg);
        if(sound.volume<=0)return;
        if(sound.looping)active.put(msg.id(),sound);
        mc.getSoundManager().play(sound);
    }
    static void clear(){
        active.values().forEach(StationSound::stop);
        active.clear();
    }
    static void maintain(Minecraft mc){
        active.values().removeIf(s->{
            if(s.level==mc.level&&!s.isStopped()&&mc.getSoundManager().isActive(s))return false;
            s.stop();return true;
        });
    }
    @Override public void tick(){
        if(level!=Minecraft.getInstance().level){stop();return;}
        if(looping){
            envelope=lease>0?Math.min(1,envelope+.085f):Math.max(0,envelope-.15f);
            lease--;
        }
        volume=gain();
        if(volume<=0)stop();
    }
}
