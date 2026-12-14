package flightblocks;
import net.minecraft.world.phys.Vec3;

/** Screen-space presentation only. The server entity remains untouched. */
final class FrameFilter {
    private Vec3 previous,display;
    private double reverseTime;
    Vec3 direction=Vec3.ZERO;
    void reset(){previous=display=null;direction=Vec3.ZERO;reverseTime=0;}
    Vec3 sample(Vec3 raw,double dt){
        if(previous==null || raw.distanceToSqr(previous)>400 || dt>.18){
            previous=display=raw;direction=Vec3.ZERO;reverseTime=0;
            return raw;
        }
        Vec3 step=raw.subtract(display);
        if(step.lengthSqr()>1e-8){
            Vec3 u=step.normalize();
            // Ignore short backwards corrections when interpolating network snapshots.
            if(direction.lengthSqr()<1e-6)direction=u;
            else if(step.lengthSqr()>.0004) {
                if(direction.dot(u)<-.55) {
                    reverseTime+=dt;
                    if(reverseTime>.12) {direction=u;reverseTime=0;}
                } else {
                    reverseTime=0;
                    direction=direction.lerp(u,1-Math.exp(-7*dt)).normalize();
                }
            }
        }
        previous=raw;
        display=display.lerp(raw,1-Math.exp(-18*dt));
        return display;
    }
}
