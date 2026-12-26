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
    // AMW 1.0.7 proxy factory shared by the standard and Distant Horizons render passes.
    @Inject(method="cm$3u(Lnet/minecraft/client/Minecraft;ILnet/minecraft/resources/ResourceLocation;)Lru/player/cruisemissiles/entity/MissileEntity;",at=@At("RETURN"),cancellable=true,require=1)
    private static void flightblocks$singleModel(Minecraft mc,int id,ResourceLocation type,CallbackInfoReturnable<MissileEntity> cb){
        if(flightblocks.Tactical.replaced(id)){cb.setReturnValue(null);return;}
        if(mc.level==null||!StoreRenderer.usesSkin(cb.getReturnValue()))return;
        var real=mc.level.getEntity(id);
        StoreRenderer.proxyFrame(cb.getReturnValue(),real);
        // AMW can cull its world entity even nearby. Keep its proxy available.
    }
}