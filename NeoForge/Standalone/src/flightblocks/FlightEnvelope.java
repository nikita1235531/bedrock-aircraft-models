package flightblocks;

import static java.lang.Math.*;

/** Per-aircraft transient effects. Advance once per server tick, never per force sample. */
final class FlightEnvelope {
    double spin, cushion, speedDrag;
    private int separated;

    private static double smooth(double value){
        double t=clamp(value,0.,1.);
        return t*t*(3-2*t);
    }

    void update(double angle,double stall,double slip,double stick,double airspeed,double limit,
                double clearance,double roll,double pitch,boolean ground){
        if(ground){
            spin=cushion=speedDrag=0;
            separated=0;
            return;
        }
        // A stall alone need not cause autorotation. A sustained skid selects
        // the dropping wing. Unloading the elevator restores attached flow.
        boolean stalled=angle>stall+3&&airspeed<3.2;
        boolean pulling=stick<-.28;
        if(stalled&&pulling&&abs(slip)>.09){
            separated=min(5,separated+1);
        }else separated=max(0,separated-1);
        if(separated>=4&&spin==0)spin=copySign(.08,slip);
        if(spin!=0){
            if(pulling&&(stalled||abs(spin)>.42)&&airspeed<3.6)
                spin=copySign(min(1,abs(spin)+.075),spin);
            else spin=copySign(max(0,abs(spin)-(stick>.1?.15:.06)),spin);
        }
        // Clearance is measured in half spans, from the wing plane.
        cushion=smooth(1-clearance)*smooth(1-abs(roll)/40)*smooth(1-abs(pitch)/30)
                *smooth((airspeed-.9)/1.1)*(1-abs(spin));
        double strength=smooth((airspeed/limit-.91)/.09);
        // Retain the mean drag without a periodic roll input.
        speedDrag=.00006*strength*strength;
    }
}
