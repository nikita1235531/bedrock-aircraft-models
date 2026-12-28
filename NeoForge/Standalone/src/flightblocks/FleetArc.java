package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Arcade animation shared by the vehicle and its preview. */
final class FleetArc {
    static final int RISE=200, TICKS=272;
    static double along(double t){return .5-.5*Math.cos(Math.PI*t);}
    static double arch(double t){return Math.sin(Math.PI*t);}
    static Vec3 point(Vec3 from,Vec3 to,double t){
        if(t<=0)return from;
        if(t>=1)return to;
        Vec3 line=from.lerp(to,along(t));
        double base=t<=.5?from.y:to.y;
        return new Vec3(line.x,base+(from.y+RISE-base)*arch(t),line.z);
    }
}
