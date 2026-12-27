package flightblocks;

import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** Client presentation only. The server remains authoritative for movement and collisions. */
final class FlightPlayback {
    private final Quaternionf before=new Quaternionf(),current=new Quaternionf();
    private final Vector3d target=new Vector3d(),next=new Vector3d();
    private boolean started;
    private int missed,received,buffered;
    private float oldBank,bank,oldElevator,elevator,oldBrake,brake,oldSpeed,speed;

    private float oldAileron,aileron;

    void aileronStep(float command){
        oldAileron=aileron;
        aileron+=Math.clamp(command-aileron,-.20f,.20f);
        if(command==0 && Math.abs(aileron)<.001f)aileron=0;
    }
    float rollInput(float t){return oldAileron+(aileron-oldAileron)*t;}
    float aileronAngle(int side,float t){
        return side*.30f*rollInput(t);
    }

    void receive(double x,double y,double z){
        target.set(x,y,z);
        received++;
    }

    Vector3d position(double x,double y,double z,Vector3f velocity){
        next.set(x,y,z);
        // Keep a one-tick buffer. Bridge short gaps instead of alternating between a
        // stationary frame and a catch-up jump. Stop predicting on a lost connection.
        if(received==0){
            if(buffered>0)buffered--;
            else missed++;
            if(started && missed<=2 && velocity.lengthSquared()>.01f)
                next.add(velocity.x,velocity.y,velocity.z);
            return next;
        }
        // After a slow frame Minecraft can deliver several movement packets before
        // running the matching client ticks. Account for travel already predicted.
        buffered=Math.clamp(received-1-missed,0,8);
        received=0;
        double dx0=target.x-x-buffered*velocity.x,dy0=target.y-y-buffered*velocity.y,dz0=target.z-z-buffered*velocity.z;
        if(dx0*dx0+dy0*dy0+dz0*dz0>24*24){
            missed=buffered=0;
            return next.set(target);
        }
        if(buffered>0)target.set(x+dx0,y+dy0,z+dz0);
        if(!started)return next.set(target).sub(velocity.x,velocity.y,velocity.z);
        missed=0;
        double speed=velocity.length();
        if(speed<.15){
            double distance=next.distance(target);
            return next.lerp(target,Math.min(.5,.32/Math.max(.001,distance)));
        }
        // The current velocity is the displacement from the previous server sample.
        // Follow turns immediately; spread small timing errors over multiple ticks.
        double dx=target.x-x-2*velocity.x,dy=target.y-y-2*velocity.y,dz=target.z-z-2*velocity.z;
        double error=Math.sqrt(dx*dx+dy*dy+dz*dz);
        // Cap correction per frame even at 500 km/h when a packet arrives early.
        double gain=Math.min(.25,Math.min(.135,.02+.018*speed)/Math.max(error,1e-6));
        return next.add(velocity.x+gain*dx,velocity.y+gain*dy,velocity.z+gain*dz);
    }

    void update(Quaternionf attitude,Vector3f controls,float airspeed){
        if(!started){
            current.set(attitude);
            bank=controls.x;
            elevator=controls.y;
            brake=controls.z;
            speed=airspeed;
            started=true;
        }
        before.set(current);
        // Interpolate between ticks at render time. Only soften batched attitude jumps.
        float dot=Math.abs(current.dot(attitude));
        if(dot>.995f)current.set(attitude);
        else current.slerp(attitude,.64f).normalize();
        oldBank=bank;oldElevator=elevator;oldBrake=brake;oldSpeed=speed;
        // Batched packets can contain several ticks of surface travel.
        bank+=Math.clamp(.6f*(controls.x-bank),-.145f,.145f);
        elevator+=Math.clamp(controls.y-elevator,-.145f,.145f);
        brake=Airbrake.step(brake,controls.z);
        speed+=.55f*(airspeed-speed);
    }

    Quaternionf rotation(float t){return before.slerp(current,t,new Quaternionf());}
    float bank(float t){return oldBank+(bank-oldBank)*t;}
    float elevator(float t){return oldElevator+(elevator-oldElevator)*t;}
    float brake(float t){return oldBrake+(brake-oldBrake)*t;}
    float speed(float t){return oldSpeed+(speed-oldSpeed)*t;}
}