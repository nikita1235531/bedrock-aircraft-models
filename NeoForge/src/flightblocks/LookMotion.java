package flightblocks;

/** Consume wrapped mouse angles without writing back into SBW's global controls. */
final class LookMotion {
    double yaw, pitch;
    private double lastX, lastY;
    private boolean held;
    private int mode = -1;
    private long time;

    static double wrap(double angle) {
        return angle - 360 * Math.floor((angle + 180) / 360);
    }

    void update(long now, int view, boolean down, double x, double y) {
        double seconds = (now - time) / 1e9;
        if (view != mode || seconds > .5 || seconds < 0) {
            yaw = pitch = 0;
            held = false;
        }
        if (down && held) {
            double next = yaw - wrap(x - lastX);
            yaw = view == 0 ? Math.clamp(next, -135, 135) : wrap(next);
            pitch = Math.clamp(pitch + wrap(y - lastY), -82, view == 0 ? 76 : 72);
        } else if (!down) {
            double decay = Math.exp(-10 * Math.max(seconds, 0));
            yaw *= decay;
            pitch *= decay;
            if (Math.abs(yaw) < .02) yaw = 0;
            if (Math.abs(pitch) < .02) pitch = 0;
        }
        held = down;
        time = now;
        mode = view;
        lastX = x;
        lastY = y;
    }
}
