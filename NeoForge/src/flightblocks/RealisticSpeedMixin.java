package flightblocks.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import flightblocks.SpeedProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.antigravity.superbwarfare_speed.FlightPhysicsHandler", remap=false)
abstract class RealisticSpeedMixin {
    @Inject(method="isAerialVehicle", at=@At("HEAD"), cancellable=true, require=0)
    private static void flightblocks$aircraft(VehicleEntity vehicle, CallbackInfoReturnable<Boolean> result) {
        if (vehicle instanceof SpeedProfile) result.setReturnValue(true);
    }

    @Inject(method="getAircraftMaxSpeedKmH", at=@At("HEAD"), cancellable=true, require=0)
    private static void flightblocks$profile(VehicleEntity vehicle, CallbackInfoReturnable<Double> result) {
        if (vehicle instanceof SpeedProfile profile) result.setReturnValue(profile.flightblocks$cruiseKmh());
    }
}
