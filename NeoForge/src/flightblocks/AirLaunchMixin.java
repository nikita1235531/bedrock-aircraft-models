package flightblocks.mixin;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.ShootParameters;
import com.atsuishio.superbwarfare.item.gun.GunItem;
import flightblocks.AirTargets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GunData.class, remap = false)
abstract class AirLaunchMixin {
    @Redirect(method = "shoot(Lcom/atsuishio/superbwarfare/data/gun/ShootParameters;)V",
        at = @At(value = "INVOKE", target = "Lcom/atsuishio/superbwarfare/item/gun/GunItem;shoot(Lcom/atsuishio/superbwarfare/data/gun/ShootParameters;)V"))
    private void flightblocks$checkBeforeShooting(GunItem gun, ShootParameters shot) {
        ShootParameters prepared = AirTargets.prepareLaunch(shot);
        if (prepared != null) gun.shoot(prepared);
    }
}

@Mixin(value = GunItem.class, remap = false)
abstract class AirLaunchSpawnMixin {
    @Redirect(method = "shootBullet(Lcom/atsuishio/superbwarfare/data/gun/ShootParameters;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean flightblocks$bindTarget(ServerLevel level, Entity projectile, ShootParameters shot) {
        AirTargets.bindLaunchTarget(projectile, shot);
        return level.addFreshEntity(projectile);
    }
}
