package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Two straight Minecraft animation segments ending at a fixed block marker. */
final class FleetArc {
    static final int RISE=100;
    static final double SPEED=2.5;
    static Vec3 step(Vec3 pos,Vec3 mark,double apex,boolean climbing){
        if(climbing)return new Vec3(0,Math.clamp(apex-pos.y,0,SPEED),0);
        Vec3 delta=mark.subtract(pos);
        return delta.lengthSqr()>9?delta.normalize().scale(3):delta;
    }
}
