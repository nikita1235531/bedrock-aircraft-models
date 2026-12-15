package flightblocks;

/** One step per vehicle tick, using SBW's synchronised pilot inputs. */
final class Throttle {
    static float step(float power, boolean up, boolean down, boolean boost) {
        if (up == down) return power;
        if (down) {
            if (power > 1) return Math.max(1, power-.04f);
            return power<=.02001f ? 0 : power-.02f;
        }
        if (!boost && power >= 1) return power;
        float next=power + (boost ? .04f : .02f);
        if (!boost && next>=.99999f) return 1;
        return Math.min(3f,next);
    }

    static int percent(float power) { return Math.clamp(Math.round(power*100),0,300); }
}
