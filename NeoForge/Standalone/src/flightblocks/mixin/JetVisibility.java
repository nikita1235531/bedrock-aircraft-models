package flightblocks.mixin;

import flightblocks.Jet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
abstract class JetVisibility {
    // At high speed the local aircraft can enter a section before the terrain mesh is built.
    // Use identity so this exception only applies to the actual mount's cached position.
    @Inject(method="isSectionCompiled",at=@At("HEAD"),cancellable=true,remap=false)
    private void flightblocks$keepMount(BlockPos pos,CallbackInfoReturnable<Boolean> result){
        var player=Minecraft.getInstance().player;
        if(player!=null&&player.getVehicle() instanceof Jet jet&&pos==jet.blockPosition())
            result.setReturnValue(true);
    }
}