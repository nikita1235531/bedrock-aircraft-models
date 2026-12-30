package flightblocks;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** A hit on the skin of a wing, a fin or a tailplane must damage that very part, on every aircraft. */
final class DamageZoneCheck {
    private static Map<String,float[]> skins(String id) throws IOException{
        var map=new HashMap<String,float[]>();
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(Path.of("resources/assets/flightblocks/aircraft/"+id+".mesh")))))){
            for(int n=in.readInt();n>0;n--){
                String name=in.readUTF();in.readUTF();in.skipNBytes(16);
                float[] v=new float[in.readInt()*9];
                for(int k=0;k<v.length;k++)v[k]=in.readFloat();
                if(v.length>0)map.put(name,v);
            }
        }
        return map;
    }
    static void run() throws IOException{
        var weak=new ArrayList<String>();
        for(int id=0;id<FlightBlocks.IDS.length;id++){
            if(FlightBlocks.IDS[id].endsWith("_ua"))continue;
            for(var e:skins(FlightBlocks.IDS[id]).entrySet()){
                String n=e.getKey();
                boolean wing=n.startsWith("wing_skin_")||n.startsWith("break_skin_"),fin=n.startsWith("pilot_fin_"),tail=n.startsWith("tail_skin_");
                if(!wing&&!fin&&!tail)continue;
                int side=n.endsWith("_l")?0:1,hit=0,all=0;
                float[] v=e.getValue();
                for(int i=0;i<v.length;i+=36){
                    double x=0,y=0,z=0;
                    for(int k=0;k<36;k+=9){x+=v[i+k]/4;y+=v[i+k+1]/4;z+=v[i+k+2]/4;}
                    double area=area(v,i);
                    if(area<.02)continue;
                    all++;
                    int zone=WingDamage.layout(id).zone(-x,y,-z,0,0);
                    if(zone<0)zone=AirframeDamage.wing(id,x,y,z);
                    if(wing?zone>=0&&zone/3==side:zone<0&&AirframeDamage.section(id,x,y,z)==(fin?2:0)+side)hit++;
                }
                System.out.printf("zone %-9s %-12s %3d of %3d%n",FlightBlocks.IDS[id],n,hit,all);
                if(hit<all*.75)weak.add(FlightBlocks.IDS[id]+" "+n+" "+hit+"/"+all);
            }
        }
        assert weak.isEmpty():"hits go to the wrong part: "+weak;
    }
    private static double area(float[] v,int i){
        double ux=v[i+18]-v[i],uy=v[i+19]-v[i+1],uz=v[i+20]-v[i+2],wx=v[i+27]-v[i+9],wy=v[i+28]-v[i+10],wz=v[i+29]-v[i+11];
        return Math.sqrt(Math.pow(uy*wz-uz*wy,2)+Math.pow(uz*wx-ux*wz,2)+Math.pow(ux*wy-uy*wx,2))/2;
    }
}
