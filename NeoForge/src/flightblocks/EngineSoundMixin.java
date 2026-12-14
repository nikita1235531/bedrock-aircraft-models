package flightblocks.mixin;

import com.atsuishio.superbwarfare.client.sound.VehicleSoundInstance;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import flightblocks.FlightMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=VehicleSoundInstance.class, remap=false)
abstract class EngineSoundMixin extends AbstractTickableSoundInstance {
    @Shadow @Final private VehicleEntity mobileVehicle;

    private EngineSoundMixin(SoundEvent event, SoundSource source, RandomSource random) {
        super(event,source,random);
    }

    @Inject(method="tick",at=@At("TAIL"),require=1)
    private void flightblocks$engine(CallbackInfo ci) {
        if (!((Object)this instanceof VehicleSoundInstance.EngineSound) || !FlightMap.exteriorSound(mobileVehicle)) return;
        var listener = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var sound = listener.add(mobileVehicle.position().subtract(listener).normalize().scale(4));
        x = sound.x; y = sound.y; z = sound.z;
    }
}
