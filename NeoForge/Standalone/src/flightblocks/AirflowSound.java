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

    private final boolean custom;
    AirflowSound(int variant) {
        super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("flightblocks",
                        AirframeAudio.supports(variant)?FlightAlerts.engine(variant,"wind"):"airflow")),
                SoundSource.NEUTRAL, RandomSource.create());
        custom=AirframeAudio.supports(variant);
        relative = true;
        looping = true;
        attenuation = Attenuation.NONE;
        volume = .005f;
    }

    void update(double speed) {
        stale = 0;
        float flow = EngineLights.ease((float)(speed - .55) / 4.3f);
        target = (custom&&AirframeAudio.inside()?.14f:.26f) * flow*PresentationOptions.aviation;
        pitch = .76f + .42f * flow;
    }

    @Override public void tick() {
        if (++stale > 3) target = 0;
        volume += (target - volume) * .19f;
        if (target == 0 && volume < .004f) stop();
    }
}
