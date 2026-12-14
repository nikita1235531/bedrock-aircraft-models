package flightblocks.mixin;

import com.atsuishio.superbwarfare.client.overlay.VehicleHudOverlay;
import com.atsuishio.superbwarfare.client.overlay.VehicleMainWeaponHudOverlay;
import com.atsuishio.superbwarfare.client.overlay.weapon.AircraftHud;
import flightblocks.HudText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value=AircraftHud.class, remap=false)
abstract class HudTextMixin {
    @ModifyArg(method="render", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private String flightblocks$label(String value) { return HudText.localize(value); }

    @ModifyArg(method="render", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private String flightblocks$unit(String value) { return HudText.localize(value); }
}

@Mixin(value=VehicleHudOverlay.class, remap=false)
abstract class SpeedTextMixin {
    @ModifyArg(method="renderSpeedInfo", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private String flightblocks$speed(String value) { return HudText.localize(value); }
}

@Mixin(value=VehicleMainWeaponHudOverlay.class, remap=false)
abstract class PowerTextMixin {
    @ModifyArg(method="renderEnergyInfo", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private static String flightblocks$power(String value) { return HudText.localize(value); }
}
