package flightblocks;

import net.minecraft.world.phys.Vec3;

public final class AirRoundTest {
    public static void main(String[] args) {
        assert AirRound.remainingDamage(100,100,true,false)==100;
        assert AirRound.remainingDamage(100,72,true,true)==72;
        assert AirRound.remainingDamage(100,100,false,true)==65;
        assert AirRound.remainingDamage(100,78,false,true)==43;
        assert AirRound.remainingDamage(100,30,false,true)==0;
        assert AirRound.remainingDamage(35,35,false,true)==35;
        assert AirRound.remainingDamage(100,0,true,true)==0;
        assert AirRound.remainingDamage(100,100,false,false)==0;
        for(int yaw:new int[]{0,90,-90,179}){
            for(double descent:new double[]{-6,-3,-1,0,1.5}){
                Vec3 velocity=Vec3.directionFromRotation(0,yaw).scale(3).add(0,descent,0);
                var release=CruiseRelease.of(yaw,velocity);
                var flight=new ru.player.cruisemissiles.missile.MountedReleaseFlight(
                    release.forward(),release.inherited(),CruiseRelease.DELAY);
                Vec3 step=flight.initial;
                double altitude=80;
                while(!flight.finished()){
                    step=flight.step(step,2.0);
                    assert step.dot(release.forward())>0;
                    altitude+=step.y;
                    assert altitude>60;
                }
                assert flight.engineActive()&&Math.abs(step.y)<1e-6;
            }
        }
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
