package flightblocks.mixin;

import com.atsuishio.superbwarfare.client.overlay.VehicleHudOverlay;
import com.atsuishio.superbwarfare.client.overlay.VehicleMainWeaponHudOverlay;
import com.atsuishio.superbwarfare.client.overlay.weapon.AircraftHud;
import flightblocks.HudText;
import flightblocks.HudLayout;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value=AircraftHud.class, remap=false)
abstract class HudTextMixin {
    @ModifyArgs(method={"render"},require=0,at=@At(value="INVOKE",
        target="Lcom/mojang/blaze3d/systems/RenderSystem;setShaderColor(FFFF)V"))
    private void flightblocks$tint(Args args){HudLayout.tint(args);}

    @ModifyArg(method="render",index=10,require=0,at=@At(value="INVOKE",
        target="Lcom/atsuishio/superbwarfare/client/RenderHelper;preciseBlitWithColor(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;FFFFFFFFI)V"))
    private int flightblocks$icon(int value){return HudLayout.white(value);}

    @ModifyArgs(method={"render"},require=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"))
    private void flightblocks$white(Args args){HudLayout.text(args);}

    @ModifyArg(method="render", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private String flightblocks$label(String value) { return HudText.localize(value); }

    @ModifyArg(method="render", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private String flightblocks$unit(String value) { return HudText.localize(value); }
}

@Mixin(value=VehicleHudOverlay.class, remap=false)
abstract class SpeedTextMixin {
    @ModifyArgs(method={"render","renderWeaponInfo"},require=0,at=@At(value="INVOKE",
        target="Lcom/mojang/blaze3d/systems/RenderSystem;setShaderColor(FFFF)V"))
    private void flightblocks$tint(Args args){HudLayout.tint(args);}

    @ModifyArgs(method={"renderGearInfo","renderHoverInfo","renderSpeedInfo"},require=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"))
    private void flightblocks$info(Args args){HudLayout.text(args);}

    @ModifyArgs(method={"renderPassengerInfo"},require=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"))
    private void flightblocks$passenger(Args args){HudLayout.text(args);}

    @ModifyArgs(method={"renderWeaponInfo"},require=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;FFIZ)I"))
    private void flightblocks$caption(Args args){HudLayout.text(args);}

    @ModifyArg(method="renderSpeedInfo", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private String flightblocks$speed(String value) { return HudText.localize(value); }
}

@Mixin(value=VehicleMainWeaponHudOverlay.class, remap=false)
abstract class PowerTextMixin {
    @ModifyArgs(method={"render"},require=0,at=@At(value="INVOKE",
        target="Lcom/mojang/blaze3d/systems/RenderSystem;setShaderColor(FFFF)V"))
    private void flightblocks$tint(Args args){HudLayout.tint(args);}

    @ModifyArg(method="render",index=10,require=0,at=@At(value="INVOKE",
        target="Lcom/atsuishio/superbwarfare/client/RenderHelper;preciseBlitWithColor(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;FFFFFFFFI)V"))
    private int flightblocks$icon(int value){return HudLayout.white(value);}

    @ModifyArgs(method={"render"},require=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"))
    private void flightblocks$name(Args args){HudLayout.text(args);}

    @ModifyArgs(method={"render"},require=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"))
    private void flightblocks$status(Args args){HudLayout.text(args);}

    @ModifyArgs(method={"renderEnergyInfo","renderWeaponInfoFirst","renderWeaponInfoThird","renderWeaponInfoThirdAir"},require=0,at=@At(value="INVOKE",
        target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"))
    private static void flightblocks$meters(Args args){HudLayout.text(args);}

    @ModifyArg(method="renderEnergyInfo", at=@At(value="INVOKE",
        target="Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),index=0)
    private static String flightblocks$power(String value) { return HudText.localize(value); }
}
