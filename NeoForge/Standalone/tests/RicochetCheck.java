package flightblocks;

import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** Shells skip at shallow angles, on hard ground more than on soft, and never gain speed or go into the ground. */
final class RicochetCheck {
    private static double share(Ricochet.Surface s,double degrees,Random rng){
        double a=Math.toRadians(degrees);
        Vec3 up=new Vec3(0,1,0),v=new Vec3(Math.cos(a)*24,-Math.sin(a)*24,0);
        int skips=0;
        for(int i=0;i<4000;i++){
            Vec3 out=Ricochet.bounce(s,v,up,rng::nextDouble);
            if(out==null)continue;
            skips++;
            assert out.y>0:s+" into the ground "+out;
            assert out.length()<v.length()*.85&&out.length()>=Ricochet.SPENT:s+" speed "+out.length();
            assert out.x>0:s+" turns back";
            // It leaves flatter than, or about as steep as, it came.
            assert Ricochet.angle(out,up)<degrees+9:s+" "+degrees+" leaves at "+Ricochet.angle(out,up);
        }
        return skips/4000.;
    }
    static void run(){
        var rng=new Random(9);
        for(var s:Ricochet.Surface.values()){
            double flat=share(s,3,rng),half=share(s,s.limit*.7,rng),steep=share(s,s.limit+2,rng);
            assert flat>.7&&half<flat&&half>.2&&steep==0:s+" "+flat+" "+half+" "+steep;
        }
        assert share(Ricochet.Surface.STONE,18,rng)>.3&&share(Ricochet.Surface.EARTH,18,rng)==0&&share(Ricochet.Surface.WATER,12,rng)==0;
        for(int id=0;id<FlightBlocks.IDS.length;id++){
            var gun=Shells.Gun.of(id);
            double seconds=Cannon.capacity(id)/gun.rate/20;
            assert seconds>2.5&&seconds<9.5:FlightBlocks.IDS[id]+" fires for "+seconds;
        }
        System.out.println("ricochet checks passed");
    }
}
