package flightblocks.mixin;

import flightblocks.Client;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class CartPose {
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightArm;

    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"),remap=false)
    private void flightblocks$grip(LivingEntity rider,float walk,float speed,float time,float yaw,float pitch,CallbackInfo ci){
        if(!Client.pushing(rider))return;
        leftArm.xRot=rightArm.xRot=-1.27f;
        leftArm.yRot=.055f;
        rightArm.yRot=-.055f;
        leftArm.zRot=rightArm.zRot=0;
    }
}
