package flightblocks;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import net.minecraft.world.phys.Vec3;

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
                var pose=Mount.seated(Mount.craft(v),i,0);
                Vec3 eye=Mount.eyes(pose),wanted=Frame.eye(v,i>0);
                assert eye.distanceTo(wanted)<.06:id+" eyes "+eye+" instead of "+wanted;
                double pixel=Mount.PIXEL*pose.scale(),thigh=pose.hip().y-2*pixel;
                for(int side:new int[]{-1,1}){
                    double x=pose.hip().x+side*2*pixel,z=pose.hip().z-.05;
                    double gap=cabin.stream().mapToDouble(q->height(q,x,z)).filter(Double::isFinite).map(h->thigh-h).filter(h->h>-.06).min().orElse(9);
                    assert gap<.08:id+" cushion "+i+" "+gap;
                }
                // The hood closes over him: head and hat stay below the glass.
                var head=Body.parts(pose,0,0,false).stream().filter(q->q.name().equals("head")).findFirst().orElseThrow();
                for(int u=-4;u<=4;u++)for(int w=-4;w<=4;w++){
                    Vec3 at=head.top().add(head.side().scale(u/4.*(head.w()/2+.5*pixel))).add(head.front().scale(w/4.*(head.d()/2+.5*pixel)));
                    double roof=Double.POSITIVE_INFINITY;
                    for(var q:glass)roof=Math.min(roof,height(q,at.x,at.z));
                    assert Double.isFinite(roof)&&roof>at.y+.4*pixel:id+" head clearance "+(roof-at.y);
                }
                checked++;
            }
        }
        System.out.println(checked+" seating positions checked against cabin and canopy geometry");
    }
}
