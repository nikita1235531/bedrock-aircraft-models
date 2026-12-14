package flightblocks;

import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** Blend around the moving pivot. Keep a single start pose for the entire cut. */
final class ViewTransition {
    private int mode=-1;
    private double start;
    private Vec3 offset,from;
    private Vec2 heading,fromHeading;

    static double ease(double seconds){
        double t=Math.clamp(seconds/.52,0.,1.);
        return t*t*t*(10+t*(6*t-15));
    }
    void reset(){mode=-1;offset=from=null;heading=fromHeading=null;}
    void sample(int next,double seconds,Vec3 target,Vec2 angles){
        if(next!=mode){
            start=seconds;
            from=offset;
            fromHeading=heading;
            mode=next;
        }
        double t=ease(seconds-start);
        offset=from==null?target:ChaseView.blend(from,target,t);
        heading=fromHeading==null?angles:new Vec2(
            (float)(fromHeading.x+LookMotion.wrap(angles.x-fromHeading.x)*t),
            (float)(fromHeading.y+(angles.y-fromHeading.y)*t));
    }
    Vec3 offset(){return offset;}
    Vec2 heading(){return heading;}
}
