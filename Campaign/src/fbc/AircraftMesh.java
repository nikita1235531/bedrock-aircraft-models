package fbc;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Stage static, unarmed Flight Blocks meshes by quad. No Jet or avionics instance. */
final class AircraftMesh {
    record Part(int material,int phase,float[] data){}
    static List<Part> read(InputStream raw,boolean cabin)throws IOException{
        var parts=new ArrayList<Part>();
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))){
            int count=in.readInt(),remaining=500000;
            if(count<=0||count>512)throw new IOException("Bone count");
            for(int j=0;j<count;j++){
                String name=in.readUTF();in.readUTF();in.skipNBytes(12);
                int mat=in.readInt(),n=in.readInt();
                if(n<0||n%4!=0||(remaining-=n)<0)throw new IOException("Vertex count");
                if(mat==2||name.contains("scar")||name.contains("breakcap")||name.startsWith("move_fb_jet_")
                    ||name.startsWith("move_fb_break")||name.contains("ailbreak")){
                    in.skipNBytes(n*36L);continue;
                }
                if(cabin&&mat==0)mat=7;
                if(name.startsWith("fine_trim_"))mat=6;
                if(name.equals("fine_avionics")||name.endsWith("_raptor_controls")||name.equals("move_fb_stick_operator"))mat=5;
                float[] v=new float[n*9];
                for(int k=0;k<v.length;k++)v[k]=in.readFloat();
                int start=0,previous=0;
                for(int k=0;k<v.length;k+=36){
                    float x=Math.abs(v[k]+v[k+9]+v[k+18]+v[k+27])/4;
                    int phase=cabin||mat==1||name.contains("canopy")?5:
                        name.startsWith("move_bb_")||name.contains("wheel")||name.contains("gear")||name.contains("strut")?4:
                        x>2||name.contains("wing")?3:x>.7?2:1;
                    if(phase!=previous){
                        if(k>start)parts.add(new Part(mat,previous,Arrays.copyOfRange(v,start,k)));
                        start=k;previous=phase;
                    }
                }
                if(start<v.length)parts.add(new Part(mat,previous,Arrays.copyOfRange(v,start,v.length)));
            }
        }
        return parts;
    }
}
