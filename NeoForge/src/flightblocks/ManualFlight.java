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
        double authority=.24+.76*flow;
        double maxPitch=Math.min(4.4*type.pitch,
                Math.toDegrees(6.6*Math.max(.015,gravity)/Math.max(speed,.5)));
        double bankInput=Math.clamp(x*.25+keys,-1.,1.);
        double elevator=Math.clamp(y*.28,-1.,1.);
        double targetRoll=bankInput*7.8*type.roll*authority;
        rollRate+=(targetRoll-rollRate)*(.26*type.response);
        pitchRate+=(elevator*maxPitch*authority-pitchRate)*(.32*type.response);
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

    Vec3 follow(Vec3 velocity,float control){
        double speed=velocity.length();
        if(speed<.35 || control<=0)return velocity;
        Vec3 direction=velocity.scale(1/speed);
        Vec3 desired=new Vec3(nose.x,nose.y,nose.z);
        // Keep the engine's speed and leave stalled or backwards flight to SBW.
        double coupling=Math.clamp((speed-.35)*.6,0.,.42)*control
                *Math.clamp((direction.dot(desired)-.35)*2,0.,1.);
        return direction.lerp(desired,coupling).normalize().scale(speed);
    }
}
