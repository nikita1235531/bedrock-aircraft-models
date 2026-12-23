package fbc;
import java.util.zip.ZipFile;
public final class MeshTest {
    public static void main(String[] args)throws Exception{
        try(var file=new ZipFile(args[0])){
            for(String name:Campaign.AIR){
                var root="assets/flightblocks/aircraft/";
                var parts=AircraftMesh.read(file.getInputStream(file.getEntry(root+name.replace("_ua","")+".mesh")),false);
                parts.addAll(AircraftMesh.read(file.getInputStream(file.getEntry(root+"cab_"+name+".mesh")),true));
                int[] counts=new int[5];
                for(var p:parts){
                    assert p.data().length%36==0;
                    counts[p.phase()-1]+=p.data().length/36;
                    for(int i=0;i<p.data().length;i+=9){
                        assert Math.abs(p.data()[i])<14&&Math.abs(p.data()[i+2])<15&&p.data()[i+1]<10;
                    }
                }
                for(int n:counts)assert n>0:name;
                for(String path:new String[]{"bedrock/vehicle/","cockpit/"})
                    assert file.getEntry("assets/flightblocks/textures/"+path+name+".png")!=null:name;
                System.out.println(name+" "+java.util.Arrays.toString(counts));
            }
        }
    }
}
