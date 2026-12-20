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
        if(!flightblocks.StoreRenderer.usesSkin(e))return;
        if(flightblocks.Tactical.replaced(e.getId())){ci.cancel();return;}
        if(e instanceof ru.player.cruisemissiles.entity.MissileEntity m&&m.clientSkipVanillaRender&&
            e.distanceToSqr(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>=64*64){
            ci.cancel();return;
        }
        pose.pushPose();
        try {
            pose.translate(x,y,z);
            flightblocks.StoreRenderer.drawNative(e,partial,pose,buffers,light);
            ci.cancel();
        } finally {pose.popPose();}
    }
}
