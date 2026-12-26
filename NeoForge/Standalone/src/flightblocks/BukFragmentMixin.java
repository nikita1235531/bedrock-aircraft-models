package flightblocks.mixin;

import java.util.Set;
import java.util.UUID;
import flightblocks.AmwRadar;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import ru.player.cruisemissiles.missile.SamWarhead;
import ru.player.cruisemissiles.missile.spec.MissileSpec;

@Mixin(value=SamWarhead.class,remap=false)
abstract class BukBurstMixin {
    @WrapMethod(method="detonateAirIntercept(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/Entity;ZLnet/minecraft/world/phys/Vec3;Lru/player/cruisemissiles/missile/spec/MissileSpec;)V")
    private static void flightblocks$burst(ServerLevel level,Vec3 point,Entity target,boolean direct,
                                          Vec3 direction,MissileSpec spec,Operation<Void> original){
        AmwRadar.burst(()->original.call(level,point,target,direct,direction,spec));
    }
}

// AMW 1.0.7 keeps a per-cloud set of entities already hit. Seed it only
// with aircraft actually hurt by this burst, retaining fragment-only hits.
@Mixin(targets="ru.player.cruisemissiles.missile.damage.SamFragmentClouds$_1c",remap=false)
abstract class BukFragmentMixin {
    @Shadow @Final private Set<UUID> seen;
    @Inject(method="<init>",at=@At("RETURN"),require=1)
    private void flightblocks$seen(CallbackInfo ci){
        AmwRadar.excludeDamaged(seen);
    }
}
