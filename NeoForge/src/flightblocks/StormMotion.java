package flightblocks;

/** Local presentation clock. Only the initial age is sampled from network data. */
final class StormMotion {
    private final long epoch;
    StormMotion(long now,long age){epoch=now-Math.max(0,age);}
    float age(long now,float partial){return (now-epoch)+partial;}
    // A single, short-lived pulse. Late observers only see the current phase.
    static float pulse(float age) {
        float t = Math.clamp(age / 12f, 0f, 1f);
        return 16f * t * t * (1f - t) * (1f - t);
    }
    // Purely graphical cue on the second half of the existing wing animation.
    static float glow(float age) {
        float t=Math.clamp((age-16f)/9f,0f,1f);
        return t*t*(3-2*t);
    }
    static float swing(float age) {
        double t=Math.clamp((age-5.0)/22.0,0.0,1.0);
        // Zero velocity and acceleration at both ends.
        return (float)(Math.toRadians(56)*t*t*t*(10+t*(6*t-15)));
    }
}
