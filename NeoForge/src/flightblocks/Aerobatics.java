package flightblocks;

/** Arcade control gains and manoeuvre timing in game ticks. */
enum Aerobatics {
    MIG(1.23f,1.10f,1.16f,1.13f,.90f,32,40,111),
    FLANKER(1.06f,1.24f,1.04f,1.08f,1,36,44,119),
    FENCER(.76f,.72f,.80f,.74f,1.32f,48,58,99);

    final float roll,pitch,response,yaw,drag;
    private final int cobra,loop,peak;
    Aerobatics(float roll,float pitch,float response,float yaw,float drag,int cobra,int loop,int peak){
        this.roll=roll;this.pitch=pitch;this.response=response;this.yaw=yaw;this.drag=drag;
        this.cobra=cobra;this.loop=loop;this.peak=peak;
    }
    int duration(boolean kulbit){return kulbit?loop:cobra;}
    float angle(boolean kulbit,float t){
        if(kulbit)return 360*FlightMotion.ease(t);
        return peak*FlightMotion.ease(Math.min(t/.39f,(1-t)/.47f));
    }
    float forward(boolean kulbit,float t){
        // Keep moving through the flip. Both manoeuvres spend speed.
        float loss=(kulbit?.32f:.43f)*drag;
        float brake=(float)Math.sin(t*Math.PI);
        return 1-loss*FlightMotion.ease(t)-brake*brake*(kulbit?.51f:.33f);
    }
    float lift(boolean kulbit,float t){
        return (float)Math.sin(2*Math.PI*t)*(kulbit?.38f:.16f);
    }
    boolean envelope(boolean kulbit,double speed,float bank,float attitude){
        return speed>=(kulbit?1.1:.8) && speed<=4.2 && Math.abs(bank)<=25 && Math.abs(attitude)<=20;
    }
}
