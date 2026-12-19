package flightblocks;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.imageio.ImageIO;

public final class AssetTest {
    private static InputStream resource(String path){
        return Objects.requireNonNull(AssetTest.class.getResourceAsStream("/assets/flightblocks/"+path),path);
    }
    public static void main(String[] args) throws Exception {
        for(String id:List.of("mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34")){
            for(String file:List.of("bedrock/vehicle/"+id,"item/"+id,"canopy","metal")){
                try(var in=resource("textures/"+file+".png")){
                    assert ImageIO.read(in)!=null : file;
                }
            }
            String model=id.replace("_ua","");
            var parents=new HashMap<String,String>();
            int wheels=0,rings=0,panels=0;
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(resource("aircraft/"+model+".mesh"))))){
                int count=in.readInt();
                for(int i=0;i<count;i++){
                    String name=in.readUTF(),parent=in.readUTF();
                    assert parents.put(name,parent)==null:name;
                    for(int j=0;j<3;j++)assert Float.isFinite(in.readFloat());
                    int mat=in.readInt(),vertices=in.readInt();
                    assert mat>=0&&mat<=3&&vertices>=0&&vertices%4==0;
                    if(mat==2)panels+=vertices/4;
                    if(mat==3&&name.contains("wheel"))wheels++;
                    if(mat==3&&name.contains("rim"))rings++;
                    for(int j=0;j<vertices;j++){
                        for(int k=0;k<9;k++){
                            float v=in.readFloat();
                            assert Float.isFinite(v):name;
                            if(k<3)assert Math.abs(v)<32:name;
                            if(k==3||k==4)assert v>=-.001f&&v<=1.001f:name+" UV "+v;
                        }
                    }
                }
                assert in.read()==-1;
            }
            for(String bone:parents.keySet()){
                var seen=new HashSet<String>();
                for(String b=bone;!b.isEmpty();b=parents.get(b)){
                    assert parents.containsKey(b)&&seen.add(b):bone;
                }
            }
            assert rings==2 && wheels==(id.equals("su_34")?5:3) && panels>=5;
            System.out.printf("%s: %d bones, %d displays, %d hubs, %d exhausts%n",id,parents.size(),panels,wheels,rings);
        }
    }
}