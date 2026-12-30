package flightblocks;

import net.minecraft.util.Mth;

/**
 * What the driver sees move in the cab: needles, lamps, wheel, levers and pedals. Lives on the client and
 * follows the vehicle itself, so nothing extra is sent. Holds no world reference, tests can run it.
 */
final class Dashboard {
    /** Needles in the order of the model. Speed and revs are the large dials. The Tor has the first six. */
    static final int SPEED=0,REVS=1,HEAT=2,OIL=3,VOLTS=4,HULL=5,AIR=6,HYDRAULICS=7,NEEDLES=8;
    /** Full scale of the speedometer in km/h. */
    static final double SCALE=70;
    final float[] needle=new float[NEEDLES],old=new float[NEEDLES];
    float gas,brake,reverse,grip,left,right,oldGas,oldBrake,oldReverse,oldGrip,oldLeft,oldRight;
    private double heat,air=.8,speed,push;
    private boolean started;
    int lamps;

    /** One reading of the vehicle. speed in blocks per tick, turn in radians per tick, both signed. */
    record State(boolean running,double speed,double turn,double top,double swing,int health,int lift,boolean radar,double ammo){}
    static final int ENGINE=1,AMMO=2,DAMAGE=4,BRAKE=8,ANTENNA=16,RADAR=32;

    void tick(State s,long time){
        System.arraycopy(needle,0,old,0,NEEDLES);
        oldGas=gas;oldBrake=brake;oldReverse=reverse;oldGrip=grip;oldLeft=left;oldRight=right;
        if(!started){speed=s.speed;heat=s.running?.5:.05;started=true;}
        // Positions arrive in steps. Smooth them, or the pedals twitch at a steady speed.
        double before=speed;
        speed+=(s.speed-speed)*.22;
        push+=(Math.signum(speed)*(speed-before)-push)*.35;
        double v=Math.abs(speed);
        boolean braking=v>.02&&push<-.008;
        gas=ease(gas,s.running&&v>.01&&!braking?(float)Mth.clamp(.35+push*60,0,1):0,.3f);
        brake=ease(brake,braking?1:0,.35f);
        reverse=ease(reverse,speed<-.01?1:0,.2f);
        // The turret follows the grip, and the track levers pull the inner side back.
        grip=ease(grip,(float)Mth.clamp(s.swing/6,-1,1),.3f);
        float bend=(float)Mth.clamp(s.turn/.030,-1,1);
        left=ease(left,Math.max(Math.max(0,-bend),brake),.3f);
        right=ease(right,Math.max(Math.max(0,bend),brake),.3f);

        heat+=((s.running?.52+.10*gas:.05)-heat)*(s.running?.004:.0008);
        air+=((s.running?.86:.70)-air)*.006-(braking&&v>.02?.004:0);
        air=Mth.clamp(air,.25,.95);
        double shiver=s.running?.006*Math.sin(time*1.9)+.004*Math.sin(time*3.1):0,revs=revs(s,v);
        set(SPEED,v*72/SCALE,.35f);
        set(REVS,s.running?revs+shiver:0,.22f);
        set(HEAT,heat,1);
        set(OIL,s.running?.38+.36*revs+shiver:0,.15f);
        set(VOLTS,s.running?.68+shiver*.5:.42,.2f);
        set(HULL,s.health/100.,.25f);
        set(AIR,air,1);
        set(HYDRAULICS,s.lift/40.*.72+(s.running?.10:0)+Math.min(.12,Math.abs(s.swing)*.03),.2f);
        boolean blink=time/6%2==0;
        lamps=(s.running?ENGINE:0)|(s.ammo<=0||s.ammo<.25&&blink?AMMO:0)|(s.health<=20||s.health<50&&blink?DAMAGE:0)
            |(brake>.4?BRAKE:0)|(s.lift==40||s.lift>0&&blink?ANTENNA:0)|(s.radar?RADAR:0);
    }
    /** Idle, then a saw tooth through five gears. Tracks also load the engine while they pivot. */
    private static double revs(State s,double v){
        double share=Math.min(1,v/Math.max(.05,s.top)),gear=Math.min(4.999,share*5),part=gear-Math.floor(gear);
        double drive=v<.01?0:.16+.42*part+.12*share;
        return Math.min(.95,.20+Math.max(drive,Math.min(.35,Math.abs(s.turn)*9)));
    }
    private void set(int i,double value,float pace){needle[i]+=((float)Mth.clamp(value,0,1)-needle[i])*pace;}
    private static float ease(float now,float want,float pace){return now+(want-now)*pace;}
    /** Turn of a needle from its stop, in radians. The scale covers three quarters of a circle. */
    float angle(int i,float t){return -(float)(Mth.lerp(t,old[i],needle[i])*Math.PI*1.5);}

    /** Lamps in the order of the model: the Tor has fewer. */
    private static final int[] TRUCK={AMMO,DAMAGE,ANTENNA,RADAR,ENGINE,BRAKE},TRACKED={ENGINE,RADAR,AMMO,DAMAGE};
    boolean lit(int lamp,boolean tracked){
        int[] order=tracked?TRACKED:TRUCK;
        return lamp<order.length&&(lamps&order[lamp])!=0;
    }
}
