package flightblocks;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class RemoteView {
    private static volatile ClientChunkCache remote;
    private static final Set<ChunkPos> loaded=new HashSet<>();
    public static ClientChunkCache receiving;
    public static LevelChunk find(ClientChunkCache source,int x,int z){
        var view=remote;
        return view==null || source==view || view.getLevel()!=source.getLevel()?null:view.getChunk(x,z,ChunkStatus.FULL,false);
    }
    static void receive(ClientboundLevelChunkWithLightPacket packet){
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.getConnection()==null || !Tactical.follow)return;
        if(remote==null || remote.getLevel()!=mc.level){
            loaded.clear();
            remote=new ClientChunkCache(mc.level,5);
        }
        var pos=new ChunkPos(packet.getX(),packet.getZ());
        loaded.removeIf(c->{
            if(c.getChessboardDistance(pos)<=6)return false;
            remote.drop(c);
            return true;
        });
        remote.updateViewCenter(pos.x,pos.z);
        receiving=remote;
        try{packet.handle(mc.getConnection());loaded.add(pos);}
        finally{receiving=null;}
    }
    static void clear(){
        var view=remote;remote=null;
        if(view!=null)for(var pos:loaded)view.drop(pos);
        loaded.clear();
    }
}
