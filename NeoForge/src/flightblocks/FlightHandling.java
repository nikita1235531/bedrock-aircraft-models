package flightblocks;

/** Arcade steering in game ticks. Input filtering never writes to the synced mouse fields. */
final class FlightHandling {
    float x,y,turn,retention=1;
    private static float unit(float value){return Math.max(0,Math.min(1,value));}
    private static float filter(float current,float input,float response){
        float gain=input==0 || current*input<0 ? .72f : response;
        float result=current+(input-current)*gain;
        return Math.abs(result)<.001f?0:result;
    }
    void reset(){x=y=turn=0;retention=1;}
    void update(float mouseX,float mouseY,float speed,float roll,float pitch){
        float flow=unit((speed-.25f)/1.4f);
        float fast=unit((speed-2.6f)/2.8f);
        float response=.39f+.17f*flow-.10f*fast;
        float control=.72f+.28f*flow-.16f*fast;
        x=filter(x,mouseX*control,response);
        y=filter(y,mouseY*control,response);
        float bank=Math.abs(roll);
        float assist=unit((bank-4)/48)*unit((95-bank)/25)*unit((75-Math.abs(pitch))/30);
        // Countersteering cancels the extra yaw immediately.
        float oppose=unit(-mouseX*Math.signum(roll));
        turn=Math.signum(roll)*assist*flow*(1-oppose)*(.48f-.18f*fast);
        float load=unit((bank-25)/45)*unit((110-bank)/35);
        retention=1-.004f*flow*load*load;
    }
}
