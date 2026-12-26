package flightblocks;

import net.minecraft.world.phys.Vec3;

final class AirRound {
    // A real strike destroys a full hull. A nearby burst can leave a damaged survivor.
    static float remainingDamage(float before,float now,boolean direct,boolean nearby){
        if(now<=0||before<=0)return 0;
        float hit=direct?100f:nearby?65f:0f;
        return Math.clamp(hit-Math.max(0,before-now),0f,now);
    }

    static double firstContact(Iterable<PlaneCollision.OBB> parts,Vec3 start,Vec3 end){
        double first=Double.POSITIVE_INFINITY;
        for(var box:parts)first=Math.min(first,box.entry(start,end));
        return first;
    }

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
