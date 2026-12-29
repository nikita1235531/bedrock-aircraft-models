package flightblocks;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** Check the packed cabin cushions and the full head, including the hat layer. */
public final class CockpitSeatTest {
    record Point(float x,float y,float z) {}
    static List<Point[]> faces(String file, boolean cabin) throws IOException {
        var result=new ArrayList<Point[]>();
        var stream=CockpitSeatTest.class.getResourceAsStream("/assets/flightblocks/aircraft/"+file+".mesh");
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)))){
            for(int i=in.readInt();i>0;i--){
                var name=in.readUTF();
                in.readUTF();
                in.skipNBytes(12);
                int material=in.readInt(),count=in.readInt();
                if(cabin?!name.startsWith("pilot_seat")&&!name.startsWith("inner_seat"):material!=1&&material!=JetRenderer.PANE_MATERIAL&&!name.startsWith("glazing")){
                    in.skipNBytes(36L*count);
                    continue;
                }
                for(int f=0;f<count;f+=4){
                    var quad=new Point[4];
                    for(int j=0;j<4;j++){
                        quad[j]=new Point(in.readFloat(),in.readFloat(),in.readFloat());
                        in.skipNBytes(24);
                    }
                    result.add(quad);
                }
            }
        }
        return result;
    }

    static double height(Point a,Point b,Point c,double x,double z){
        double dx=b.x-a.x,dz=b.z-a.z,ex=c.x-a.x,ez=c.z-a.z,det=dx*ez-dz*ex;
        if(Math.abs(det)<1e-9)return Double.POSITIVE_INFINITY;
        double u=((x-a.x)*ez-(z-a.z)*ex)/det,v=(dx*(z-a.z)-dz*(x-a.x))/det;
        if(u<-.00001||v<-.00001||u+v>1.00001)return Double.POSITIVE_INFINITY;
        return a.y+u*(b.y-a.y)+v*(c.y-a.y);
    }
    static double height(Point[] q,double x,double z){
        return Math.min(height(q[0],q[1],q[2],x,z),height(q[0],q[2],q[3],x,z));
    }
    public static void main(String[] args) throws IOException {
        String[] ids={"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34","rafale_c","f16c","f22"};
        int checked=0;
        for(int v=0;v<ids.length;v++){
            String id=ids[v];
            var cabin=faces(MotionTable.of(v)!=null?id.replace("_ua",""):"cab_"+id,true);
            var glass=faces(id.replace("_ua",""),false);
            int count=v==2||v==3||v==4||v==6?2:1;
            for(int i=0;i<count;i++){
                var seat=CockpitSeat.of(v,i!=0);
                if(i>0)assert !seat.equals(CockpitSeat.of(v,false)):id;
                double pixel=seat.scale()/16;
                for(int side:new int[]{-1,1}){
                    double thigh=seat.neckY()-14*pixel;
                    assert cabin.stream().anyMatch(q->Math.abs(height(q,seat.x()+side*2*pixel,seat.torsoZ()-.03)-thigh)<.001):id+" cushion "+i;
                }
                double top=seat.neckY()+8.5*pixel;
                for(int u=-4;u<=4;u++)for(int w=-4;w<=4;w++){
                    double x=seat.x()+u*4.5/4*pixel;
                    double z=seat.torsoZ()+(CockpitSeat.HEAD_Z_PIXELS+w*4.5/4)*pixel;
                    double roof=Double.POSITIVE_INFINITY;
                    for(var q:glass)roof=Math.min(roof,height(q,x,z));
                    assert Double.isFinite(roof)&&roof>top+.01:id+" head clearance "+(roof-top);
                }
                checked++;
            }
        }
        System.out.println(checked+" seating positions checked against cabin and canopy geometry");
    }
}
