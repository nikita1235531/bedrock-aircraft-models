package flightblocks;

/** Cosmetic keyframes in the preview and world renderer. No entity state. */
final class IntroPose {
    private static double curve(double t){
        t=Math.clamp(t,0.,1.);
        return t*t*t*(10+t*(6*t-15));
    }
    static float tilt(float frame){
        return (float)(-13*curve(frame/30.)*(1-curve((frame-30)/(StormMotion.END_FRAME-30.))));
    }
}
