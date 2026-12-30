package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Game units are blocks and server ticks. Heat changes accuracy, never trigger state. */
final class GunBallistics {
    static final int RANGE=420;
    static final double SPEED=24,GRAVITY=.045,DRAG=.992;
    int heat;
    void tick(){
        if(heat>0)heat--;
    }
    /** One tick of fire. */
    void shot(){heat=Math.min(100,heat+3);}
    double spread(){return .0015+.0075*heat*heat/10000.;}
    static Vec3 velocity(Vec3 direction,Vec3 motion){return velocity(direction,motion,SPEED);}
    static Vec3 velocity(Vec3 direction,Vec3 motion,double speed){return direction.normalize().scale(speed).add(motion);}
    static Vec3 step(Vec3 velocity){
        return velocity.scale(DRAG).add(0,-GRAVITY,0);
    }
    static Vec3 sight(Vec3 direction,Vec3 motion){
        Vec3 velocity=velocity(direction,motion),point=Vec3.ZERO;
        double left=120;
        for(int i=0;i<8&&left>.001;i++){
            var delta=segment(velocity,left);
            point=point.add(delta);
            left-=delta.length();
            velocity=step(velocity);
        }
        return point;
    }
    static Vec3 segment(Vec3 velocity,double remaining){
        return velocity.scale(Math.min(1,remaining/Math.max(.0001,velocity.length())));
    }
}
