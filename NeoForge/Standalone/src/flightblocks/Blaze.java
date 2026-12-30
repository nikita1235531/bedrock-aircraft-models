package flightblocks;

import java.util.function.DoubleSupplier;

/**
 * Fuel fires. A holed tank leaks, may catch fire at once or a little later, and burns its way through: a wing falls off,
 * the tank in the body blows up. Three ways out: the bottle, a fast dive that blows the flame off, or an empty tank.
 * Only the server advances it, 20 ticks per second.
 */
final class Blaze {
    static final int LEFT=0,RIGHT=1,BODY=2,TANKS=3;
    /** Holes and flames, 0 to 100. */
    final float[] leak=new float[TANKS],fire=new float[TANKS];
    private int full;
    /** Speed in blocks per tick from which the air starts to tear at the flame. */
    static final double WIND=4.1;

    boolean burning(int tank){return fire[tank]>0;}
    boolean burning(){return burning(LEFT)||burning(RIGHT)||burning(BODY);}
    boolean leaking(){return leak[0]+leak[1]+leak[2]>4;}
    boolean needsService(){return burning()||leaking();}
    /** Percent of the fuel that runs out in one tick. */
    float loss(){return (leak[0]+leak[1]+leak[2])*.0007f;}

    /** A hit of so many points on a tank. */
    void hit(int tank,float points,boolean fueled,DoubleSupplier chance){
        if(points<=0||!Float.isFinite(points))return;
        float hole=Math.min(points,40);
        if(chance.getAsDouble()<.35+hole*.03)leak[tank]=Math.min(100,leak[tank]+hole*2.4f);
        if(fueled&&leak[tank]>0&&chance.getAsDouble()<Math.min(.8,hole*.017+leak[tank]*.0025))ignite(tank);
    }
    void ignite(int tank){fire[tank]=Math.max(fire[tank],14);leak[tank]=Math.max(leak[tank],12);}
    void putOut(){java.util.Arrays.fill(fire,0);full=0;}
    void repair(int amount){putOut();for(int i=0;i<TANKS;i++)leak[i]=Math.max(0,leak[i]-amount);}

    /** One tick. True when the tank in the body explodes. */
    boolean tick(double speed,boolean fueled,boolean hotEngine,DoubleSupplier chance){
        for(int i=0;i<TANKS;i++){
            // The tanks seal small holes by themselves.
            if(leak[i]>0&&leak[i]<45&&fire[i]<=0)leak[i]=Math.max(0,leak[i]-.03f);
            if(fire[i]<=0){
                // Fuel that runs past a burning engine finds the flame sooner or later.
                if(fueled&&hotEngine&&leak[i]>10&&chance.getAsDouble()<.004)ignite(i);
                continue;
            }
            double grow=fueled?.15+.0028*leak[i]:-1.2;
            // A young flame can be blown off, a grown one hides behind the skin.
            if(speed>WIND)grow-=(speed-WIND)*(fire[i]<55?.62:.20);
            fire[i]=(float)Math.clamp(fire[i]+grow,0.,100.);
        }
        full=fire[BODY]>=100?full+1:0;
        return full>90;
    }
    /** Points that the flame costs a wing or the body, asked for every tenth tick. */
    int bite(int tank){return fire[tank]<=0?0:tank==BODY?Math.round(.6f+fire[tank]*.018f):Math.round(1+fire[tank]*.055f);}

    int pack(int tank){return Math.round(leak[tank])|(fire[tank]>0?Math.max(1,Math.round(fire[tank])):0)<<8;}
    void restore(int tank,int state){leak[tank]=Math.min(100,state&255);fire[tank]=Math.min(100,state>>>8&255);}
}
