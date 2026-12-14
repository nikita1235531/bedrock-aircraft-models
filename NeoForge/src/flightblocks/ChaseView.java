package flightblocks;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.Vec2;

/** Interpolate the boom in polar coordinates so opposite views never cross the model. */
final class ChaseView {
    static Vec3 trailing(Vec3 front,double tilt) {
        double elevation=.225-tilt;
        return front.scale(-10*Math.cos(elevation)).add(0,10*Math.sin(elevation),0);
    }

    static Vec3 blend(Vec3 from, Vec3 to, double weight) {
        if (from == null || weight >= 1) return to;
        double yaw = Math.atan2(from.x, from.z);
        double turn = Math.atan2(to.x, to.z) - yaw;
        yaw += weight * Math.atan2(Math.sin(turn), Math.cos(turn));
        double elevation = elevation(from);
        elevation += (elevation(to) - elevation) * weight;
        double radius = from.length() + (to.length() - from.length()) * weight;
        double span = radius * Math.cos(elevation);
        return new Vec3(span * Math.sin(yaw), radius * Math.sin(elevation), span * Math.cos(yaw));
    }

    private static double elevation(Vec3 v) {
        return Math.atan2(v.y, Math.hypot(v.x, v.z));
    }

    static Vec2 aim(Vec3 eye, Vec3 target, Vec2 previous) {
        Vec3 delta = target.subtract(eye);
        if (delta.lengthSqr() < 1e-8) return previous;
        double yaw = Math.toDegrees(Math.atan2(-delta.x, delta.z));
        return new Vec2((float)(previous.x + LookMotion.wrap(yaw - previous.x)),
                (float)-Math.toDegrees(elevation(delta)));
    }
}
