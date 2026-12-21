package flightblocks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import flightblocks.Tactical;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class PerspectiveMixin {
    // Let Minecraft consume its own keybind, including remapped keyboard and mouse buttons.
    @ModifyExpressionValue(method="handleKeybinds",at=@At(value="INVOKE",
        target="Lnet/minecraft/client/CameraType;cycle()Lnet/minecraft/client/CameraType;"),
        remap=false,require=1)
    private CameraType flightblocks$cycle(CameraType next){
        return Tactical.perspective(next);
    }
}
