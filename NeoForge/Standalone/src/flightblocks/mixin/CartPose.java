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
        float grip=Client.grip(rider,time);
        if(grip<=0)return;
        float stride=.045f*speed*(float)Math.sin(walk*.6662f);
        leftArm.xRot+=(-1.27f+stride-leftArm.xRot)*grip;
        rightArm.xRot+=(-1.27f-stride-rightArm.xRot)*grip;
        leftArm.yRot+=(.055f-leftArm.yRot)*grip;
        rightArm.yRot+=(-.055f-rightArm.yRot)*grip;
        leftArm.zRot*=1-grip;
        rightArm.zRot*=1-grip;
    }
}
