package flightblocks.mixin;
import java.util.Set;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackingMixin {
    @Shadow @Final private Set<ServerPlayerConnection> seenBy;
    @Shadow @Final Entity entity;
    @Shadow @Final ServerEntity serverEntity;
    @Inject(method="updatePlayer",at=@At("HEAD"),cancellable=true)
    private void flightblocks$track(ServerPlayer player,CallbackInfo ci){
        // The aircraft can enter a chunk still pending in PlayerChunkSender.
        // Keep only its actual crew paired across that boundary.
        boolean aboard=entity instanceof flightblocks.SpeedProfile && player.getVehicle()==entity
                && player.level()==entity.level() && !entity.isRemoved();
        if((aboard || flightblocks.FlightLink.own(player,entity)) && entity.broadcastToPlayer(player)){
            if(seenBy.add(player.connection))serverEntity.addPairing(player);
            ci.cancel();
        }
    }
}
