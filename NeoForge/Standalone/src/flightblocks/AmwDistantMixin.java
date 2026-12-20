package flightblocks.mixin;

import flightblocks.StoreRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.player.cruisemissiles.entity.MissileEntity;

/** The AMW proxy has the correct registry type but no animation metadata. */
@Mixin(targets="ru.player.cruisemissiles.client.DistantMissileVisuals",remap=false)
abstract class AmwDistantMixin {
    @Inject(method="dummyFor",at=@At("RETURN"),cancellable=true,require=1)
    private static void flightblocks$singleModel(Minecraft mc,int id,ResourceLocation type,CallbackInfoReturnable<MissileEntity> cb){
        if(mc.level==null||!StoreRenderer.usesSkin(cb.getReturnValue()))return;
        if(flightblocks.Tactical.replaced(id)){cb.setReturnValue(null);return;}
        var real=mc.level.getEntity(id);
        StoreRenderer.proxyFrame(cb.getReturnValue(),real);
        if(StoreRenderer.usesSkin(real)&&real.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<64*64)
            cb.setReturnValue(null);
    }
}