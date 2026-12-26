package flightblocks.mixin;

import flightblocks.AmwRadar;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.player.cruisemissiles.compat.ExternalTargets;

@Mixin(value=ExternalTargets.class,remap=false)
abstract class BukTeamMixin {
    @Inject(method="iff",at=@At("RETURN"),cancellable=true,require=1)
    private static void flightblocks$teams(Entity station,Entity target,CallbackInfoReturnable<Byte> result){
        if(result.getReturnValue()==0)result.setReturnValue(AmwRadar.teamContact(station,target));
    }
}
