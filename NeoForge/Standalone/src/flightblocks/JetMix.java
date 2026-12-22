package flightblocks;

/** One mix per airframe. No client references here so the envelopes can be tested offline. */
final class JetMix {
    enum Cue { NONE, START, STOP, LIGHT, CUT, DECEL }
    private boolean sampled, burning;
    private float previous;
    private int falling, decelCooldown;
    float intake, turbine, exhaust, burner, fault, pitch;

    static String profile(int variant){
        return switch(variant){
            case FlightBlocks.F22,FlightBlocks.F16C,FlightBlocks.RAFALE -> FlightBlocks.IDS[variant];
            default -> "mig_29";
        };
    }

    static String gun(int variant){
        return switch(variant){
            case FlightBlocks.F16C,FlightBlocks.F22 -> "vulcan";
            case FlightBlocks.RAFALE -> "giat";
            default -> "gsh";
        };
    }

    static float range(double distance,double scale,double limit){
        double d=distance/scale;
        return (float)(Math.clamp((limit-distance)/(limit*.25),0.,1.)/(1+d*d));
    }

    static int delay(double distance){
        return (int)Math.round(Math.max(0,distance-24)/17.);
    }

    Cue transition(float power){
        boolean running=power>.005f;
        boolean hot=burning?power>1.005f:power>1.025f;
        if(decelCooldown>0)decelCooldown--;
        falling=power<previous-.011f?falling+1:0;
        Cue cue=Cue.NONE;
        if(sampled){
            if(running!=(previous>.005f))cue=running?Cue.START:Cue.STOP;
            else if(hot!=burning)cue=hot?Cue.LIGHT:Cue.CUT;
            else if(falling==5&&power>.18f&&decelCooldown==0){
                cue=Cue.DECEL;
                decelCooldown=30;
            }
        }
        sampled=true;
        previous=power;
        burning=hot;
        return cue;
    }

    void update(float power,float speed,float facing,EngineDamage engines){
        float front=(1+Math.clamp(facing,-1f,1f))*.5f;
        float rear=1-front;
        float flow=Math.clamp(speed/450f,0f,1f);
        float damage=1-engines.powerLimit()/Throttle.MAX;
        float rpm=Math.min(1,power);
        float on=power>.005f?1:0;
        pitch=.70f+.45f*rpm+.05f*flow;
        intake=on*(.06f+.32f*rpm)*(.15f+.85f*front);
        turbine=on*(.085f+.18f*rpm);
        exhaust=(.35f*power+.19f*flow)*(.36f+.64f*rear);
        burner=.56f*Throttle.burner(power)*(.23f+.77f*rear);
        fault=on*Math.clamp(damage*1.35f+(engines.fire()?.35f:0),0f,1f)*.49f;
    }
}
