package flightblocks.mixin;

import flightblocks.AmwRadar;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.player.cruisemissiles.missile.SamWarhead;
import ru.player.cruisemissiles.missile.spec.MissileSpec;

@Mixin(value = SamWarhead.class, remap = false)
abstract class AmwRadarInterceptMixin {
    @Inject(method = "detonateAirIntercept(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;ZLnet/minecraft/world/phys/Vec3;Lru/player/cruisemissiles/missile/spec/MissileSpec;)V",
        at = @At("TAIL"), require = 1)
    private static void flightblocks$intercept(ServerLevel level, Vec3 point, Entity target,
                                              boolean direct, Vec3 direction, MissileSpec spec, CallbackInfo callback) {
        if (AmwRadar.round(target) && target.level() == level && target.isAlive()
                && (direct || SamWarhead.proximityTriggered(point, target))) {
            AmwRadar.intercept(target);
        }
    }
}
