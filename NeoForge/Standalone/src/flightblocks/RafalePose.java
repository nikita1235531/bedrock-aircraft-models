package flightblocks;

/** Local presentation only. Fully open bay doors precede any leg motion. */
final class RafalePose {
    private static float smooth(float t){
        t=Math.clamp(t,0f,1f);
        return t*t*(3-2*t);
    }
    static float fold(float retraction){return smooth((retraction-.18f)/.64f);}
    static float door(float retraction){return smooth((1-retraction)/.18f);}
}
