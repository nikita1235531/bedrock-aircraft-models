package flightblocks.mixin;

import flightblocks.BoardingAnimation;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class BoardingPoseMixin {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"),remap=false)
    private void flightblocks$climb(LivingEntity player,float walk,float speed,float age,float yaw,float pitch,CallbackInfo ci){
        BoardingAnimation.apply((PlayerModel<?>)(Object)this,player,age);
    }
}
