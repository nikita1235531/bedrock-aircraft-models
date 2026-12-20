package flightblocks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import flightblocks.PlaneCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class PlaneCollisionMixin {
    @ModifyExpressionValue(method="move",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"),require=1)
    private Vec3 flightblocks$clip(Vec3 motion){
        return (Object)this instanceof Player p ? PlaneCollision.clip(p,motion) : motion;
    }
}
