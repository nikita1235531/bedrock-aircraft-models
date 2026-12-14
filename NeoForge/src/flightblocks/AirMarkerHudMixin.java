package flightblocks.mixin;

import java.util.List;
import com.atsuishio.superbwarfare.client.overlay.RenderContext;
import com.atsuishio.superbwarfare.client.overlay.VehicleMainWeaponHudOverlay;
import flightblocks.AirMarkerHud;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = VehicleMainWeaponHudOverlay.class, remap = false)
abstract class AirMarkerHudMixin {
    @Shadow private static List<? extends Entity> entities;

    @Redirect(method = "render", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, ordinal = 1,
        target = "Lcom/atsuishio/superbwarfare/client/overlay/VehicleMainWeaponHudOverlay;entities:Ljava/util/List;"))
    private List<? extends Entity> flightblocks$filterTargetFrames(RenderContext context) {
        return AirMarkerHud.filter(context.getPlayer(), entities);
    }
}
