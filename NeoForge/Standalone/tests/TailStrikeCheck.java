package flightblocks;

import java.util.List;
import org.joml.Quaterniond;
import net.minecraft.world.phys.*;

/** The nose may only rise on the runway as far as the tail allows. */
final class TailStrikeCheck {
    static double limit(int id,double y){
        var runway=List.of(new AABB(-60,-1,-60,60,0,60));
        double free=0;
        for(double angle=1;angle<=20;angle+=.25){
            var s=new BlockStrike.State(id,1,0,130,0,0,0,0,0,0,-1);
            var pose=new Quaterniond().rotationYXZ(Math.PI,Math.toRadians(angle),0);
            var hits=BlockStrike.sweep(s,pose,new Vec3(0,y,0),new Vec3(0,1e-4,.01),runway,.0,1);
            if(!hits.isEmpty())break;
            free=angle;
        }
        return free;
    }
    static void run(){
        for(int id=0;id<FlightBlocks.IDS.length;id++){
            double tail=FlightProfile.of(id).tail();
            if(Boolean.getBoolean("tail"))System.out.printf("%s tail %.1f limits %.2f %.2f%n",FlightBlocks.IDS[id],tail,limit(id,0),limit(id,.3));
            assert tail<limit(id,0)&&tail+5*.3<limit(id,.3):FlightBlocks.IDS[id]+" scrapes its tail";
        }
    }
}
