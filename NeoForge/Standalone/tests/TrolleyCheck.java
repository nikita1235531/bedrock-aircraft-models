package flightblocks;

import java.io.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.world.phys.Vec3;

final class TrolleyCheck {
    static void run() throws Exception{
        var fits=new java.util.HashSet<CartFit>();
        for(var w:Weapon.values()){
            var fit=CartFit.of(w);
            assert fits.add(fit);
            assert fit.height()>.6&&fit.scale()>0;
            try(var stream=new DataInputStream(new GZIPInputStream(TrolleyCheck.class.getResourceAsStream(
                    "/assets/flightblocks/trolley/"+w.id+".mesh")))){
                assert stream.readInt()==5;
                for(int n=0;n<5;n++){
                    assert stream.readUTF().startsWith(n==0?"frame":"wheel_");
                    stream.readUTF();
                    stream.skipNBytes(16);
                    int count=stream.readInt();
                    assert count>0&&count%4==0;
                    stream.skipNBytes(36L*count);
                }
                assert stream.read()==-1;
            }
            Vec3 rest=new Vec3(0,0,CartPush.distance(w));
            assert CartPush.step(rest,Vec3.ZERO,0,w).length()<.001;
            assert CartPush.step(rest,new Vec3(0,0,.2),0,w).z>0;
            assert CartPush.step(rest,new Vec3(0,0,-.2),0,w).z<0;
            assert CartPush.step(rest,Vec3.ZERO,90,w).x<0;
            assert CartPush.step(rest,Vec3.ZERO,180,w).length()<.29;
        }
        System.out.println(fits.size()+" distinct trolley profiles, wheel meshes, push, reverse and steering OK");
    }
}
