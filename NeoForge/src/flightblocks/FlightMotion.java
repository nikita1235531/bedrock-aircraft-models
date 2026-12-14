package flightblocks;

/** Per-aircraft visual state. Times are measured in Minecraft ticks. */
final class FlightMotion {
    private double last = Double.NaN;
    float canopy, gear, sweep, flame;

    float fold,turn,pitch,flaps,brake,compression,wheel;
    private double visualTime=Double.NaN;
    private float oldSpeed;
    void animate(double now,boolean ground,boolean folded,float speed,float yawRate,float pitchRate){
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
        flaps=approach(flaps,!ground && gear<.4f && speed<1.6f?1:0,step/16);
        brake=approach(brake,speed>.14f && slowing>.005f?1:0,step/9);
        compression=approach(compression,ground?1:0,step/4);
        if(ground)wheel=(wheel+dt*speed*16)%100000;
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
        gear = approach(gear, Math.clamp(extension, 0f, 1f), dt*.065f);
        canopy = approach(canopy, parked && !wreck ? 1f : 0f, dt/24f);
        float target = ease((speed-.65f)/1.8f)*ease(gear);
        sweep = approach(sweep, target, dt/50f);
        flame = wreck ? 0f : approach(flame, ease((power-1f)/.42f), dt/6f);
    }
}
