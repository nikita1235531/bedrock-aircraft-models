package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Initial game motion for AMW's mounted release. Route control takes over after the handoff. */
record CruiseRelease(Vec3 forward,Vec3 inherited) {
    static final int DELAY=6;

    static CruiseRelease of(float yaw,Vec3 motion){
        // A nose-down attitude must not become the direction for the entire AMW handoff.
        Vec3 forward=Vec3.directionFromRotation(0,yaw);
        double speed=Math.max(.5,motion.dot(forward));
        return new CruiseRelease(forward,forward.scale(speed).add(0,Math.clamp(motion.y,-.22,.15),0));
    }
}
