package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

final class FleetSound extends AbstractTickableSoundInstance {
    private final Entity source;
    private static final java.util.Map<Entity,FleetSound> playing=new java.util.IdentityHashMap<>();

    private FleetSound(Entity e){
        super(FlightBlocks.AUDIO.get(e instanceof Drone?"drone_motor":
            ((Vehicle)e).rotor()?"rotor_motor":"track_motor").get(),SoundSource.NEUTRAL,RandomSource.create());
        source=e;
        looping=true;
        volume=.01f;
        x=e.getX();y=e.getY();z=e.getZ();
    }
    static void clear(){
        playing.values().forEach(FleetSound::stop);
        playing.clear();
    }
    static void update(Minecraft mc){
        var audio=mc.getSoundManager();
        playing.entrySet().removeIf(pair->{
            var e=pair.getKey();
            if(mc.player!=null&&mc.level==e.level()&&e.isAlive()&&e.distanceToSqr(mc.player)<576
                &&audio.isActive(pair.getValue()))return false;
            audio.stop(pair.getValue());
            return true;
        });
        if(mc.level==null||mc.player==null||mc.player.tickCount%5!=0)return;
        for(var e:mc.level.entitiesForRendering()){
            if(!(e instanceof Drone||e instanceof Vehicle)||!e.isAlive()||playing.containsKey(e)
                ||e.distanceToSqr(mc.player)>225||(!e.isVehicle()&&e.getDeltaMovement().lengthSqr()<.001))continue;
            var loop=new FleetSound(e);
            playing.put(e,loop);
            audio.play(loop);
        }
    }
    @Override public void tick(){
        if(source.isRemoved()){stop();return;}
        x=source.getX();y=source.getY();z=source.getZ();
        float speed=(float)Math.min(1,source.getDeltaMovement().length()*1.7);
        pitch+=(.86f+.4f*speed-pitch)*.1f;
        volume+=((source.isVehicle()?.18f:0)+.34f*speed-volume)*.13f;
        if(volume<.001f)stop();
    }
}