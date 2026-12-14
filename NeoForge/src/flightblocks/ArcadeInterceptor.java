package flightblocks;

import com.atsuishio.superbwarfare.entity.projectile.Agm65Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

final class ArcadeInterceptor extends Agm65Entity {
    private static final double SPEED_BONUS = 1.35;
    private static final double SPEED_LIMIT = 11;

    ArcadeInterceptor(EntityType<? extends Agm65Entity> type, Level level) {
        super(type, level);
    }

    @Override public void tick() {
        super.tick();
        if (isRemoved() || tickCount < 10 || isInWater()) return;
        var motion = getDeltaMovement();
        double speed = motion.length();
        if (speed > 0 && speed < SPEED_LIMIT) {
            setDeltaMovement(motion.scale(Math.min(SPEED_BONUS, SPEED_LIMIT / speed)));
        }
    }
}
