package flightblocks;

/** Arcade flight envelope. All rates use a 20 Hz simulation clock. */
final class FlightLoads {
    float g=1,stall,spin,drag;
    void reset(){g=1;stall=spin=drag=0;}
    void measure(double acceleration, double gravity) {
        float measured = (float) (acceleration / Math.max(.01, gravity));
        g += .22f * (Math.clamp(measured, -8, 15) - g);
    }
    void update(double speed,double alignment,double normalAcceleration,double gravity,
                float bank,float imbalance,double minimum){
        measure(normalAcceleration + gravity, gravity);
        double slow=(minimum-speed)/minimum;
        double incidence=(.90-alignment)*3;
        float severity=(float)Math.clamp(Math.max(slow,incidence),0,1);
        stall+=(severity-stall)*(severity>stall?.09f:.15f);
        float bias=Math.clamp((float)Math.sin(Math.toRadians(bank))+imbalance,-1f,1f);
        spin+=(stall>.32f?bias*stall-spin:-spin)*.1f;
        drag=.016f*stall+.00045f*Math.max(0,g*g-1);
    }
}
