package flightblocks.mixin;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.atsuishio.superbwarfare.tools.SeekTool;
import flightblocks.AirTargets;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ClientEventHandler.class, remap = false)
abstract class AirLockMixin {
    @Redirect(method = "vehicleWeaponSeeking", at = @At(value = "INVOKE",
        target = "Lcom/atsuishio/superbwarfare/tools/SeekTool$Builder;buildWithClosest(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Z)Lnet/minecraft/world/entity/Entity;"))
    private Entity flightblocks$filterAirTargets(SeekTool.Builder builder, Vec3 origin,
                                                 Vec3 direction, boolean radar, Player player) {
        if (AirTargets.restricted(player)) {
            builder.custom(entity -> AirTargets.eligible(player, entity));
            if (ClientEventHandler.lockingEntityVehicle != null
                    && !AirTargets.eligible(player, ClientEventHandler.lockingEntityVehicle)) {
                ClientEventHandler.lockingEntityVehicle = null;
            }
            if (ClientEventHandler.seekingEntityVehicle != null
                    && !AirTargets.eligible(player, ClientEventHandler.seekingEntityVehicle)) {
                ClientEventHandler.seekingEntityVehicle = null;
                ClientEventHandler.seekingTimeVehicle = 0;
            }
        }
        return builder.buildWithClosest(origin, direction, radar);
    }
}
