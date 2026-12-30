package flightblocks;

import net.minecraft.world.phys.Vec3;

/**
 * Point-mass flight of one round, in blocks and ticks: a motor that burns out, drag that grows with the square
 * of the speed and falls with the density of the air, weight along the path, and turns that are paid for with
 * speed. Holds no world reference, so the same steps run in the game and in the tests.
 */
final class MissileFlight {
    /** Highest solid surface at a column, or NaN where the terrain is not loaded. */
    interface Terrain { double height(double x,double z); }
    static final double MIN_SPEED=3.4;
    /** Weight along the path. Speeds are about a fifth of the real ones, so gravity is a little stronger to match. */
    static final double GRAVITY=.040;
    static final double DIVE=Math.toRadians(38);

    final MissileProfile profile;
    private final double drag;
    Vec3 pos,velocity,nose;
    /** Where the round really goes. It follows the nose with a delay. */
    Vec3 path;
    private double near=Double.MAX_VALUE;
    private Vec3 slip=Vec3.ZERO;
    double speed,travelled;
    int age,lit=-1;
    boolean terminal;

    MissileFlight(MissileProfile profile,Vec3 pos,Vec3 nose,Vec3 carrier,double range){
        this.profile=profile;
        this.pos=pos;
        if(!profile.air()){
            // Stores leave level. A dive or bank of the carrier must not aim the whole route.
            Vec3 level=new Vec3(nose.x,0,nose.z);
            nose=level.lengthSqr()<1e-6?new Vec3(0,0,1):level.normalize();
        }
        this.nose=path=nose.normalize();
        speed=Math.max(.6,carrier.dot(this.nose));
        slip=carrier.subtract(this.nose.scale(speed));
        velocity=carrier;
        // Coasting from top speed reaches the minimum speed at the published range.
        drag=range>0?Math.log(Math.max(1.05,profile.top()/MIN_SPEED))/range:0;
    }

    /** Air density against sea level. */
    static double density(double y){return Math.clamp(Math.exp((63-y)/900),.40,1.05);}
    /**
     * Turn rate in degrees per tick. A slow round lacks lift and a fast one meets the load limit of its airframe,
     * so it turns best a little below top speed. Thin air takes lift away.
     */
    double agility(){
        double x=speed/profile.top(),lift=Math.pow(density(pos.y),.6)*x/.8;
        double wings=Math.clamp(1.2*Math.min(lift,.8/Math.max(x,.1)),.22,1.2);
        // Vanes in the jet turn the round even where the wings do not carry yet.
        return profile.turn()*(lit>=0&&lit<profile.burn()?Math.max(wings,profile.traits().vector()):wings);
    }

    /** Kinematics limit: a spent motor and a slow airframe can no longer follow a jet. */
    boolean exhausted(){return lit>=0&&!profile.burning(lit)&&speed<MIN_SPEED*.82;}

    /** Point where a round at the current speed meets a target that holds its velocity. */
    static Vec3 intercept(Vec3 from,double speed,Vec3 target,Vec3 motion){
        Vec3 delta=target.subtract(from);
        double a=motion.lengthSqr()-speed*speed,b=2*delta.dot(motion),c=delta.lengthSqr();
        double time;
        if(Math.abs(a)<1e-6)time=b>=-1e-6?0:-c/b;
        else{
            double root=b*b-4*a*c;
            if(root<0)return target;
            root=Math.sqrt(root);
            double first=(-b-root)/(2*a),second=(-b+root)/(2*a);
            time=first>0&&second>0?Math.min(first,second):Math.max(first,second);
        }
        // Long predictions amplify every wiggle of the target.
        return time>0?target.add(motion.scale(Math.min(time,90))):target;
    }

    void air(Vec3 target,Vec3 motion){
        if(!released()){release();return;}
        near=target.distanceTo(pos);
        propel();
        Vec3 aim=intercept(pos,Math.max(speed,MIN_SPEED),target,motion).subtract(pos);
        double distance=aim.length();
        if(profile.loft()>0&&distance>700){
            double lift=Math.toRadians(profile.loft())*Math.min(1,(distance-700)/900);
            aim=aim.add(0,distance*Math.tan(lift),0);
        }
        aim=swing(aim,distance);
        steer(aim,agility()*ease((age-profile.ignition())/7.));
        advance();
    }

    /** No guidance. The round keeps its heading, loses speed and noses over. */
    void coast(){
        if(!released()){release();return;}
        propel();
        // Nothing holds the nose up any more: it follows the falling path.
        steer(nose.add(0,-.03,0),Math.clamp(Math.toDegrees(GRAVITY/Math.max(1,speed))*2.2,.4,2.4));
        advance();
    }

    void ground(Vec3 target,Terrain terrain){
        if(!released()){release();return;}
        propel();
        Vec3 delta=target.subtract(pos);
        double flat=Math.hypot(delta.x,delta.z),range=delta.length();
        double slope=Math.atan2(delta.y,Math.max(.01,flat));
        double pitch;
        switch(profile.mode()){
            case CRUISE -> {
                // A short climb before the target, then a steep dive onto the pin.
                double popup=Math.max(55,speed*16);
                double dive=Math.toRadians(profile.traits().dive()),rise=popup*.42*Math.tan(dive);
                // A flat approach starts early, so the last leg keeps its small angle.
                double start=dive<.6?Math.max(popup*.42,Math.min(160,(pos.y-target.y)/Math.tan(dive))):popup*.42;
                if(flat<start||terminal&&slope<-DIVE)terminal=true;
                if(terminal)pitch=slope;
                else if(dive>=.6&&flat<popup*(1.5+Math.max(0,dive-.75)*1.6))pitch=follow(terrain,flat,Math.max(profile.height(),target.y+Math.max(popup*.40*Math.min(1,dive/.75),rise)-ground(terrain)));
                else pitch=follow(terrain,flat,profile.height());
            }
            case HIGH -> {
                double top=Math.max(target.y,ground(terrain))+profile.height();
                if(slope<-Math.toRadians(27)||flat<70)terminal=true;
                pitch=terminal?slope:Math.clamp(Math.atan2(top-pos.y,55),-.35,.95);
            }
            default -> {
                terminal=flat<speed*14||slope<-Math.toRadians(30);
                pitch=terminal?slope:Math.max(slope+Math.toRadians(profile.traits().hump())*ease((flat-speed*14)/160),clear(terrain,flat-10,5));
            }
        }
        // A ridge between the missile and the pin delays the dive.
        if(terminal)pitch=Math.max(pitch,clear(terrain,flat-9,2.5));
        double turn=profile.turn()*Math.max(.3,ease((age-profile.ignition())/14.));
        // Never orbit a pin inside the turning circle.
        if(range<150)turn=Math.min(16,Math.max(turn,Math.toDegrees(speed/Math.max(4,range*.42))));
        // Snaking on the last leg spoils the aim of a gun, a swinging beam rider corrects all the time.
        double yaw=Math.toRadians(profile.traits().weave())*(open(terrain)?1:0)*Math.sin(age*.24)*ease((flat-90)/60)*ease((520-flat)/160)
            +Math.toRadians(profile.traits().hunt())*Math.sin(age*.42)*ease((flat-70)/90);
        course(delta.x*Math.cos(yaw)+delta.z*Math.sin(yaw),delta.z*Math.cos(yaw)-delta.x*Math.sin(yaw),pitch,turn);
        advance();
    }

    /** A command guided round never sits still on its beam. */
    private Vec3 swing(Vec3 aim,double distance){
        double hunt=Math.toRadians(profile.traits().hunt())*ease((distance-60)/120);
        if(hunt<1e-4)return aim;
        Vec3 side=new Vec3(aim.z,0,-aim.x);
        return aim.add(side.scale(hunt*Math.sin(age*.55))).add(0,distance*hunt*Math.cos(age*.47),0);
    }
    /** Attitude for the eye: the round shudders while its fins catch the air. */
    Vec3 attitude(){
        if(lit<0||lit>26)return nose;
        double kick=Math.toRadians(3.4)*(1.25-profile.traits().grip())/.5*Math.exp(-lit/6.);
        Vec3 side=new Vec3(-nose.z,0,nose.x);
        return nose.add(side.scale(kick*Math.sin(lit*1.15))).add(0,kick*.8*Math.sin(lit*.9+.6),0).normalize();
    }

    boolean released(){return age>=profile.ignition();}
    private void release(){
        age++;
        // The rack throws the store clear, then the motor starts below the wing.
        double fall=profile.air()?-.14*Math.min(3,age):-Math.min(.62,.075*age);
        speed*=.997;
        if(!profile.air())slip=slip.scale(.86);
        // A cell in the ground throws its round up instead, a little slower every tick.
        if(nose.y>.9){fall=0;slip=slip.subtract(nose.scale(slip.dot(nose)));velocity=nose.scale(Math.max(.3,1.2-.055*age)).add(slip);}
        else velocity=nose.scale(speed).add(slip).add(0,fall,0);
        pos=pos.add(velocity);
        travelled+=velocity.length();
        if(released()){lit=0;slip=slip.add(0,fall,0);}
    }
    private void propel(){
        age++;
        lit++;
        double top=profile.top(),air=density(pos.y),weight=GRAVITY*nose.y;
        if(profile.jet()){
            // The turbojet has thrust in hand to hold its speed, it only sags in a climb.
            speed+=lit<profile.burn()?Math.clamp(top-speed,-.03*speed,profile.thrust()):(top-speed)*.04;
            speed-=weight*.6;
            return;
        }
        double resist=profile.air()?drag*air*speed*speed:.0030*air*speed*speed/top;
        if(lit<profile.burn()){
            // Propellant burns off and the round gets lighter. Less drag up high allows a higher speed at burnout.
            double push=profile.thrust()*(.88+.30*lit/profile.burn())*stage(),best=top*Math.min(1.12,Math.pow(air,-.25));
            speed+=Math.clamp(best-speed+resist,-resist,push+resist)-resist;
        }else if(profile.sustain()>0)speed+=(profile.sustain()*(near<700?1:profile.traits().reserve())-speed)*.05;   // ramjet, holds until the round is spent
        else speed-=resist;
        speed=Math.max(profile.air()?.6:top*.62,speed-weight);
    }
    /** Thrust against the average of the whole burn. Both stages together give the same push as a single one. */
    private double stage(){
        var t=profile.traits();
        if(t.stage()==0)return 1;
        if(lit<t.stage())return t.boost();
        if(lit<t.stage()+t.gap())return 0;
        return Math.max(.25,(profile.burn()-t.boost()*t.stage())/Math.max(1,profile.burn()-t.stage()-t.gap()));
    }
    private void steer(Vec3 aim,double limit){
        double length=aim.length();
        if(length<1e-6)return;
        aim=aim.scale(1/length);
        double angle=Math.acos(Math.clamp(nose.dot(aim),-1,1));
        double step=Math.min(angle,Math.toRadians(limit));
        if(angle<1e-6)return;
        nose=rotate(nose,aim,step,angle);
        // Induced drag grows with the square of the load: corrections are cheap, a hard turn costs a lot, more so up high.
        if(profile.air())speed*=1-Math.min(.06,1.05*step*step/density(pos.y));
    }
    // Yaw and pitch turn apart. The shortest arc to a pin behind the carrier leads through the ground.
    private void course(double dx,double dz,double pitch,double limit){
        double max=Math.toRadians(limit),flat=Math.hypot(nose.x,nose.z);
        double yaw=Math.atan2(nose.x,nose.z),climb=Math.atan2(nose.y,flat);
        double error=dx*dx+dz*dz<1e-6?0:Math.IEEEremainder(Math.atan2(dx,dz)-yaw,2*Math.PI);
        if(Math.abs(error)>Math.toRadians(50)&&pitch<0)pitch=0;
        yaw+=Math.clamp(error,-max,max);
        climb+=Math.clamp(pitch-climb,-max,max);
        climb=Math.clamp(climb,-1.5,1.4);
        nose=new Vec3(Math.sin(yaw)*Math.cos(climb),Math.sin(climb),Math.cos(yaw)*Math.cos(climb));
    }
    static Vec3 rotate(Vec3 from,Vec3 to,double step,double angle){
        double sin=Math.sin(angle);
        if(sin<1e-4){
            if(angle<1)return to;
            Vec3 side=Math.abs(from.y)<.9?new Vec3(-from.z,0,from.x):new Vec3(1,0,0);
            return from.scale(Math.cos(step)).add(side.normalize().scale(Math.sin(step))).normalize();
        }
        return from.scale(Math.sin(angle-step)/sin).add(to.scale(Math.sin(step)/sin)).normalize();
    }
    private void advance(){
        slip=slip.scale(.82);
        double angle=Math.acos(Math.clamp(path.dot(nose),-1,1));
        path=angle<1e-5?nose:rotate(path,nose,angle*profile.traits().grip(),angle);
        velocity=path.scale(speed).add(slip);
        pos=pos.add(velocity);
        travelled+=velocity.length();
    }

    /** Room to swing sideways without meeting a slope. */
    private boolean open(Terrain terrain){
        if(profile.traits().weave()<=0)return false;
        for(double ahead=0;ahead<=60;ahead+=15)for(int side=-1;side<=1;side+=2){
            double h=terrain.height(pos.x+nose.x*ahead+nose.z*side*24,pos.z+nose.z*ahead-nose.x*side*24);
            if(!(h+4<pos.y))return false;
        }
        return true;
    }
    private double ground(Terrain terrain){
        double h=terrain.height(pos.x,pos.z);
        return Double.isNaN(h)?pos.y-profile.height():h;
    }
    /** Lowest pitch that clears everything ahead. Negative where the ground falls away. */
    private double clear(Terrain terrain,double reach,double margin){
        double need=-Math.PI/2,length=Math.hypot(nose.x,nose.z);
        if(length<1e-3)return need;
        double dx=nose.x/length,dz=nose.z/length,limit=Math.min(reach,Math.max(48,speed*22));
        for(double s=4;s<=limit;s+=s<40?4:8){
            double h=terrain.height(pos.x+dx*s,pos.z+dz*s);
            if(Double.isNaN(h))continue;
            need=Math.max(need,Math.atan2(h+margin-pos.y,s));
        }
        return Math.min(need,Math.toRadians(68));
    }
    private double follow(Terrain terrain,double flat,double height){
        double h=terrain.height(pos.x,pos.z);
        double known=Double.isNaN(h)?Double.NaN:h;
        double dx=nose.x,dz=nose.z,length=Math.max(1e-3,Math.hypot(dx,dz));
        boolean blind=false;
        for(double s=8;s<=Math.min(flat,64);s+=8){
            double next=terrain.height(pos.x+dx/length*s,pos.z+dz/length*s);
            if(Double.isNaN(next))blind|=s<=40;
            else known=Double.isNaN(known)?next:Math.max(known,next);
        }
        // Without terrain data ahead, hold a safe height instead of guessing.
        double want=Double.isNaN(known)?Math.max(pos.y,170):known+height;
        if(blind)want=Math.max(want,Math.min(170,pos.y+20));
        double level=Math.clamp(Math.atan2(want-pos.y,38),-Math.toRadians(24),Math.toRadians(45));
        return Math.max(level,clear(terrain,flat,height*.62));
    }
    /** Chance that a salvo pulls the seeker away. A crossing target helps, a tail chase at close range does not. */
    static double seduction(double resistance,double distance,Vec3 nose,Vec3 motion){
        double range=Math.clamp((distance-24)/160,.15,1);
        double crossing=motion.lengthSqr()<.01?.5:1-Math.abs(nose.dot(motion.normalize()));
        return Math.clamp((1-resistance)*(.62+.5*crossing)*range,0,.95);
    }

    private static double ease(double t){
        t=Math.clamp(t,0.,1.);
        return t*t*(3-2*t);
    }
}
