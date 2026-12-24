package flightblocks;

import net.minecraft.world.phys.Vec3;

/** Arcade positions in blocks and server ticks. No client or world state. */
final class MissileMotion {
    static final int AIR_TICKS=1050, MAP_TICKS=12_000;
    static int drop(Weapon w){
        return switch(w){
            case KH25 -> 9;
            case KH29 -> 13;
            case KH31 -> 8;
            case AGM65 -> 11;
            case KH59M -> 12;
            default -> StormMotion.END_FRAME;
        };
    }
    // Absolute game positions, sampled once so waiting for chunks never advances the animation.
    static Vec3[] separation(Weapon w,Vec3 start,Vec3 axis,Vec3 velocity){
        int frames=Math.min(drop(w),12);
        var nativePath=AmwSupport.release(axis,velocity,frames);
        Vec3[] path=new Vec3[frames+1];
        for(int i=0;i<=frames;i++){
            // Keep the existing vertical keyframes in standalone worlds, carrying
            // the aircraft's horizontal motion into the initial release.
            double drift=i*(1-i/(2d*frames));
            var relative=nativePath!=null?nativePath[i]:
                new Vec3(velocity.x*drift,fall(w,i),velocity.z*drift);
            path[i]=start.add(relative);
        }
        return path;
    }
    static double fall(Weapon w,int frame){
        return w.foldingCruise()?StormMotion.offsetY(frame):-6d*frame/drop(w);
    }
    private static double offset(Weapon w){
        return !w.foldingCruise()?-6:StormMotion.offsetY(drop(w));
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
