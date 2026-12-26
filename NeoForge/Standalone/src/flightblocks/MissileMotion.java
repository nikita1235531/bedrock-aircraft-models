package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Arcade positions in blocks and server ticks. No client or world state. */
final class MissileMotion {
    static final int AIR_TICKS=1050, MAP_TICKS=12_000;
    static int drop(Weapon w){
        return w==Weapon.KH59M?12:StormMotion.END_FRAME;
    }

    // Only the release vector is persisted. Replaying a frame after a chunk stall is deterministic.
    static Vec3 drift(Vec3 axis,Vec3 velocity){
        return new Vec3(velocity.x+axis.x*.1,0,velocity.z+axis.z*.1);
    }
    static Vec3 release(Weapon w,Vec3 origin,Vec3 drift,int frame){
        return origin.add(drift.scale(frame)).add(0,fall(w,frame),0);
    }
    static double fall(Weapon w,int frame){
        return w==Weapon.KH59M?-6d*frame/drop(w):StormMotion.offsetY(frame);
    }
    private static double offset(Weapon w){
        return fall(w,drop(w));
    }
    // Even a nearby pin on a tall cliff needs enough frames for the vertical animation.
    private static int transition(Weapon w,Vec3 start,Vec3 end){
        double delta=end.y-start.y-offset(w);
        return Math.max(10,(int)Math.ceil(Math.max(delta+32,-delta)/6));
    }
    static int duration(Weapon w,Vec3 start,Vec3 end){
        return drop(w)+Math.max(2*transition(w,start,end),(int)Math.ceil(start.distanceTo(end)/4));
    }
    static Vec3 map(Weapon w,Vec3 start,Vec3 end,int tick){
        int drop=drop(w);
        double offset=offset(w);
        if(tick<=drop)return start.add(0,fall(w,tick),0);
        int flight=duration(w,start,end)-drop;
        double t=Math.min(1,(tick-drop)/(double)flight);
        double ramp=Math.min(.5,Math.max(80.,transition(w,start,end))/flight);
        double cruise=Math.max(start.y+offset,end.y+32);
        double y=cruise+(start.y+offset-cruise)*smooth(1-t/ramp)
            +(end.y-cruise)*smooth(1-(1-t)/ramp);
        return new Vec3(start.x+(end.x-start.x)*t,y,start.z+(end.z-start.z)*t);
    }
    private static double smooth(double t){
        t=Math.clamp(t,0.,1.);
        return t*t*(3-2*t);
    }
    static Vec3 chase(AirRole role,Vec3 pos,Vec3 look,Vec3 goal,int age,double remaining){
        Vec3 delta=goal.subtract(pos);
        double step=Math.min(remaining,Math.min(delta.length(),role.pace(age)));
        Vec3 dir=look.lerp(delta.normalize(),role.turn*smooth((age-AirRole.RELEASE)/6.)).normalize();
        return pos.add(dir.scale(step));
    }
}
