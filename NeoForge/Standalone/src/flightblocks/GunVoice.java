package flightblocks;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Continuous fire of a gun. A close and a distant recording cross-fade with the range, the crew hears it through the
 * airframe, a tail ends the burst. Far away the sound starts and ends late, as sound does.
 */
final class GunVoice extends AbstractTickableSoundInstance {
    private enum Place { NEAR, FAR, CABIN }
    /** One gun: when the burst began and when the last shell left. */
    private static final class Burst { long begin,last; GunVoice[] voices; }
    private static final Map<Integer,Burst> active=new HashMap<>();
    private final Entity source;
    private final Place place;
    private final String gun;
    private final Burst burst;
    private final boolean crew;
    private boolean ended;

    private GunVoice(Entity source,String gun,Place place,Burst burst,boolean crew){
        super(SoundEvent.createVariableRangeEvent(FlightBlocks.id("gun_"+gun+"_"+place.name().toLowerCase(java.util.Locale.ROOT))),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
        this.source=source;this.place=place;this.gun=gun;this.burst=burst;this.crew=crew;
        looping=true;attenuation=Attenuation.NONE;volume=.001f;pitch=.985f+.03f*source.getRandom().nextFloat();
        move();
    }
    static void shot(Entity source,String gun){
        var mc=Minecraft.getInstance();
        long now=source.level().getGameTime();
        var burst=active.get(source.getId());
        if(burst==null||burst.voices[0].isStopped()||now-burst.last>8){
            active.values().removeIf(b->b.voices[0].isStopped());
            burst=new Burst();burst.begin=now;
            boolean crew=mc.player!=null&&mc.player.getVehicle()==source;
            burst.voices=new GunVoice[]{new GunVoice(source,gun,Place.NEAR,burst,crew),new GunVoice(source,gun,Place.FAR,burst,crew),new GunVoice(source,gun,Place.CABIN,burst,crew)};
            active.put(source.getId(),burst);
            for(var v:burst.voices)if(v.place!=Place.CABIN||crew)mc.getSoundManager().play(v);
        }
        burst.last=now;
    }
    private void move(){x=source.getX();y=source.getY()+2.5;z=source.getZ();}
    private double distance(){return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(new Vec3(x,y,z));}
    @Override public boolean canStartSilent(){return true;}
    @Override public void tick(){
        if(!source.isRemoved())move();
        double d=distance();
        long heard=source.level().getGameTime()-(crew?0:JetMix.delay(d));
        if(heard>burst.last+2){
            if(!ended&&place==Place.NEAR&&!source.isRemoved())tail(d);
            ended=true;
            volume*=.35f;
            if(volume<.01f||heard>burst.last+8)stop();
            return;
        }
        boolean inside=crew&&AirframeAudio.inside();
        float want=heard<burst.begin?0:switch(place){
            case NEAR -> inside?.30f:crew?.75f:(float)(1/(1+Math.pow(d/34,2.1)));
            case FAR -> crew?0:(float)(Math.clamp((d-26)/60,0,1)*Math.pow(Math.max(0,1-d/520),1.5)*.85);
            case CABIN -> inside?.85f:.12f;
        };
        // The first shell is as loud as the rest.
        volume+=(want-volume)*(want>volume?.8f:.4f);
    }
    private void tail(double d){
        float loud=crew?AirframeAudio.inside()?.34f:.8f:(float)Math.pow(Math.max(0,1-d/260),1.3);
        if(loud<.01f)return;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(FlightBlocks.id("gun_"+gun+"_tail"),SoundSource.NEUTRAL,loud,pitch,
            SoundInstance.createUnseededRandom(),false,0,Attenuation.NONE,x,y,z,false));
    }
}
