package flightblocks;

/** A repeating travelling shot. All curves meet with zero velocity at the ends. */
final class CinePath {
    private CinePath() {}
    static double arc(double seconds) {
        return .5 - .5 * Math.cos(seconds * Math.PI / 7);
    }
    static double azimuth(double t) { return Math.toRadians(28 + 103 * arc(t)); }
    static double elevation(double t) { return Math.toRadians(11 + 24 * arc(t * 2)); }
    static double radius(double t) { return 9.5 - 2.6 * arc(t); }
    static double damping(double dt) { return 1 - Math.exp(-5.5 * dt); }
}
