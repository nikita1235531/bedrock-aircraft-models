package flightblocks.mixin;

import flightblocks.Client;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraAccess {
    @Shadow(remap=false) public abstract Vec3 getPosition();
    @Shadow(remap=false) protected abstract void setPosition(Vec3 position);
    @Shadow(remap=false) protected abstract void setRotation(float yaw,float pitch,float roll);

    // Vanilla moves the camera to the rider again after ComputeCameraAngles.
    @Inject(method="setup",at=@At("TAIL"),remap=false)
    private void flightblocks$follow(BlockGetter world,Entity rider,boolean detached,boolean front,float tick,CallbackInfo ci){
        Client.View view=Client.view(rider,detached,front,tick);
        if(view!=null){
            setPosition(view.position());
            setRotation(view.yaw(),view.pitch(),view.roll());
        }else{
            Vec3 offset=Client.climbOffset(rider,tick);
            if(offset!=Vec3.ZERO)setPosition(getPosition().add(offset));
        }
    }
}