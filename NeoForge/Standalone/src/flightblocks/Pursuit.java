package flightblocks;

/** Local presentation and input filtering. Server flight limits still apply. */
final class Pursuit {
    static boolean enabled=true;
    float orbit,tilt,bank,zoom,oldOrbit,oldTilt,oldBank,oldZoom;
    void reset(){orbit=tilt=bank=zoom=oldOrbit=oldTilt=oldBank=oldZoom=0;}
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
