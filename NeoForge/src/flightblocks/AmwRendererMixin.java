package flightblocks.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class AmwRendererMixin {
    @Inject(method="render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true,require=1)
    private void flightblocks$draw(Entity e,double x,double y,double z,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(!(e instanceof flightblocks.AmwAnimation) && (e.getUUID().getMostSignificantBits()>>>32)!=0x46425353L && !e.hasCustomName())return;
        pose.pushPose();
        try {
            pose.translate(x,y,z);
            if(flightblocks.StormRenderer.drawNative(e,partial,pose,buffers,light))ci.cancel();
        } finally {pose.popPose();}
    }
}
