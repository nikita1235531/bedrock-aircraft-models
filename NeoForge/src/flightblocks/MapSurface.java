package flightblocks;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;

/** A single short-lived terrain request per crew member. Never block the server on chunk generation. */
final class MapSurface {
    static final int UNKNOWN=Integer.MIN_VALUE;
    private static final TicketType<Integer> HEIGHT=TicketType.create("flightblocks_height",Integer::compare,220);
    private static final Map<ServerPlayer,Query> requests=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> nextLoad=new WeakHashMap<>();
    private record Query(FlightLink.Surface request,ServerLevel world,int created,ChunkPos pos){}

    static void request(ServerPlayer player,FlightLink.Surface msg){
        if(!(player.getVehicle() instanceof FlightPlane plane) || plane.getId()!=msg.plane() || plane.isWreck())return;
        release(player);
        var world=player.serverLevel();
        var pos=new BlockPos(msg.x(),0,msg.z());
        if(!world.getWorldBorder().isWithinBounds(pos) ||
            !FlightScale.visible(1,plane.getX()-msg.x(),plane.getZ()-msg.z())){
            answer(player,msg,UNKNOWN);
            return;
        }
        requests.put(player,new Query(msg,world,player.tickCount,new ChunkPos(pos)));
    }

    private static void release(ServerPlayer player){
        Query q=requests.remove(player);
        if(q!=null)q.world.getChunkSource().removeRegionTicket(HEIGHT,q.pos,0,player.getId());
    }

    static void tick(ServerPlayer player){
        Query q=requests.get(player);
        if(q==null)return;
        if(player.serverLevel()!=q.world || !(player.getVehicle() instanceof FlightPlane plane)
                || plane.getId()!=q.request.plane() || plane.isWreck()){
            release(player);
            return;
        }
        int elapsed=player.tickCount-q.created;
        var cache=q.world.getChunkSource();
        var chunk=cache.getChunkNow(q.pos.x,q.pos.z);
        if(chunk==null && elapsed<200){
            if(player.tickCount>=nextLoad.getOrDefault(player,0)){
                cache.addRegionTicket(HEIGHT,q.pos,0,player.getId());
                nextLoad.put(player,player.tickCount+12);
            }
            return;
        }
        release(player);
        // ChunkAccess returns the surface block itself, unlike Level.getHeight.
        int y=chunk==null?UNKNOWN:chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q.request.x(),q.request.z());
        answer(player,q.request,q.world.isOutsideBuildHeight(y)?UNKNOWN:y);
    }

    private static void answer(ServerPlayer player,FlightLink.Surface request,int y){
        PacketDistributor.sendToPlayer(player,new FlightLink.Height(request.plane(),request.serial(),request.x(),y,request.z()));
    }
}
