package flightblocks;

import net.minecraft.world.phys.Vec3;

final class AirRound {
    static boolean passed(Vec3 motion, Vec3 offset, int age) {
        return age > 6 && motion.dot(offset) < 0 && offset.lengthSqr() > 9;
    }

    // Training rounds leave the rack with the aircraft's motion. Only their
    // own velocity turns, so an evasive player can make the shot miss.
    static Vec3 practiceStep(AirRole role, Vec3 inherited, Vec3 motion, Vec3 offset, int age) {
        Vec3 forward = motion.subtract(inherited).normalize();
        if (age > AirRole.RELEASE) forward = forward.lerp(offset.normalize(), role.turn * .4).normalize();
        double speed = role.pace(age) * .075;
        return inherited.add(forward.scale(speed));
    }
}
