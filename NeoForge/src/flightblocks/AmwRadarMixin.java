package flightblocks.mixin;

import java.util.List;
import java.util.UUID;
import flightblocks.AmwRadar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.player.cruisemissiles.compat.ExternalTargets;
import ru.player.cruisemissiles.compat.SableTargets;
import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;
import ru.player.cruisemissiles.missile.SamWarhead;
import ru.player.cruisemissiles.radar.BukRadarContact;
import ru.player.cruisemissiles.radar.BukRadarScanner;

@Mixin(value = BukRadarScanner.class, remap = false)
abstract class AmwRadarMixin {
    @Inject(method = "classify", at = @At("HEAD"), cancellable = true)
    private static void flightblocks$classify(Entity contact, CallbackInfoReturnable<Byte> result) {
        if (AmwRadar.interceptor(contact)) result.setReturnValue(BukRadarContact.TYPE_MISSILE);
    }
}

@Mixin(value = ExternalTargets.class, remap = false)
abstract class AmwRadarTargetsMixin {
    @Inject(method = "loaded", at = @At("RETURN"), cancellable = true)
    private static void flightblocks$includeDetached(ServerLevel level, CallbackInfoReturnable<List<Entity>> result) {
        List<Entity> loaded = result.getReturnValue();
        List<Entity> combined = AmwRadar.includeDetached(level, loaded);
        if (combined != loaded) result.setReturnValue(combined);
    }

    @Inject(method = "resolve", at = @At("RETURN"), cancellable = true)
    private static void flightblocks$resolve(Level level, int id, CallbackInfoReturnable<Entity> result) {
        if (result.getReturnValue() == null && level instanceof ServerLevel server) {
            Entity contact = AmwRadar.detachedById(server, id);
            if (contact != null) result.setReturnValue(contact);
        }
    }

    @Inject(method = "iff", at = @At("RETURN"), cancellable = true)
    private static void flightblocks$affiliation(Entity radar, Entity contact, CallbackInfoReturnable<Byte> result) {
        byte original = result.getReturnValue();
        byte affiliation = AmwRadar.affiliation(radar, contact, original);
        if (affiliation != original) result.setReturnValue(affiliation);
    }
}

@Mixin(value = Buk9M317MissileEntity.class, remap = false)
abstract class AmwRadarGuidanceMixin {
    @Redirect(method = {"setHomingTarget", "resolveHomingTarget"}, at = @At(value = "INVOKE",
        target = "Lru/player/cruisemissiles/compat/SableTargets;resolve(Lnet/minecraft/server/level/ServerLevel;I)Lnet/minecraft/world/entity/Entity;"))
    private Entity flightblocks$targetById(ServerLevel level, int id) {
        Entity original = SableTargets.resolve(level, id);
        return original == null ? AmwRadar.detachedById(level, id) : original;
    }

    @Redirect(method = "resolveHomingTarget", at = @At(value = "INVOKE",
        target = "Lru/player/cruisemissiles/compat/SableTargets;resolve(Lnet/minecraft/server/level/ServerLevel;Ljava/util/UUID;)Lnet/minecraft/world/entity/Entity;"))
    private Entity flightblocks$targetByUuid(ServerLevel level, UUID uuid) {
        Entity original = SableTargets.resolve(level, uuid);
        return original == null ? AmwRadar.detachedByUuid(level, uuid) : original;
    }
}

@Mixin(value = SamWarhead.class, remap = false)
abstract class AmwRadarInterceptMixin {
    @Inject(method = "detonateAirIntercept(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;ZLnet/minecraft/world/phys/Vec3;)V",
        at = @At("TAIL"))
    private static void flightblocks$intercept(ServerLevel level, Vec3 point, Entity target,
                                              boolean direct, Vec3 direction, CallbackInfo callback) {
        if (AmwRadar.interceptor(target) && target.level() == level && target.isAlive()
                && (direct || SamWarhead.proximityTriggered(point, target))) {
            target.discard();
        }
    }
}
