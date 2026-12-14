package flightblocks.mixin;
import com.atsuishio.superbwarfare.client.overlay.GPWSOverlay;
import com.atsuishio.superbwarfare.client.overlay.RenderContext;
import flightblocks.VoiceOverlay;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=GPWSOverlay.class,remap=false)
abstract class VoiceMixin {
    @Inject(method="triggerWarningSound",at=@At("HEAD"),cancellable=true)
    private void flightblocks$speak(Player p,GPWSOverlay.GPWSWarning warning,CallbackInfo ci){
        if(VoiceOverlay.speak(p,warning))ci.cancel();
    }
    @Inject(method="render(Lcom/atsuishio/superbwarfare/client/overlay/RenderContext;)V",at=@At("HEAD"),cancellable=true)
    private void flightblocks$caption(RenderContext ctx,CallbackInfo ci){
        if(VoiceOverlay.display(ctx))ci.cancel();
    }
}
