package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

final class FlightTerrain {
    private static ClientLevel world;
    private static TerrainJournal journal;
    private static long last=Long.MIN_VALUE, previous;
    private static boolean moved;

    static int color(ClientLevel level,int x,int z){
        return world==level && journal!=null?journal.color(x,z):0;
    }

    static void tick(Minecraft mc,FlightPlane plane){
        var level=mc.level;
        if(world!=level){
            world=level;
            journal=null;
            last=Long.MIN_VALUE;
            moved=true;
        }
        if(level==null || plane==null){moved=true;return;}
        if(journal==null){
            var local=mc.getSingleplayerServer();
            var server=mc.getCurrentServer();
            if(local==null && server==null)return;
            String id=local!=null?"local/"+local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize():"server/"+server.ip;
            var uuid=UUID.nameUUIDFromBytes((id+"/"+level.dimension().location()).getBytes(StandardCharsets.UTF_8));
            journal=new TerrainJournal(mc.gameDirectory.toPath().resolve("flightblocks/maps/"+uuid+".map"));
        }
        if(!journal.ready() || last==level.getGameTime())return;
        last=level.getGameTime();
        int cx=plane.getBlockX()>>4,cz=plane.getBlockZ()>>4;
        long current=TerrainJournal.key(cx,cz);
        int budget=6;
        scan: for(int r=0;r<=8;r++)for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
            int x=cx+dx,z=cz+dz;
            long key=TerrainJournal.key(x,z);
            if(journal.known(key) && !(r==0 && (moved || previous!=current || last%200==0)))continue;
            var chunk=level.getChunkSource().getChunkNow(x,z);
            if(chunk==null)continue;
            int[] tile=new int[64];
            var pos=new BlockPos.MutableBlockPos();
            for(int i=0;i<64;i++){
                int wx=x*16+(i%8)*2+1,wz=z*16+(i/8)*2+1;
                int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,wx,wz);
                if(y<level.getMinBuildHeight())continue;
                pos.set(wx,y,wz);
                tile[i]=chunk.getBlockState(pos).getMapColor(level,pos).col;
            }
            journal.save(key,tile);
            if(--budget==0)break scan;
        }
        previous=current;
        moved=false;
    }
}
