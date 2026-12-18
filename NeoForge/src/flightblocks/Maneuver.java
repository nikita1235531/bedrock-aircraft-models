package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Server-side flight assist. Commands angular accelerations, never a path or exit speed. */
final class Maneuver {
    enum Kind {
        COBRA("cobra",.8), KULBIT("kulbit",1.1), REVERSAL("reversal",1.1);
        final String key;
        final double minimum;
        Kind(String key,double minimum){this.key=key;this.minimum=minimum;}
        boolean accepts(double speed,float bank,float elevation){
            return speed>=minimum && speed<=4.2 && Math.abs(bank)<=25 && Math.abs(elevation)<=20;
        }
    }

    record Controls(double pitch, double roll, double yaw, double lift, double speedRate, double resistance) {
        static Controls defaults(Aerobatics type) {
            return new Controls(type.pitch, type.roll, type.yaw, type.lift, type.thrust, type.drag * .75);
        }
    }

    private final Controls controls;
    private final Aerobatics type;
    private final Kind kind;
    private final double heading,side;
    private double pitchRate,rollRate,yawRate;
    double elevation,bank,yaw;
    int ticks;
    private static final double TURN_ANGLE = 132;
    boolean recovering,done;

    Maneuver(Aerobatics type,Kind kind,double yaw,double elevation,double bank){
        this(type, kind, yaw, elevation, bank, Controls.defaults(type));
    }

    Maneuver(Aerobatics type, Kind kind, double yaw, double elevation, double bank, Controls controls) {
        this.controls = controls;
        this.type=type;
        this.kind=kind;
        heading=this.yaw=yaw;
        this.elevation=elevation;
        this.bank=bank;
        side=bank<0?-1:1;
    }

    private static double rate(double current,double error,double limit,double torque){
        // Brake before reaching the target. Angular momentum carries through each phase.
        double demand=Math.copySign(Math.min(Math.abs(error)*.32,
                Math.min(limit,Math.sqrt(Math.abs(error)*1.45*torque))),error);
        return current+Math.clamp(demand-current,-torque,torque);
    }

    Vec3 advance(Vec3 v,double throttle,double surface,double tail,double gravity){
        ticks++;
        double speed=v.length();
        double flow=Math.clamp(speed*speed*.27,0,1.15);
        double jet=Math.clamp(throttle,0,1.5);
        // Control surfaces lose effectiveness as flow separates. Retain angular inertia.
        double alignment = v.normalize().dot(FlightForces.nose(yaw, elevation));
        double attached = Math.clamp(alignment, 0, 1);
        double authority = .72 * flow * (.55 + .45 * attached) + .58 * jet;
        double pitchTorque=1.6*controls.pitch*tail*authority;
        double rollTorque=2.3*controls.roll*surface*authority;
        double targetBank=0,targetYaw=heading,targetPitch;
        if(kind==Kind.COBRA){
            if(elevation>=type.peak-2 || (pitchRate>0 && elevation>80 && speed<.65))recovering=true;
            targetPitch=recovering?0:type.peak;
        }else if(kind==Kind.KULBIT){
            targetPitch=360;
        }else{
            // Roll out before reaching the exit heading so angular inertia can decay.
            double remaining = TURN_ANGLE - side * (yaw - heading);
            double turn = Math.clamp(remaining / 20, 0, 1);
            targetBank = side * 60 * turn;
            targetPitch = Math.clamp(1 - 20 * v.y, -6, 16) * turn;
            double bankGain = Math.clamp(side * bank / 50, 0, 1);
            double turnRate = Math.toDegrees(gravity * Math.tan(Math.toRadians(60)) / Math.max(speed, 1));
            double lead = Math.min(remaining, turnRate * bankGain / .32);
            targetYaw = yaw + side * lead;
            if (remaining < 1 || ticks >= 90) {
                recovering = true;
                targetBank = 0;
                targetPitch = 0;
                targetYaw = heading + side * TURN_ANGLE;
            }
        }
        double maxPitch=8.5*controls.pitch*Math.min(1,.55+.55*authority);
        pitchRate=rate(pitchRate,targetPitch-elevation,maxPitch,pitchTorque);
        rollRate=rate(rollRate,targetBank-bank,11*controls.roll,rollTorque);
        yawRate=rate(yawRate,targetYaw-yaw,4*controls.yaw,.9*controls.yaw*authority*tail);
        Vec3 result=FlightForces.step(controls,v,yaw+yawRate*.5,elevation+pitchRate*.5,
                bank+rollRate*.5,throttle,surface,gravity);
        if (kind == Kind.REVERSAL) {
            double lateralLoad = Math.sin(Math.toRadians(bank + rollRate * .5));
            double inducedDrag = .022 * lateralLoad * lateralLoad * controls.resistance;
            result = result.scale(1 / (1 + inducedDrag * speed));
        }
        elevation+=pitchRate;
        bank+=rollRate;
        yaw+=yawRate;
        if(kind==Kind.KULBIT && Math.abs(elevation-targetPitch)<2)recovering=true;
        boolean aligned=Math.abs(targetPitch-elevation)<.7 && Math.abs(pitchRate)<.4
                && Math.abs(targetBank-bank)<1 && Math.abs(targetYaw-yaw)<1;
        done=(recovering && aligned) || ticks>=110;
        return result;
    }

    double gameYaw(){return yaw;}
    double gamePitch(){return -elevation;}
    double gameRoll(){return bank;}
}
