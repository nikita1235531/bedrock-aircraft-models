package flightblocks;

/** Per-aircraft visual state. Times are measured in Minecraft ticks. */
final class FlightMotion {
    private double last = Double.NaN;
    float canopy, gear, sweep, flame;

    private static float approach(float value, float goal, float step) {
        return value + Math.clamp(goal - value, -step, step);
    }

    static float ease(float v) {
        float t = Math.clamp(v, 0f, 1f);
        return t*t*(3-2*t);
    }

    void update(double time, boolean parked, boolean wreck, float extension, float speed, float power) {
        float dt = Double.isNaN(last) || time < last ? 100f : (float)(time-last);
        last = time;
        gear = approach(gear, Math.clamp(extension, 0f, 1f), dt*.065f);
        canopy = approach(canopy, parked && !wreck ? 1f : 0f, dt/24f);
        float target = ease((speed-.65f)/1.8f)*ease(gear);
        sweep = approach(sweep, target, dt/50f);
        flame = wreck ? 0f : approach(flame, ease((power-1f)/.42f), dt/6f);
    }
}
