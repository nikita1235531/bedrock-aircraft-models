package flightblocks;

/** One transient on crossing the game barrier or passing an observer already above it. */
final class SonicPass {
    static final double BARRIER = 3.5; // 70 blocks/s, 252 km/h
    private boolean sampled, fast, approaching, played;
    private int cooldown;

    boolean update(double speed, double distance, double closing, boolean crew, boolean airborne) {
        if (cooldown > 0) cooldown--;
        if (!airborne || speed > 16 || !Double.isFinite(speed)) {
            sampled = fast = approaching = played = false;
            return false;
        }
        boolean crossing = sampled && !fast && speed >= BARRIER;
        sampled = true;
        if (speed < 3.2) {
            fast = approaching = played = false;
            return false;
        }
        if (speed >= BARRIER) fast = true;
        if (!fast) return false;
        if (distance > 192) {
            played = approaching = false;
            return false;
        }
        if (closing > .6) approaching = true;
        boolean pass = !crew && approaching && closing <= 0;
        if (pass) approaching = false;
        if (played || cooldown > 0 || !(crossing || pass)) return false;
        played = true;
        cooldown = 50;
        return true;
    }

    static int delay(double distance) {
        return (int)Math.round(distance / BARRIER);
    }
}
