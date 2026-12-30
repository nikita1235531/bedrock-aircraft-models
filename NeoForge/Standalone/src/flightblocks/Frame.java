package flightblocks;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Points of an airframe: x right, y up from the ground, z back. It knows nothing of the entity, so tests can use it alone. */
final class Frame {
    static Vec3 eye(int variant,boolean second){
        return switch(variant){
            case 0,1->new Vec3(0,2.94,-4.04);
            case 2,3->new Vec3(second?.40:-.40,3.469,-5.94);
            case 4->second?new Vec3(0,3.788,-3.44):new Vec3(0,3.65,-4.85);
            case 9->new Vec3(0,2.981,-5.65);
            case 8->new Vec3(0,2.70,-3.72);
            case 7->new Vec3(0,2.90,-3.75);
            case 5->new Vec3(0,3.638,-4.78);
            default->new Vec3(second?.3875:-.3875,3.438,-4.72);
        };
    }
    static final float AXIS=2.4f;
    static Quaternionf attitude(float yaw,float pitch,float roll){
        return new Quaternionf().rotationYXZ((180-yaw)*Mth.DEG_TO_RAD,-pitch*Mth.DEG_TO_RAD,-roll*Mth.DEG_TO_RAD);
    }
    static Vec3 transform(Vec3 point,Quaternionf rotation){
        var v=rotation.transform(point.add(0,-AXIS,0).toVector3f());
        return new Vec3(v.x,v.y+AXIS,v.z);
    }
    private Frame(){}
}
