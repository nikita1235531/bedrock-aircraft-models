package flightblocks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import flightblocks.Jet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A pilot keeps his own aircraft over chunks that the server has not sent yet. Vanilla removes it from his screen and throws him out of the seat. */
@Mixin(targets="net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class PilotTrackingMixin {
    @Shadow @Final Entity entity;
    @ModifyExpressionValue(method="updatePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ChunkMap;isChunkTracked(Lnet/minecraft/server/level/ServerPlayer;II)Z"),require=1)
    private boolean flightblocks$ownAircraft(boolean tracked,ServerPlayer player){
        return tracked||entity instanceof Jet&&player.getRootVehicle()==entity;
    }
}
