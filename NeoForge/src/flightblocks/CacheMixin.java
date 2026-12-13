package flightblocks.mixin;
import java.util.function.Consumer;
import flightblocks.RemoteView;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientChunkCache.class)
abstract class CacheMixin {
    @Inject(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;",at=@At("RETURN"),cancellable=true)
    private void flightblocks$lookup(int x,int z,net.minecraft.world.level.chunk.status.ChunkStatus status,boolean load,CallbackInfoReturnable<LevelChunk> ci){
        if(ci.getReturnValue()!=null && !(ci.getReturnValue() instanceof EmptyLevelChunk))return;
        var found=RemoteView.find((ClientChunkCache)(Object)this,x,z);
        if(found!=null)ci.setReturnValue(found);
    }
    @Inject(method="replaceWithPacketData",at=@At("HEAD"),cancellable=true)
    private void flightblocks$store(int x,int z,FriendlyByteBuf buf,CompoundTag tags,Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> be,CallbackInfoReturnable<LevelChunk> ci){
        var other=RemoteView.receiving;
        if(other!=null && other!=(Object)this)ci.setReturnValue(other.replaceWithPacketData(x,z,buf,tags,be));
    }
}
