package flightblocks;

/** Local presentation clock. Only the initial age is sampled from network data. */
final class StormMotion {
    private final long epoch;
    StormMotion(long now,long age){epoch=now-Math.max(0,age);}
    float age(long now,float partial){return (now-epoch)+partial;}
    static float swing(float age) {
        double t=Math.clamp((age-5.0)/22.0,0.0,1.0);
        // Zero velocity and acceleration at both ends.
        return (float)(Math.toRadians(56)*t*t*t*(10+t*(6*t-15)));
    }
}
