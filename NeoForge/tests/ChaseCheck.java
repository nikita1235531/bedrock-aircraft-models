package flightblocks;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.Vec2;

public final class ChaseCheck {
    public static void main(String[] args) {
        var start = new Vec3(0,2,-10);
        var end = new Vec3(0,2,10);
        for (int fps : new int[]{30,60,144}) {
            Vec3 arm = start;
            for (int i=0; i<fps; i++) {
                arm = ChaseView.blend(arm,end,1-Math.exp(-12.0/fps));
                assert arm.length()>10 && arm.length()<10.3;
            }
            assert arm.distanceTo(end)<.001;
        }
        var eye = new Vec3(4,8,-9);
        Vec2 angles = Vec2.ZERO;
        for(int i=-100;i<=100;i++) {
            Vec3 target = new Vec3(i,2,12);
            angles = ChaseView.aim(eye,target,angles);
            assert Vec3.directionFromRotation(angles.y,angles.x).normalize().dot(target.subtract(eye).normalize())>.99999;
        }
        assert ChaseView.aim(eye,eye,angles)==angles;
        System.out.println("Chase, opposite shots and fixed camera OK");
    }
}
