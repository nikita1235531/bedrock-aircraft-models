package flightblocks;

/** Optional superbwarfare_speed bridge. No add-on classes on the base classpath. */
public interface SpeedProfile {
    double flightblocks$cruiseKmh();

    static int maximum(boolean mig,boolean fencer,boolean su30,boolean su34){
        return mig?1260:fencer?900:su30?1160:su34?990:1100;
    }

    // Scale the add-on's fast jet preset by the SBW aircraft data pack coefficient.
    static double cruise(double rate) {
        return Double.isFinite(rate) && rate > 0 ? Math.clamp(Math.round(1150 * rate), 1L, 1600L) : 700;
    }
}
