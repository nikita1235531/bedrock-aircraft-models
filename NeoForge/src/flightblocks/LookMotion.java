package flightblocks;

final class LookMotion {
    double yaw;
    double pitch;
    private double lastX;
    private double lastY;
    private boolean held;
    private int mode = -1;
    private long time;


    static double wrap(double mouseYaw) {
        return mouseYaw - 360.0 * Math.floor((mouseYaw + 180.0) / 360.0);
    }

    void update(long now, int cameraMode, boolean freeLook, double mouseYaw, double mousePitch) {
        double elapsed = (double)(now - this.time) / 1.0E9;
        if (cameraMode != this.mode || elapsed > 0.5 || elapsed < 0.0) {
            this.pitch = 0.0;
            this.yaw = 0.0;
            this.held = false;
        }
        if (freeLook && this.held) {
            double nextYaw = this.yaw - LookMotion.wrap(mouseYaw - this.lastX);
            this.yaw = cameraMode == 0 ? Math.clamp(nextYaw, -135.0, 135.0) : LookMotion.wrap(nextYaw);
            this.pitch = Math.clamp(this.pitch + LookMotion.wrap(mousePitch - this.lastY), -82.0, (double)(cameraMode == 0 ? 76 : 72));
        } else if (!freeLook) {
            double decay = Math.exp(-10.0 * Math.max(elapsed, 0.0));
            this.yaw *= decay;
            this.pitch *= decay;
            if (Math.abs(this.yaw) < 0.02) {
                this.yaw = 0.0;
            }
            if (Math.abs(this.pitch) < 0.02) {
                this.pitch = 0.0;
            }
        }
        this.held = freeLook;
        this.time = now;
        this.mode = cameraMode;
        this.lastX = mouseYaw;
        this.lastY = mousePitch;
    }
}
