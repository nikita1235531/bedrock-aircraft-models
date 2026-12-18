package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Point-mass model for assisted flight. Angles here are nose up, right bank positive. */
final class FlightForces {
    static Vec3 nose(double yaw,double elevation){
        double y=Math.toRadians(yaw),p=Math.toRadians(elevation);
        return new Vec3(-Math.sin(y)*Math.cos(p),Math.sin(p),Math.cos(y)*Math.cos(p));
    }

    static double liftCurve(double alpha){
        // Blend attached flow into a stalled flat plate at high incidence.
        double blend=Math.clamp((Math.abs(alpha)-.29)/.35,0,1);
        blend=blend*blend*(3-2*blend);
        double attached=Math.clamp(.015+.125*alpha,-.049,.057);
        return attached*(1-blend)+.024*Math.sin(2*alpha)*blend;
    }

    static Vec3 step(Aerobatics type,Vec3 v,double yaw,double elevation,double bank,
                     double throttle,double surface,double gravity){
        return step(Maneuver.Controls.defaults(type), v, yaw, elevation, bank, throttle, surface, gravity);
    }

    static Vec3 step(Maneuver.Controls controls, Vec3 v, double yaw, double elevation, double bank,
                     double throttle, double surface, double gravity) {
        double b=Math.toRadians(bank);
        var forward=nose(yaw,elevation);
        var up=nose(yaw,elevation+90).scale(Math.cos(b)).add(nose(yaw+90,0).scale(Math.sin(b)));
        var span=up.cross(forward);
        double power=Math.clamp(throttle,0,3);
        // Match SBW Aircraft thrust per tick. The caller integrates gravity only once.
        double thrust = .047 * power * controls.speedRate();
        var external=forward.scale(thrust).add(0,-gravity,0);
        // Split the force update around the turn. Lift rotates velocity without doing work.
        for(int i=0;i<4;i++){
            v=v.add(external.scale(.125));
            double along=v.dot(forward),normal=v.dot(up),lateral=v.dot(span);
            double alpha=Math.atan2(-normal,along);
            double speed=Math.hypot(along,normal);
            double cl=liftCurve(alpha)*controls.lift()*surface;
            double sin=Math.sin(alpha);
            double cd=(controls.resistance()/.75)*(.0055+.048*sin*sin+1.6*cl*cl+.006*(1-surface));
            double turn=Math.clamp(cl*speed,-.22/Math.max(speed,.01),.22/Math.max(speed,.01))*.25;
            double speedAfter=speed/(1+.25*cd*speed);
            double sideAfter=lateral/(1+.25*.055*Math.abs(lateral));
            v=forward.scale(speedAfter*Math.cos(turn-alpha))
                .add(up.scale(speedAfter*Math.sin(turn-alpha))).add(span.scale(sideAfter))
                .add(external.scale(.125));
        }
        return v;
    }
}
