package flightblocks.mixin;

import flightblocks.Climb;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Both sides follow the same route on a ladder. The client's echo of it would only pull the player back by his latency. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ClimbMixin {
    @Shadow public ServerPlayer player;
    @Inject(method="handleMovePlayer",at=@At("HEAD"),cancellable=true)
    private void flightblocks$climbing(ServerboundMovePlayerPacket packet,CallbackInfo ci){
        if(Climb.busy(player))ci.cancel();
    }
}
