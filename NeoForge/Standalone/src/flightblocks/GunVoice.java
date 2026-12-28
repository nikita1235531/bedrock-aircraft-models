package flightblocks;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Continuous fire of vehicle guns. Close and distant recordings cross-fade, a tail ends the burst. */
final class GunVoice extends AbstractTickableSoundInstance {
    private static final Map<Integer,GunVoice[]> active=new HashMap<>();
    private final Vehicle source;
    private final boolean distant;
    private int quiet;
    private GunVoice(Vehicle source,boolean distant){
        super(FlightBlocks.AUDIO.get(distant?"gsh_far":"gsh").get(),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
        this.source=source;this.distant=distant;
        looping=true;attenuation=Attenuation.NONE;volume=.001f;pitch=.94f;
        x=source.getX();y=source.getY()+3;z=source.getZ();
    }
    static void shot(Vehicle v){
        var pair=active.get(v.getId());
        if(pair==null||pair[0].isStopped()){
            pair=new GunVoice[]{new GunVoice(v,false),new GunVoice(v,true)};
            active.values().removeIf(p->p[0].isStopped());
            active.put(v.getId(),pair);
            for(var p:pair)Minecraft.getInstance().getSoundManager().play(p);
        }
        for(var p:pair)p.quiet=0;
    }
    @Override public boolean canStartSilent(){return true;}
    @Override public void tick(){
        if(source.isRemoved()||++quiet>4){
            if(!distant&&!source.isRemoved()){
                double d=distance();
                if(d<70)Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(FlightBlocks.id("gsh_release"),SoundSource.NEUTRAL,
                    (float)Math.pow(1-d/70,1.2)*.7f,.94f,SoundInstance.createUnseededRandom(),false,0,Attenuation.NONE,x,y,z,false));
            }
            stop();return;
        }
        x=source.getX();y=source.getY()+3;z=source.getZ();
        double d=distance();
        float want=distant?(float)(Math.clamp((d-20)/40,0,1)*Math.pow(Math.max(0,1-d/420),1.5)*.8):(float)(1/(1+Math.pow(d/26,2.2)));
        volume+=(want-volume)*.5f;
    }
    private double distance(){return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(new Vec3(x,y,z));}
}
