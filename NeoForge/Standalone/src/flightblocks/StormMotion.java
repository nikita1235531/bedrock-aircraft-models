package flightblocks;

/** Local presentation clock. Only the initial age is sampled from network data. */
public final class StormMotion {
    private static float ease(float t){t=Math.clamp(t,0f,1f);return t*t*(3-2*t);}
    private final long epoch;
    StormMotion(long now,long age){epoch=now-Math.max(0,age);}
    float age(long now,float partial){return (now-epoch)+partial;}
    public static final int END_FRAME = 120;
    private static final double DROP = 60;

    // Minecraft block-space keyframes for the intro animation.
    public static double offsetY(int frame) {
        return offsetY((float) frame);
    }

    private static double offsetY(float frame) {
        return -DROP * ease(Math.clamp(frame / (float) END_FRAME, 0f, 1f));
    }

    static double displayHeight(float age, float releaseHeight, double measuredHeight) {
        if (!Float.isFinite(releaseHeight)) return measuredHeight;
        float blend = ease((age - END_FRAME) / 8f);
        double keyframeHeight = releaseHeight + offsetY(age);
        return Math.fma(blend, measuredHeight - keyframeHeight, keyframeHeight);
    }

    public static boolean complete(int frame, double origin, double y) {
        return frame >= END_FRAME && Math.abs(y - (origin - DROP)) < .01;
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
    static float tailScale(float age) {
        float open = ease(Math.clamp((age - 7f) / 10f, 0f, 1f));
        return (float) Math.fma(open, .45, .55);
    }

    static float swing(float age) {
        double t=Math.clamp((age-40.0)/30.0,0.0,1.0);
        // Zero velocity and acceleration at both ends.
        return (float)(Math.toRadians(56)*t*t*t*(10+t*(6*t-15)));
    }
}
