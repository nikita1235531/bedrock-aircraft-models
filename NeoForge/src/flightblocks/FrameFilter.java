package flightblocks;
import net.minecraft.world.phys.Vec3;

/** Screen-space presentation only. The server entity remains untouched. */
final class FrameFilter {
    private Vec3 previous,display;
    Vec3 direction=Vec3.ZERO;
    void reset(){previous=display=null;direction=Vec3.ZERO;}
    Vec3 sample(Vec3 raw,double dt){
        if(previous==null || raw.distanceToSqr(previous)>400 || dt>.18){
            previous=display=raw;direction=Vec3.ZERO;
            return raw;
        }
        Vec3 step=raw.subtract(previous);
        if(step.lengthSqr()>1e-8){
            Vec3 u=step.normalize();
            direction=direction.lengthSqr()<1e-6?u:direction.lerp(u,1-Math.exp(-9*dt));
        }
        previous=raw;
        display=display.lerp(raw,1-Math.exp(-18*dt));
        return display;
    }
}
