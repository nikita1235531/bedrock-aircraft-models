package flightblocks.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import flightblocks.ChuikaFeed;
import net.minecraft.client.*;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(GameRenderer.class)
abstract class ChuikaFrameMixin {
    @Inject(method="renderLevel",at=@At("HEAD"))
    private void flightblocks$preview(DeltaTracker delta,CallbackInfo ci){
        ChuikaFeed.frame(delta);
    }
}

@Mixin(Minecraft.class)
abstract class ChuikaTargetMixin {
    @Inject(method="getMainRenderTarget",at=@At("HEAD"),cancellable=true)
    private void flightblocks$target(CallbackInfoReturnable<RenderTarget> ci){
        if(ChuikaFeed.drawing)ci.setReturnValue(ChuikaFeed.target());
    }
}
