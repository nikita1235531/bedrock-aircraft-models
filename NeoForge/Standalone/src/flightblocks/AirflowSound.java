package flightblocks;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Relative cabin noise follows airspeed and fades when the listener leaves the cockpit. */
final class AirflowSound extends AbstractTickableSoundInstance {
    private int stale;
    private float target;

    AirflowSound() {
        super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks", "airflow")),
                SoundSource.NEUTRAL, RandomSource.create());
        relative = true;
        looping = true;
        attenuation = Attenuation.NONE;
        volume = .005f;
    }

    void update(double speed) {
        stale = 0;
        float flow = EngineLights.ease((float)(speed - .55) / 4.3f);
        target = .26f * flow;
        pitch = .76f + .42f * flow;
    }

    @Override public void tick() {
        if (++stale > 3) target = 0;
        volume += (target - volume) * .19f;
        if (target == 0 && volume < .004f) stop();
    }
}
