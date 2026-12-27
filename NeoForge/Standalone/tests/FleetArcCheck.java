package flightblocks;

import net.minecraft.world.phys.Vec3;

final class FleetArcCheck {
    static void run(){
        Vec3 start=new Vec3(7,172,-11);
        for(Vec3 offset:new Vec3[]{new Vec3(64,-2,0),new Vec3(0,-130,0),new Vec3(0,100,0),new Vec3(0,0,128)}){
            Vec3 p=start;
            Vec3 goal=start.add(offset);
            double top=p.y+FleetArc.RISE;
            for(int i=0;i<40;i++)p=p.add(FleetArc.step(p,goal,top,true));
            if(!p.equals(start.add(0,100,0)))throw new AssertionError(p);
            for(int i=40;i<145&&!p.equals(goal);i++)p=p.add(FleetArc.step(p,goal,top,false));
            if(p.distanceToSqr(goal)>1e-8)throw new AssertionError(p);
        }
    }
}
