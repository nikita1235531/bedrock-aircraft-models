package flightblocks;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.CRC32;

/** Client-only terrain colours. No entities, world references or live chunk tickets. */
final class TerrainJournal {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("FlightBlocks-map").factory());
    private static final int LIMIT=65536, RECORD=8+64*4+4;
    private final Map<Long,int[]> tiles=new LinkedHashMap<>();
    private final Path file;
    private volatile boolean ready;
    private boolean warned;

    TerrainJournal(Path file) {
        this.file=file;
        IO.execute(()->{
            try {
                if(Files.isRegularFile(file)) try(RandomAccessFile in=new RandomAccessFile(file.toFile(),"r")){
                    long end=in.length()/RECORD*RECORD;
                    in.seek(Math.max(0,end-(long)RECORD*LIMIT));
                    byte[] data=new byte[RECORD];
                    while(in.getFilePointer()<end){
                        in.readFully(data);
                        var b=java.nio.ByteBuffer.wrap(data);
                        long key=b.getLong();
                        int[] tile=new int[64];
                        for(int i=0;i<64;i++)tile[i]=b.getInt();
                        if(b.getInt()==checksum(data))tiles.put(key,tile);
                    }
                }
            } catch(IOException ex){warn(ex);}
            finally {ready=true;}
        });
    }
    private void warn(IOException ex){
        if(!warned)System.err.println("[FlightBlocks] Map cache: "+ex.getMessage());
        warned=true;
    }
    private static int checksum(byte[] bytes){
        CRC32 crc=new CRC32();
        crc.update(bytes,0,RECORD-4);
        return (int)crc.getValue();
    }
    boolean ready(){return ready;}
    static long key(int x,int z){return ((long)x<<32)|(z&0xffffffffL);}
    boolean known(long k){return ready && tiles.containsKey(k);}
    int color(int x,int z){
        int[] tile=ready?tiles.get(key(x>>4,z>>4)):null;
        return tile==null?0:tile[((z&15)>>1)*8+((x&15)>>1)];
    }
    void save(long k,int[] tile){
        if(!ready || tile.length!=64 || Arrays.equals(tiles.get(k),tile))return;
        tiles.remove(k);
        tiles.put(k,tile);
        if(tiles.size()>LIMIT)tiles.remove(tiles.keySet().iterator().next());
        IO.execute(()->{
            var b=java.nio.ByteBuffer.allocate(RECORD).putLong(k);
            for(int c:tile)b.putInt(c);
            b.putInt(checksum(b.array()));
            try {
                Files.createDirectories(file.getParent());
                if(Files.exists(file) && Files.size(file)>=2L*LIMIT*RECORD){
                    Path part=file.resolveSibling(file.getFileName()+".tmp");
                    try(var input=Files.newInputStream(file);var output=Files.newOutputStream(part)){
                        input.skipNBytes((Files.size(file)/RECORD-LIMIT)*RECORD);
                        input.transferTo(output);
                    }
                    Files.move(part,file,StandardCopyOption.REPLACE_EXISTING);
                }
                try(RandomAccessFile out=new RandomAccessFile(file.toFile(),"rw")){
                    long count=out.length()/RECORD;
                    out.seek(count*RECORD);
                    out.write(b.array());
                }
            } catch(IOException ex){warn(ex);}
        });
    }
}
