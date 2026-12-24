package flightblocks;

import net.minecraft.world.phys.Vec3;

final class CartPush {
    static double distance(Weapon w){return CartFit.of(w).length()*.5+.84;}
    static Vec3 step(Vec3 cart,Vec3 player,float heading,Weapon w){
        var forward=Vec3.directionFromRotation(0,heading);
        Vec3 delta=player.add(forward.scale(distance(w))).subtract(cart).multiply(1,0,1);
        double limit=w==null?.34:w.ground()?.24:.28;
        return delta.lengthSqr()<.0001?Vec3.ZERO:delta.scale(Math.min(1,limit/delta.length()));
    }
}
