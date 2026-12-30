package flightblocks;

import org.joml.Quaterniond;
import org.joml.Vector3d;
import static java.lang.Math.*;

/**
 * Flight at 20 steps per second. The body frame is left, up, forward.
 * Lift, drag, thrust and weight act on the aircraft, and a fly-by-wire law turns the stick into load factor and roll rate:
 * the bank stays where the pilot leaves it, a turn needs both bank and pull, and every turn costs speed.
 */
final class Dynamics {
    /** Weight. A little more than real, so that turns fit into the render distance. */
    static final double G=.028;
    private static final double EMPTY=.95, FLAPS=.25, WAVE=.25;
    final Quaterniond pose=new Quaterniond();
    final Vector3d velocity=new Vector3d(),rates=new Vector3d();
    final FlightEnvelope envelope=new FlightEnvelope();
    final FlightProfile profile;
    final Turbofan engine;
    double stores,storeMoment,clearance=Double.POSITIVE_INFINITY,fuel;
    /** Height of the wheels above the ground, infinite when far. */
    double height=Double.POSITIVE_INFINITY;
    private double climbed=99;
    double yaw,pitch,roll,load=1;
    /** Angle of attack in degrees, for instruments and tests. */
    double attack;
    private final int variant;
    private final Handling handling;
    private final double parasite,induced,stallAngle;
    private double density=1,bank,elevator,asymmetry,brakeTravel,finAuthority=1;

    Dynamics(int type){
        variant=type;
        handling=Handling.of(type);
        profile=FlightProfile.of(type);
        engine=new Turbofan(profile);
        stallAngle=toRadians(profile.stallDegrees());
        // Drag follows from two known points: top speed in level flight, and the turn the aircraft can hold without slowing down.
        double thrust=(profile.dry()+profile.boost())/EMPTY,corner=.75*profile.limit();
        double top=pressure(profile.limit(),0)/EMPTY,turn=pressure(corner,0)/EMPTY,share=.5625/(1+WAVE);
        induced=thrust*(1-share)/(profile.sustained()*profile.sustained()/turn-share/top);
        parasite=thrust*EMPTY-EMPTY*induced/top;
    }
    void payload(Weapon[] slots,int[] racks){
        stores=storeMoment=0;
        double speed=velocity.length()*72;
        for(int i=0;i<slots.length;i++){
            double mass=slots[i].weight();
            for(int mask=racks[i];mask!=0;mask&=mask-1){
                int station=Integer.numberOfTrailingZeros(mask);
                stores+=mass;
                storeMoment+=mass*Weapon.mount(variant,i,station,speed).x;
            }
        }
    }
    void altitude(double y){density=exp(-clamp(y-64,0.,3600.)/4500.);}
    void damage(float difference,float fins){
        asymmetry+=.16*(difference-asymmetry);
        finAuthority=fins;
    }
    float aileron(){return (float)bank;}
    float elevator(){return (float)elevator;}
    double mass(){return EMPTY+.10*clamp(fuel,0.,1.)+.008*stores;}
    /** Lift available at the best angle of attack, in weights of the reference aircraft. */
    private double pressure(double speed,double gear){
        double stall=profile.stall();
        return speed*speed/(stall*stall)*(1-.25*profile.sweep(speed))*(1+FLAPS*gear);
    }
    static double ease(double x){
        x=clamp(x,0.,1.);
        return x*x*(3-2*x);
    }
    /** Share of the maximum lift against the angle of attack in stall angles. */
    static double lift(double r){
        double size=abs(r),attached=size*(1.25-.25*size*size);
        if(size<=1)return copySign(attached,r);
        double torn=.72*exp(-(size-1)*.35);
        return copySign(1+(torn-1)*ease((size-1)/.45),r);
    }
    private static double angleFor(double share){
        double size=min(abs(share),1),r=size;
        for(int i=0;i<5;i++)r=size/(1.25-.25*r*r);
        return copySign(r,share);
    }
    private double servo(double current,double target){
        double response=profile.response();
        return current+clamp(response*.31*(clamp(target,-1.,1.)-current),-.155*min(response,1),.155*min(response,1));
    }
    void orient(double heading,double tilt,double rotation){
        yaw=heading;pitch=tilt;roll=rotation;
        pose.rotationYXZ(-toRadians(yaw),toRadians(pitch),toRadians(roll));
    }
    static boolean groundCrash(boolean grounded,boolean collision,double vy,double gear,double pitch,double roll){
        if(grounded||!collision||vy>=0)return false;
        return vy<-.5||gear<.95||abs(pitch)>25||abs(roll)>30;
    }
    /** Thin air and shock waves set the top speed. Only a steep dive gets past it, and not far. */
    void limitSpeed(){
        double max=profile.limit()*1.06;
        if(velocity.lengthSquared()>max*max)velocity.normalize(max);
    }
    private double drag(double speed,double gear){
        double m=speed/profile.limit(),wave=1+WAVE*ease((m-.85)/.15)+5*max(0,m-1);
        double external=variant==FlightBlocks.F22?0:stores;
        double straight=profile.sweep(profile.limit())>0?.22*(1-profile.sweep(speed)):0;
        return density*m*m*(parasite*(wave/(1+WAVE)+straight)+.40*gear+1.1*brakeTravel*handling.drag()/.0045+.011*external);
    }

    void step(double x,double y,double throttle,boolean brake,double gear,boolean ground){
        // A centred stick keeps the bank. Only the last few degrees are trimmed out.
        double trim=ground?0:ease((.05-abs(x))/.04)*ease((9-abs(roll))/4)*ease((40-abs(pitch))/15);
        bank=servo(bank,x+trim*clamp(-roll*.045-rates.z*2.2,-.3,.3));
        elevator=servo(elevator,y);
        engine.tick(clamp(throttle,0.,1.1));
        brakeTravel+=((brake?1:0)-brakeTravel)*.25;
        if(ground)roll(gear);else fly(gear);
        limitSpeed();
    }

    /** The runway under the tail turns the nose down by some degrees. */
    void lowerNose(double degrees){
        pose.rotateX(toRadians(degrees)).normalize();
        rates.x=max(rates.x,0);
        pitch+=degrees;
    }
    private void fly(double gear){
        Vector3d v=pose.transformInverse(velocity,new Vector3d()),weight=pose.transformInverse(new Vector3d(0,-G,0));
        double speed=v.length(),flow=max(speed,1e-6),alpha=atan2(-v.y,v.z),slip=asin(clamp(v.x/flow,-1.,1.));
        if(speed<.05)alpha=slip=0;
        attack=toDegrees(alpha);
        double mass=mass(),q=density*pressure(speed,gear)/mass;
        envelope.update(attack,profile.stallDegrees(),v.x+.3*asymmetry-.45*bank+.012*storeMoment,elevator,speed*sqrt(density),
            profile.limit(),clearance,roll,pitch,false);
        double spin=abs(envelope.spin),ratio=alpha/stallAngle;
        double cl=lift(ratio)*cos(slip)*(1-.48*spin)*(1+.12*envelope.cushion);

        // Forces, in accelerations.
        double wing=G*q*cl,plane=max(hypot(v.y,v.z),1e-6);
        double resistance=G*(drag(speed,gear)/mass+induced*q*cl*cl*(1-.32*envelope.cushion)
            +q*(1.35*pow(sin(alpha),2)*ease((abs(ratio)-1)/.6)+.55*pow(sin(slip),2)+.35*spin));
        double side=-G*q*.42*clamp(slip/stallAngle,-1.6,1.6);
        double thrust=G*engine.thrust()*pow(density,.8)/mass;
        Vector3d a=new Vector3d(side,wing*v.z/plane,-wing*v.y/plane+thrust).fma(-resistance/flow,v);
        load+=.35*(a.y/G-load);
        a.add(weight);

        // Stick to load factor. Neutral holds the flight path, also in a gentle bank.
        double upright=-weight.y/G,level=hypot(velocity.x,velocity.z)/flow;
        double steady=ease((upright-.34)/.37);
        double neutral=steady*level*level/max(upright,.34)+(1-steady)*upright;
        double most=profile.maxLoad()*max(.7,1-.018*stores),pull=max(0,-elevator),push=max(0,elevator);
        double command=neutral+pow(pull,1.25)*(most-neutral)-push*(neutral+.33*most);
        if(gear<.5&&abs(elevator)<.05&&abs(roll)<10&&abs(velocity.y)<.06*speed)command-=clamp(velocity.y*1.5,-.35,.35);
        double reach=.97;
        if(pull>.95){
            double nozzles=profile.vector()*ease(engine.output()/.9)*ease((profile.stall()*2.3-speed)/.9);
            reach=max(reach+nozzles,profile.limiter()?0:1.17);
        }
        double bite=q*(1+.12*envelope.cushion),wanted=stallAngle*(q>1e-4?angleFor(command/bite):0);
        if(command>=bite)wanted=stallAngle*reach;
        wanted=clamp(wanted,-.6*stallAngle,reach*stallAngle);

        // Turn the nose with the flight path, then close the remaining angle. Weak air means a weak tail.
        double tail=max(ease(q/.75),.5*profile.vector()*engine.output()*ease((q+.2)/.4)),curve=max(speed,.9),error=wanted-alpha;
        double close=copySign(min(min(.16*abs(error),sqrt(.013*abs(error))),.048*profile.response()),error);
        double nose=-tail*(a.y/curve+close)+.02*spin;
        // Close to the runway the tail comes first.
        double room=min(climbed,height);
        if(gear>.5&&room<4)nose=max(nose,-.3*toRadians(profile.tail()+5*max(0,room+4*min(0,velocity.y))+pitch));
        double heading=tail*(a.x/curve+.13*finAuthority*slip)-.022*asymmetry*ease(q/.6)+.10*envelope.spin;
        double grip=ease(q/2.4)*(1-.25*ease((speed/profile.limit()-.85)/.15))*(1-.55*ease((abs(ratio)-.55)/.6));
        double turn=toRadians(profile.rollRate()/20)*bank*max(grip,.4*profile.vector()*engine.output())
            +ease(q/.8)*(.0035*storeMoment*G+.010*asymmetry)-.13*envelope.spin;
        rates.x+=clamp(.55*(nose-rates.x),-.012,.012);
        rates.y+=clamp(.45*(heading-rates.y),-.009,.009);
        rates.z+=clamp(.34*profile.response()*(turn-rates.z),-.022,.022);
        rates.set(clamp(rates.x,-.10,.10),clamp(rates.y,-.07,.07),clamp(rates.z,-.21,.21));

        velocity.add(pose.transform(a));
        climbed=min(99,climbed+velocity.y);
        pose.rotateXYZ(rates.x,rates.y,rates.z).normalize();
        Vector3d angles=pose.getEulerAnglesYXZ(new Vector3d());
        yaw+=IEEEremainder(-toDegrees(angles.y)-yaw,360);
        pitch=toDegrees(angles.x);
        roll=toDegrees(angles.z);
    }

    /** Wheels on the strip. The aircraft leaves it when the wing carries the weight, not before. */
    private void roll(double gear){
        double speed=velocity.length(),mass=mass(),q=density*pressure(speed,gear)/mass;
        envelope.update(0,profile.stallDegrees(),0,0,speed,profile.limit(),clearance,roll,pitch,true);
        double nosewheel=min(speed*2.2,1.7)*(1-.8*ease((speed-.5)/1.5))+.12*ease(speed);
        yaw+=(bank+.18*asymmetry)*nosewheel;
        climbed=0;
        pitch+=.17*(-profile.tail()*min(1,1.5*max(0,-elevator))*ease((speed/profile.stall()-.68)/.27)-pitch);
        orient(yaw,pitch,roll*.7);
        rates.mul(.58);
        attack=-pitch;
        double cl=lift((toRadians(-pitch)+.065)/stallAngle),carried=q*cl;
        double push=G*(engine.thrust()*pow(density,.8)/mass-drag(speed,gear)/mass-induced*q*cl*cl);
        double grip=G*(.018+brakeTravel*1.15)*max(.15,1-carried);
        Vector3d track=new Vector3d(-sin(toRadians(yaw)),0,cos(toRadians(yaw)));
        double drive=max(0,track.dot(velocity)+push-grip);
        // Preserve some lateral momentum while the tyres align with the strip.
        double slip=clamp(track.z*velocity.x-track.x*velocity.z,-drive*.22,drive*.22)*.56;
        boolean airborne=carried>1&&pitch<-2.5;      // the pilot asked for it
        double vertical=airborne?max(.05,velocity.y+G*(carried-1)):min(velocity.y,-.01);
        load+=.35*(1-load);
        velocity.set(track.x*drive+track.z*slip,vertical,track.z*drive-track.x*slip);
    }
}
