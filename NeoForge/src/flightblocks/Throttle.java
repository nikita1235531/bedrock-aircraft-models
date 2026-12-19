package flightblocks;

/** One step per vehicle tick, using SBW's synchronised pilot inputs. */
final class Throttle {
    static final float MAX=1.10f;
    static float limit(float power){return Float.isFinite(power)?Math.clamp(power,0f,MAX):0f;}
    static float burner(float power){return Math.clamp((power-1f)/(MAX-1f),0f,1f);}
    private int held, pilotId = -1;

    void reset() { held=0; pilotId=-1; }

    float update(float power, boolean up, boolean down, boolean sprint, int pilot) {
        power=limit(power);
        if (pilotId!=pilot) {
            held=0;
            pilotId=pilot;
            power=Math.min(power,1f);
        }
        // Six ticks at the military-power detent. Sprint bypasses the detent.
        if (!up || down || power<1) held=0;
        else held=Math.min(6,held+1);
        if (power>1 && (!up || down))
            return Math.max(1f,power-.01251f);
        return step(power,up,down,sprint || held==6 || power>1);
    }

    static float step(float power, boolean up, boolean down, boolean boost) {
        power=limit(power);
        if (up == down) return power;
        if (down) {
            if (power > 1) return Math.max(1, power-.04f);
            return power<=.02001f ? 0 : power-.02f;
        }
        if (!boost && power >= 1) return power;
        if (power>=1) return Math.min(MAX,power+.01f);
        float next=power + (boost ? .04f : .02f);
        if (!boost && next>=.99999f) return 1;
        return Math.min(1f,next);
    }

    static int percent(float power) { return Math.round(limit(power)*100); }
}
