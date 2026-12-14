package flightblocks;

/** Local presentation clock. Only the initial age is sampled from network data. */
public final class StormMotion {
    private final long epoch;
    StormMotion(long now,long age){epoch=now-Math.max(0,age);}
    float age(long now,float partial){return (now-epoch)+partial;}
    public static final int END_FRAME = 120;
    static final int RISE = 60;

    // Block-space keyframes for the in-game animation and MP4 preview.
    public static double offsetY(int frame) {
        if (frame < 40) return -5 * FlightMotion.ease(frame / 40f);
        return -5 + (RISE + 5) * FlightMotion.ease((frame - 40) / 80f);
    }

    public static boolean complete(int frame, double origin, double y) {
        return frame >= END_FRAME && y >= origin + RISE;
    }

    static float pulse(float age) {
        float t = Math.clamp(age / 12f, 0f, 1f);
        return 16f * t * t * (1f - t) * (1f - t);
    }
    // Fade in after crossing the height threshold.
    static float glow(float age) {
        float t=Math.clamp(age/6f,0f,1f);
        return t*t*(3-2*t);
    }
    static float swing(float age) {
        double t=Math.clamp((age-40.0)/30.0,0.0,1.0);
        // Zero velocity and acceleration at both ends.
        return (float)(Math.toRadians(56)*t*t*t*(10+t*(6*t-15)));
    }
}
