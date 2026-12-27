package flightblocks;

import net.minecraft.world.phys.Vec3;

final class FleetArcCheck {
    static void run(){
        Vec3 start=new Vec3(7,172,-11);
        for(Vec3 offset:new Vec3[]{new Vec3(64,-2,0),new Vec3(0,-130,0),new Vec3(0,100,0),new Vec3(0,0,128)}){
            Vec3 p=start;
            Vec3 goal=start.add(offset);
            for(int i=1;i<=FleetArc.TICKS;i++){
                Vec3 next=FleetArc.point(start,goal,(double)i/FleetArc.TICKS);
                if(next.distanceTo(p)>3.9||next.y>start.y+200)throw new AssertionError(next);
                if(i==FleetArc.TICKS/2&&(next.y!=start.y+200||Math.abs(next.x-start.x-offset.x/2)>1e-6))
                    throw new AssertionError(next);
                if(i<=FleetArc.TICKS/2?next.y<p.y:next.y>p.y)throw new AssertionError(next);
                p=next;
            }
            if(p.distanceToSqr(goal)>1e-8)throw new AssertionError(p);
        }
    }
}
