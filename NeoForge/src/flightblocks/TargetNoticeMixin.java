package flightblocks.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import flightblocks.TargetNotices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.player.cruisemissiles.entity.MissileEntity;

@Mixin(value = MissileEntity.class, remap = false)
abstract class TargetNoticeMixin {
    @Inject(method = "detonateFromSamIntercept", at = @At("TAIL"))
    private void flightblocks$interceptDetonation(CallbackInfo callback) {
        TargetNotices.destroyed((MissileEntity) (Object) this);
    }

    @Inject(method = "destroyFromSamIntercept(Z)V", at = @At("TAIL"))
    private void flightblocks$interceptDestroyed(boolean effect, CallbackInfo callback) {
        TargetNotices.destroyed((MissileEntity) (Object) this);
    }
}

@Mixin(value = VehicleEntity.class, remap = false)
abstract class VehicleTargetNoticeMixin {
    @Inject(method = "setWreck", at = @At("TAIL"))
    private void flightblocks$wrecked(boolean wreck, CallbackInfo callback) {
        VehicleEntity vehicle = (VehicleEntity) (Object) this;
        if (wreck && vehicle.isWreck()) TargetNotices.destroyed(vehicle);
    }
}
