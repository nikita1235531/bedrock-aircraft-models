package flightblocks;

import net.minecraft.client.CameraType;

/** Local presentation and input filtering. Server flight limits still apply. */
final class Pursuit {
    static boolean enabled=true;
    float orbit,tilt,bank,zoom,oldOrbit,oldTilt,oldBank,oldZoom;
    static final int TURN_TICKS=14;
    private int previousTurn,turn;

    static CameraType allowedView(CameraType selected,boolean aboard){
        return aboard&&selected.isFirstPerson()?CameraType.THIRD_PERSON_BACK:selected;
    }

    void reset(){
        orbit=tilt=bank=zoom=oldOrbit=oldTilt=oldBank=oldZoom=0;
        previousTurn=turn=0;
    }

    void turn(boolean front){
        previousTurn=turn;
        turn=Math.clamp(turn+(front?1:-1),0,TURN_TICKS);
    }

    // Interpolate around the aircraft, never through it. Reversing F5 midway
    // resumes at the same angle, independent of how often the scene renders.
    record Frame(float yaw,float pitchScale,float tilt,float distance,float trim,float bank){}
    Frame frame(int variant,float partialTick){
        float t=Math.clamp(partialTick,0f,1f);
        float u=(previousTurn+(turn-previousTurn)*t)/TURN_TICKS;
        return frame(variant,u*u*(3-2*u),oldOrbit+(orbit-oldOrbit)*t,oldTilt+(tilt-oldTilt)*t,
                oldZoom+(zoom-oldZoom)*t,oldBank+(bank-oldBank)*t);
    }

    static Frame frame(int variant,float progress,float look,float tilt,float zoom,float bank){
        boolean falcon=variant==FlightBlocks.F16C;
        float back=falcon?17:variant<2?23:26;
        float front=falcon?13:variant<2?17:20;
        if(enabled)back+=5*zoom-3;
        float rearWeight=1-progress;
        float trim=falcon?6:enabled?12:11;
        return new Frame(look+180*progress,(float)Math.cos(Math.PI*progress),tilt,
                front+(back-front)*rearWeight,trim*rearWeight,enabled?bank*rearWeight:0);
    }

    void update(boolean look,float dx,float dy,float roll,int speed){
        oldOrbit=orbit;oldTilt=tilt;oldBank=bank;oldZoom=zoom;
        orbit=look?Math.clamp(orbit+dx,-175f,175f):orbit*.72f;
        tilt=look?Math.clamp(tilt+dy,-70f,60f):tilt*.72f;
        float target=(float)Math.sin(Math.toRadians(roll))*12;
        bank+=(target-bank)*.17f;
        zoom+=(Math.clamp((speed-110)/300f,0f,1f)-zoom)*.12f;
    }
    static float input(float previous,float delta,boolean horizontal){
        float friction=horizontal?.90f:.87f;
        if(!enabled)return Math.clamp(previous*friction+delta/(horizontal?19:18),-1f,1f);
        // Finer corrections near centre, quick reversals during a turn.
        float gain=.036f+.034f*Math.min(Math.abs(delta)/9,1);
        return Math.clamp(previous*(delta*previous<0?.58f:friction)+delta*gain,-1f,1f);
    }
}
