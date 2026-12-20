package flightblocks.mixin;

import java.util.UUID;
import flightblocks.AmwRadar;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.player.cruisemissiles.compat.SableTargets;
import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;
import ru.player.cruisemissiles.missile.SamWarhead;
import ru.player.cruisemissiles.missile.spec.MissileSpec;

@Mixin(value = Buk9M317MissileEntity.class, remap = false)
abstract class AmwRadarGuidanceMixin {
    @Redirect(method = {"setHomingTarget", "resolveHomingTarget"}, at = @At(value = "INVOKE",
        target = "Lru/player/cruisemissiles/compat/SableTargets;resolve(Lnet/minecraft/server/level/ServerLevel;I)Lnet/minecraft/world/entity/Entity;"))
    private Entity flightblocks$targetById(ServerLevel level, int id) {
        Entity original = SableTargets.resolve(level, id);
        return original == null && AmwRadar.interceptor((Entity) (Object) this) ? AmwRadar.detachedById(level, id) : original;
    }

    @Redirect(method = "resolveHomingTarget", at = @At(value = "INVOKE",
        target = "Lru/player/cruisemissiles/compat/SableTargets;resolve(Lnet/minecraft/server/level/ServerLevel;Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;"))
    private Entity flightblocks$targetByUuid(ServerLevel level, UUID uuid) {
        Entity original = SableTargets.resolve(level, uuid);
        return original == null && AmwRadar.interceptor((Entity) (Object) this) ? AmwRadar.detachedByUuid(level, uuid) : original;
    }
}

@Mixin(value = SamWarhead.class, remap = false)
abstract class AmwRadarInterceptMixin {
    @Inject(method = "detonateAirIntercept(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;ZLnet/minecraft/world/phys/Vec3;Lru/player/cruisemissiles/missile/spec/MissileSpec;)V",
        at = @At("TAIL"), require = 1)
    private static void flightblocks$intercept(ServerLevel level, Vec3 point, Entity target,
                                              boolean direct, Vec3 direction, MissileSpec spec, CallbackInfo callback) {
        if (AmwRadar.interceptor(target) && target.level() == level && target.isAlive()
                && (direct || SamWarhead.proximityTriggered(point, target))) {
            target.discard();
        }
    }
}
