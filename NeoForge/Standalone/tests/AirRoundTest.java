package flightblocks;

import net.minecraft.world.phys.Vec3;

public final class AirRoundTest {
    public static void main(String[] args) {
        Vec3 carrier = new Vec3(0, 0, 3);
        Vec3 forward = new Vec3(0, 0, 1);
        for (AirRole role : AirRole.values()) {
            Vec3 offset = new Vec3(0, 0, 42);
            Vec3 motion = carrier.add(forward.scale(.15));
            int age = 0;
            while (offset.z > 2 && age < 150) {
                motion = AirRound.practiceStep(role, carrier, motion, offset, ++age);
                Vec3 relative = motion.subtract(carrier);
                assert !AirRound.passed(relative, offset, age);
                offset = offset.subtract(relative);
            }
            assert age > AirRole.RELEASE && age < 150 : role;
            Vec3 dodge = new Vec3(18, 0, 0);
            Vec3 next = AirRound.practiceStep(role, carrier, motion, dodge, age).subtract(carrier);
            assert next.x > 0 && next.z > next.x : role;
            assert AirRound.passed(next, new Vec3(0,0,-12), age);
            assert !AirRound.passed(next, new Vec3(0,0,-12), 1);
            if (role.handoff > 0) {
                assert !role.independent(role.handoff - 1);
                assert role.independent(role.handoff);
            } else assert !role.independent(150);
        }
        System.out.println("Air round checks passed for " + AirRole.values().length + " roles");
    }
}
