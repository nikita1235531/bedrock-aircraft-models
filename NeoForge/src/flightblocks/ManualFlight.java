package flightblocks;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Integrate pilot inputs about aircraft axes. Minecraft stores the resulting pose as Y-X-Z. */
final class ManualFlight {
    float yaw,pitch,roll;
    private double rollRate,pitchRate;
    private final Quaterniond pose=new Quaterniond();
    private final Vector3d nose=new Vector3d(),up=new Vector3d();

    void reset(){rollRate=pitchRate=0;}

    void step(float yaw0,float pitch0,float roll0,float x,float y,float keys,
              float turn,double speed,double gravity,Aerobatics type){
        double flow=Math.clamp((speed-.25)/1.1,0.,1.);
        double authority=.55+.45*flow;
        double maxPitch=Math.min(5.1*type.pitch,
                Math.toDegrees(5.8*Math.max(.015,gravity)/Math.max(speed,.5)));
        double bankInput=Math.clamp(x*.25+keys,-1.,1.);
        double elevator=Math.clamp(y*.28,-1.,1.);
        double targetRoll=bankInput*7.8*type.roll*authority;
        rollRate+=(targetRoll-rollRate)*(.19*type.response);
        pitchRate+=(elevator*maxPitch*authority-pitchRate)*(.22*type.response);
        if(Math.abs(rollRate)<.001)rollRate=0;
        if(Math.abs(pitchRate)<.001)pitchRate=0;
        // A bank turns the flight path. A held elevator continues through vertical.
        pose.rotationYXZ(-Math.toRadians(yaw0+turn),Math.toRadians(pitch0),Math.toRadians(roll0))
            .rotateZ(Math.toRadians(rollRate)).rotateX(Math.toRadians(pitchRate));
        pose.transformPositiveZ(nose);
        pose.transformPositiveY(up);
        double horizontal=Math.hypot(nose.x,nose.z);
        double heading=horizontal<1e-7?Math.toRadians(yaw0):Math.atan2(-nose.x,nose.z);
        yaw=(float)(yaw0+Math.IEEEremainder(Math.toDegrees(heading)-yaw0,360));
        pitch=(float)Math.toDegrees(Math.atan2(-nose.y,horizontal));
        double lateral=up.x*Math.cos(heading)+up.z*Math.sin(heading);
        double vertical=up.y*horizontal-nose.y*(-up.x*Math.sin(heading)+up.z*Math.cos(heading));
        roll=(float)Math.toDegrees(Math.atan2(-lateral,vertical));
    }

    /** One 20 Hz arcade step. Nose and velocity can diverge during a stall. */
    Vec3 advance(Vec3 incoming,float power,boolean brake,double gravity,double minimum,
                 float control,Aerobatics type){
        double speed=incoming.length();
        Vec3 forward=new Vec3(nose.x,nose.y,nose.z);
        Vec3 path=speed<1e-6?forward:incoming.scale(1/speed);
        double alignment=Math.clamp(path.dot(forward),-1.,1.);
        double flow=Math.clamp((speed-minimum*.55)/(minimum*1.35),0.,1.);
        double attached=flow*Math.clamp((alignment-.15)/.75,0.,1.);
        double response=attached*(.105+.065*control)*type.lift;
        Vec3 steered=path.lerp(forward,response).normalize();
        double drag=.0025+.00145*speed+.013*(1-alignment)*type.drag+(brake?.014:0);
        double drive=.074*Throttle.limit(power)*type.thrust+.021*Throttle.burner(power);
        // Only counter gravity perpendicular to travel. Climbing costs speed.
        double bank=Math.sin(Math.toRadians(roll));
        double support=attached*(1-.65*bank*bank);
        Vec3 lift=new Vec3(0,1,0).subtract(steered.scale(steered.y)).scale(gravity*support);
        return steered.scale(speed*(1-drag)).add(forward.scale(drive)).add(lift).add(0,-gravity,0);
    }
}
