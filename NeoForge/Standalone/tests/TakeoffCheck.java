package flightblocks;

import java.util.List;
import net.minecraft.world.phys.*;
import org.joml.Quaterniond;

/** Full burner and the stick pulled as far as it goes: nothing but the wheels may touch the strip. */
final class TakeoffCheck {
    static void run(){
        var strip=List.of(new AABB(-60,-1,-60,60,0,60));
        for(int id=0;id<FlightBlocks.IDS.length;id++)for(double pull:new double[]{-.55,-1}){
            var f=new Dynamics(id);
            f.fuel=.6;f.orient(0,0,0);
            double y=0;boolean ground=true;int left=0,wheels=0;
            for(int t=0;t<600&&y<8;t++){
                f.height=y;
                f.step(0,f.velocity.length()*72>f.profile.stallKmh()*1.02?pull:0,1.1,false,1,ground);
                var v=f.velocity;
                left=ground?0:left+1;
                var s=new BlockStrike.State(id,1,0,v.length()*72,0,0,0,1,0,f.aileron(),f.elevator());
                var pose=new Quaterniond().rotationYXZ(Math.PI,-Math.toRadians(f.pitch),0);
                double support=ground||v.y<=0?y:LandingGear.leaving(1,v.y,left,y)?0:Double.NEGATIVE_INFINITY;
                // The strip stays below, the speed does not matter for the clearance.
                var step=new Vec3(0,v.y,.01);
                var hits=BlockStrike.sweep(s,pose,new Vec3(0,y,0),step,strip,support,1);
                assert hits.isEmpty():FlightBlocks.IDS[id]+" touches the strip at take-off, height "+y+" pitch "+f.pitch+" "+hits;
                if(!ground&&!BlockStrike.sweep(s,pose,new Vec3(0,y,0),step,strip,Double.NEGATIVE_INFINITY,1).isEmpty())wheels=Math.max(wheels,left);
                y=Math.max(0,y+v.y);ground=y<=0;
            }
            assert y>=8:FlightBlocks.IDS[id]+" does not take off";
            System.out.printf("take-off %s pull %.2f: wheels clear after %d ticks%n",FlightBlocks.IDS[id],-pull,wheels);
        }
    }
}
