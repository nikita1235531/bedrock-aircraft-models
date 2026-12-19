package flightblocks;

/** One step per vehicle tick, using SBW's synchronised pilot inputs. */
final class Throttle {
    private int held, pilotId = -1;

    void reset() { held=0; pilotId=-1; }

    float update(float power, boolean up, boolean down, boolean sprint, int pilot) {
        if (pilotId!=pilot) {
            held=0;
            pilotId=pilot;
            power=Math.min(power,1f);
        }
        // Six ticks at the military-power detent. Sprint bypasses the detent.
        if (!up || down || power<1) held=0;
        else held=Math.min(6,held+1);
        if (power>1 && (!up || down))
            return Math.max(1f,power-.25f);
        return step(power,up,down,sprint || held==6 || power>1);
    }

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
