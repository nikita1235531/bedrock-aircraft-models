package flightblocks.mixin;

import com.atsuishio.superbwarfare.data.vehicle.subdata.DestroyInfo;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=VehicleEntity.class,remap=false)
abstract class AircraftExplosionMixin {
    // SBW sets its persisted detonation flag before this call, after hitting ground or water.
    @Inject(method="vehicleExplosion",at=@At("HEAD"),cancellable=true,require=1)
    private void flightblocks$blast(DestroyInfo info,CallbackInfo ci){
        var plane=(VehicleEntity)(Object)this;
        if(plane.getVehicleType()!=VehicleType.AIRPLANE || !plane.isWreck() || !plane.getSympatheticDetonated())return;
        if(plane.level() instanceof ServerLevel level)flightblocks.AircraftBlast.detonate(level,plane,info);
        ci.cancel();
    }
}
