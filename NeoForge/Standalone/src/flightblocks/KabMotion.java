package flightblocks;

/** Arcade drop limits and client-only animation, in game ticks and degrees. */
final class KabMotion {
    static final int RANGE=6_000;
    static boolean reachable(double heightAboveBlock,double distanceSquared){
        return heightAboveBlock>2 && distanceSquared<=RANGE*RANGE;
    }
    static int duration(double distance){
        // Keep the original close-range timing. Avoid jumping dozens of blocks
        // per tick on a long route just to meet the old 165 tick ceiling.
        return distance<=512 ? Math.clamp((int)(distance/3),25,165)
            : 165+(int)Math.ceil((distance-512)/3);
    }
    static float sway(float age){
        if(age<=0)return 0;
        double envelope=Math.min(1,age/6.0)*(.28+Math.exp(-age/29.0));
        return (float)(envelope*Math.sin(age*.26));
    }
}
