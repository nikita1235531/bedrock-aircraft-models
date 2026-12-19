package flightblocks;

/** Optional superbwarfare_speed bridge. No add-on classes on the base classpath. */
public interface SpeedProfile {
    double flightblocks$cruiseKmh();

    int MAX_KMH = 450;
    double MAX_PER_TICK = MAX_KMH / 72.0;

    static net.minecraft.world.phys.Vec3 limit(net.minecraft.world.phys.Vec3 velocity){
        return velocity.lengthSqr()>MAX_PER_TICK*MAX_PER_TICK
            ? velocity.normalize().scale(MAX_PER_TICK) : velocity;
    }
}
