package flightblocks;

/** Optional superbwarfare_speed bridge. No add-on classes on the base classpath. */
public interface SpeedProfile {
    double flightblocks$cruiseKmh();

    // Scale the add-on's fast jet preset by the SBW aircraft data pack coefficient.
    static double cruise(double rate) {
        return Double.isFinite(rate) && rate > 0 ? Math.clamp(Math.round(1150 * rate), 1L, 1600L) : 700;
    }
}
