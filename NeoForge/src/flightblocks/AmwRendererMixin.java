package flightblocks.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="ru.player.cruisemissiles.client.MissileRenderer",remap=false)
abstract class AmwRendererMixin {
    @Inject(method="render(Lru/player/cruisemissiles/entity/MissileEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void flightblocks$draw(@Coerce Entity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(flightblocks.StormRenderer.drawNative(entity,partial,pose,buffers,light))ci.cancel();
    }
}
