package flightblocks;

import java.util.function.DoubleSupplier;
import net.minecraft.world.phys.Vec3;

/**
 * What a shell does when it meets the ground. A shallow hit skips off and flies on, slower and a little astray, a steep one
 * goes in. Hard ground throws shells off at steeper angles than soft ground, water only at very flat ones.
 */
final class Ricochet {
    /** limit: steepest angle to the surface that still skips, degrees. keep: speed left along it. lift: speed left away from it. */
    enum Surface {
        METAL(32,.74,.44),STONE(25,.62,.36),EARTH(15,.42,.20),WOOD(11,.36,.16),SOFT(6,.30,.08),GLASS(9,.50,.20),WATER(10,.58,.26);
        final double limit,keep,lift;
        Surface(double limit,double keep,double lift){this.limit=limit;this.keep=keep;this.lift=lift;}
    }
    static final int MOST=3;
    /** Slower than this, in blocks per tick, a shell stays where it is. */
    static final double SPENT=4;

    static double angle(Vec3 v,Vec3 normal){return Math.toDegrees(Math.asin(Math.min(1,Math.abs(v.normalize().dot(normal)))));}
    static double chance(Surface s,double angle){return Math.clamp((1-angle/s.limit)*1.7,0.,.96);}
    /** Velocity after the skip, null when the shell stays in the ground. */
    static Vec3 bounce(Surface s,Vec3 v,Vec3 normal,DoubleSupplier random){
        double angle=angle(v,normal),into=v.dot(normal);
        if(into>=0||random.getAsDouble()>=chance(s,angle))return null;
        Vec3 along=v.subtract(normal.scale(into));
        double speed=v.length(),wild=speed*s.keep*(.02+.06*angle/s.limit);
        Vec3 out=along.scale(s.keep*(1-.35*angle/s.limit)).add(normal.scale(-into*s.lift+speed*s.keep*.015))
            .add((random.getAsDouble()-.5)*wild,(random.getAsDouble()-.5)*wild,(random.getAsDouble()-.5)*wild);
        double away=out.dot(normal);
        if(away<speed*.01)out=out.add(normal.scale(speed*.01-away));
        return out.length()<SPENT?null:out;
    }
}
