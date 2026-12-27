package flightblocks;

import java.util.Arrays;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class TrailingEdgeTest {
    private int left,right,spoilers;

    void check(int id,String name,float[] vertices){
        if(name.startsWith("move_fb_sweep_")){
            var panels=FencerSpoilers.panels(vertices);
            assert panels.size()==2:name;
            for(var p:panels)checkAxis(p);
            spoilers+=panels.size();
            return;
        }
        float[] xyz=new float[vertices.length/3];
        for(int i=0;i<vertices.length;i+=9)System.arraycopy(vertices,i,xyz,i/3,3);
        var client=TrailingEdge.bind(name,vertices,9);
        var server=TrailingEdge.bind(name,xyz,3);
        assert client.size()==server.size()&&client.size()>1:name;
        assert client.getFirst().key().equals(name)&&client.getFirst().vertices().length==0;
        int offset=0;
        for(int i=1;i<client.size();i++){
            var p=client.get(i);
            var h=p.hinge();
            assert h.equals(server.get(i).hinge()):name;
            assert p.key().equals(server.get(i).key());
            int end=offset+p.vertices().length;
            assert Arrays.equals(vertices,offset,end,p.vertices(),0,end-offset);
            assert Arrays.equals(xyz,offset/3,end/3,server.get(i).vertices(),0,(end-offset)/3);
            offset=end;
            checkAxis(p);
            boolean l=name.endsWith("_l");
            if(l)left++;else right++;
            assert (h.x()<0)==l;
            assert h.radians(id,0,0,0,0,0,100)==0;
            float down=h.radians(id,l?1:-1,0,0,0,0,100);
            float up=h.radians(id,l?-1:1,0,0,0,0,100);
            float land=h.radians(id,0,0,1,0,0,100);
            float pitch=h.radians(id,0,1,0,0,0,100);
            assert (pitch>0)==(id==FlightBlocks.RAFALE);
            long jam=WingDamage.hit(0,l?1:4,75);
            assert h.radians(id,1,1,1,0,jam,100)==0;
            switch(id){
                case 0,1 -> {
                    if(h.span()<3.06f)assert down==0&&up==0&&degrees(land,25);
                    else assert degrees(down,15)&&degrees(up,-25)&&land==0;
                }
                case 2,3 -> {
                    assert down==0&&up==0&&degrees(land,34);
                    assert h.radians(id,0,0,1,0,0,400)==0;
                }
                case 5 -> {
                    assert h.radians(id,1,0,1,1,0,100)==0;
                    if(h.span()<5.34f)assert up==0&&down==0&&degrees(land,28);
                    else assert up<0&&down>0&&degrees(land,9);
                }
                case FlightBlocks.F16C -> {
                    if(h.span()<3.82f)assert down>0&&up<0&&land>0;
                    else assert down==0&&up==0&&land==0;
                }
                case FlightBlocks.RAFALE -> {assert up<0&&down>0&&(land>0)==(h.span()<2.81f);}
                case FlightBlocks.F22 -> {assert up<0&&down>0&&(land>0)==(h.span()<4.02f);}
                default -> {assert down>0&&up<0&&land>0;}
            }
        }
        assert offset==vertices.length;
    }

    private static boolean degrees(float radians,int expected){
        return Math.abs(Math.toDegrees(radians)-expected)<1e-5;
    }

    private static void checkAxis(TrailingEdge.Piece piece){
        var h=piece.hinge();
        float[] v=piece.vertices();
        assert h.ax()>0&&Math.abs(h.ax()*h.ax()+h.ay()*h.ay()+h.az()*h.az()-1)<1e-6;
        // Locate both ends independently using the front edge at each station.
        int a=0,b=0;
        for(int i=9;i<v.length;i+=9)if(v[i]!=v[0])b=i;
        assert b!=0;
        for(int i=0;i<v.length;i+=9){
            assert v[i]==v[a]||v[i]==v[b];
            if(v[i]==v[a]&&v[i+2]<v[a+2])a=i;
            if(v[i]==v[b]&&v[i+2]<v[b+2])b=i;
        }
        for(int i:new int[]{a,b}){
            var end=new Vector3f(v[i],v[i+1],v[i+2]).sub(h.x(),h.y(),h.z());
            var rotation=new Quaternionf().rotationAxis(.75f,h.ax(),h.ay(),h.az());
            assert rotation.transform(new Vector3f(end)).distance(end)<1e-5f:piece.key();
        }
    }

    void finish(int id){
        int expected=switch(id){
            case 6,FlightBlocks.RAFALE -> 6;
            case FlightBlocks.F22 -> 4;
            default -> 5;
        };
        assert left==right&&left==expected;
        assert spoilers==((id==2||id==3)?4:0);
        if(spoilers>0){
            assert FencerSpoilers.angle(0,1,0,0,0)==0;
            assert FencerSpoilers.angle(100,0,1,0,0)==0;
            assert FencerSpoilers.angle(100,0,1,1,0)<0;
            assert FencerSpoilers.angle(100,0,1,1,WingDamage.hit(0,4,75))==0;
            assert degrees(FencerSpoilers.angle(100,1,0,0,0),-43);
            assert FencerSpoilers.angle(400,1,1,1,0)==0;
        }
        System.out.printf("%s wing hinges: %d + %d, spoilers: %d%n",FlightBlocks.IDS[id],left,right,spoilers);
    }
}
