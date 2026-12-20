package flightblocks;

/** Per-aircraft visual state. Times are measured in Minecraft ticks. */
final class FlightMotion {
    private double last = Double.NaN;
    int detail;
    float stickX,stickZ,throttle,steer,flex;

    float aperture(){return 1f+.092f*ease(flame);}
    float doorOpen(){return ease(gear/.2f)*ease((1-gear)/.2f);}
    float legTravel(){return ease((gear-.2f)/.6f);}
    float canopy, gear, sweep, flame;

    float hoodAngle(boolean tandem) {
        return (float)Math.toRadians(tandem ? 34 : 48)*ease(canopy);
    }

    float aileron;
    private double controlTime=Double.NaN;

    // Mirror the pilot axes before the flight controller adds inertia or trim.
    void updateAilerons(double time,boolean left,boolean right,float mouseX){
        double dt=time-controlTime;
        controlTime=time;
        if(dt==0)return;
        if(!(dt>0 && dt<=4)){
            aileron=0;
            return;
        }
        float keys=(right?1:0)-(left?1:0);
        float command=Math.clamp(keys+mouseX*.25f,-1f,1f);
        float change=(command-aileron)*(float)-Math.expm1(-dt*.44);
        float travel=(float)(dt*.20);
        aileron+=Math.clamp(change,-travel,travel);
        if(command==0 && Math.abs(aileron)<.001f)aileron=0;
    }

    float fold,turn,pitch,flaps,brake,compression;
    double wheel;
    private double rollSpeed;

    float wheelAngle(boolean front, boolean su24) {
        double radius = front ? (su24 ? 4.139662 : 4.224) : (su24 ? 5.72339 : 5.84);
        return (float)((-wheel/radius) % (2*Math.PI));
    }
    private double visualTime=Double.NaN;
    private float oldSpeed;
    void animate(double now,boolean ground,boolean folded,float speed,float yawRate,float pitchRate){
        animate(now,ground,folded,speed,yawRate,pitchRate,speed);
    }
    void animate(double now,boolean ground,boolean folded,float speed,float yawRate,float pitchRate,double roll){
        boolean first=Double.isNaN(visualTime)||visualTime>now;
        float dt=first?0:(float)(now-visualTime);
        if(!first && dt==0)return;
        float step=first?100:dt;
        float slowing=first?0:(oldSpeed-speed)/dt;
        oldSpeed=speed;
        visualTime=now;
        fold=approach(fold,folded?1:0,step/38);
        turn=approach(turn,Math.clamp(yawRate/3,-1f,1f),step*.16f);
        pitch=approach(pitch,Math.clamp(pitchRate/3,-1f,1f),step*.15f);
        steer=approach(steer,ground && gear<.06f ? turn*.49f : 0,step*.065f);
        float load=ground || folded ? 0 : Math.clamp(Math.abs(turn)*.52f-pitch,-.6f,1f);
        flex=approach(flex,load*.026f*ease(speed/.8f),step*.003f);
        float response=(float)Presentation.blend(step/20.,17);
        stickX+=response*(pitch-stickX);
        stickZ+=response*(turn-stickZ);
        flaps=approach(flaps,!ground && gear<.4f && speed<1.6f?1:0,step/16);
        brake=approach(brake,speed>.14f && slowing>.005f?1:0,step/9);
        compression=approach(compression,ground?1:0,step/4);
        // Integrate signed travel in model pixels. Skip gaps after culling or teleport.
        if(first || dt>4 || gear>.95f || Math.abs(roll)>12) {
            rollSpeed=0;
        } else if(ground) {
            rollSpeed=roll;
            wheel+=dt*rollSpeed*16;
        } else {
            double decay=Math.exp(-dt/7.0);
            wheel+=rollSpeed*7*(1-decay)*16;
            rollSpeed*=decay;
            if(Math.abs(rollSpeed)<.001)rollSpeed=0;
        }
    }

    private static float approach(float value, float goal, float step) {
        return value + Math.clamp(goal - value, -step, step);
    }

    static float ease(float v) {
        float t = Math.clamp(v, 0f, 1f);
        return t*t*(3-2*t);
    }

    void update(double time, boolean parked, boolean wreck, float extension, float speed, float power) {
        float dt = Double.isNaN(last) || time < last ? 100f : (float)(time-last);
        last = time;
        throttle+=(power-throttle)*(float)Presentation.blend(dt/20.,14);
        gear = approach(gear, Math.clamp(extension, 0f, 1f), dt*.065f);
        canopy = approach(canopy, parked && !wreck ? 1f : 0f, dt/24f);
        float target = ease((speed-.65f)/1.8f)*ease(gear);
        sweep = approach(sweep, target, dt/50f);
        flame = wreck ? 0f : approach(flame, ease(Throttle.burner(power)), dt/6f);
    }
}
