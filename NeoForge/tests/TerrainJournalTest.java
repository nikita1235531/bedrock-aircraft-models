package flightblocks;
import java.nio.file.*;
import java.util.Arrays;

public final class TerrainJournalTest {
    static TerrainJournal open(Path file) throws Exception {
        TerrainJournal j=new TerrainJournal(file);
        for(int i=0;i<1000&&!j.ready();i++)Thread.sleep(5);
        assert j.ready();
        return j;
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("map-test"),f=dir.resolve("a.map");
        TerrainJournal j=open(f);
        int[] tile=new int[64];
        for(int i=0;i<64;i++)tile[i]=i+1;
        j.save(TerrainJournal.key(-1,-2),tile);
        j.save(TerrainJournal.key(-1,-2),tile);
        assert open(dir.resolve("other.map")).color(-1,-17)==0;
        j=open(f);
        assert Files.size(f)==268;
        assert j.color(-16,-32)==1 && j.color(-1,-17)==64 && j.color(0,-17)==0;
        Files.write(f,new byte[]{1,2,3},StandardOpenOption.APPEND);
        j=open(f);
        assert j.color(-1,-17)==64;
        int[] next=new int[64]; Arrays.fill(next,0xff7788);
        j.save(TerrainJournal.key(-1,-2),next);
        assert open(f).color(-1,-17)==0xff7788;
        assert Files.size(f)==536;
        Files.delete(f);Files.delete(dir);
        System.out.println("TerrainJournal checks OK");
    }
}
