package flightblocks;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

final class FlybySound extends AbstractTickableSoundInstance {
    private int stale;
    FlybySound(String id){
        super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks",id+"_flyby")),
                SoundSource.NEUTRAL,RandomSource.create());
        looping=true;
        // The envelope handles distance. Keep the world position for directional audio.
        attenuation=Attenuation.NONE;
    }
    void follow(Vec3 pos,FlybyMix mix,float transmission){
        x=pos.x; y=pos.y; z=pos.z;
        // Doppler adjusts moving sources in OpenAL. Apply the local fallback only without it.
        pitch = net.neoforged.fml.ModList.get().isLoaded("doppler") ? 1f : mix.pitch;
        volume=mix.volume*JetAudio.engines*PresentationOptions.aviation*transmission;
        stale=0;
    }
    @Override public void tick(){
        if(++stale>4)stop();
    }
}
