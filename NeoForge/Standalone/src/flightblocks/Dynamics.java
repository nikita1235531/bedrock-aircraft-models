package flightblocks;

import static java.lang.Math.*;
import org.joml.Quaterniond;
import org.joml.Vector3d;

final class Dynamics {
    static final double G=.06;
    final Quaterniond pose=new Quaterniond();
    final Vector3d velocity=new Vector3d(),rates=new Vector3d();
    final AeroSurface left,right,tail,fin;
    private final boolean delta;
    final FlightEnvelope envelope=new FlightEnvelope();
    double stores, storeMoment, clearance=Double.POSITIVE_INFINITY;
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
    double fuel;
    private final double agility;
    final FlightProfile profile;
    final Turbofan engine;
    private double density=1;
    void altitude(double y){
        density=exp(-clamp(y-64,0.,3600.)/4500.);
    }
    private final int variant;
    private final Handling handling;
    double yaw,pitch,roll,load=1;
    private double bank,elevator,asymmetry,brakeTravel;
    private final double response;
    private int rotationTicks;
    private double finAuthority=1;
    void damage(float difference,float fins){
        asymmetry+=.16*(difference-asymmetry);
        finAuthority=fins;
    }
    float aileron(){return (float)bank;}
    float elevator(){return (float)elevator;}
    private static double ease(double x){
        x=clamp(x,0.,1.);
        return x*x*(3-2*x);
    }
    private double servo(double current,double target){
        // Limit travel on abrupt key reversals but keep small mouse corrections responsive.
        return current+clamp(response*.31*(clamp(target,-1.,1.)-current),-.155*min(response,1),.155*min(response,1));
    }
    Dynamics(int type){
        delta=type==FlightBlocks.RAFALE;
        variant=type;
        handling=Handling.of(type);
        agility=handling.turn();
        response=handling.response();
        profile=FlightProfile.of(type);
        engine=new Turbofan(profile);
        left=new AeroSurface(1.45,.045,profile.wing(),profile.aspect(),.28,false,profile.stallDegrees());
        right=new AeroSurface(-1.45,.045,profile.wing(),profile.aspect(),.28,false,profile.stallDegrees());
        tail=new AeroSurface(0,-1.85,.007,3,.44,false);
        fin=new AeroSurface(0,-1.55,.006,2.4,.35,true);
    }
    void orient(double heading,double tilt,double rotation){
        yaw=heading; pitch=tilt; roll=rotation;
        pose.rotationYXZ(-toRadians(yaw),toRadians(pitch),toRadians(roll));
    }
    private record Forces(Vector3d force,Vector3d torque){}
    private Forces sample(Vector3d v,Vector3d w,double power,double braking,double gear){
        Vector3d force=new Vector3d(), torque=new Vector3d();
        double sweep=profile.sweep(v.length());
        double spin=envelope.spin;
        double wingScale=1-.19*sweep;
        double mass=profile.mass()+.009*stores+.055*clamp(fuel,0.,1.);
        double trim=clamp(G*mass/(3.7*profile.wing()*wingScale*density*max(3,v.z*v.z)),.018,.16);
        // Ease the nose down into a glide as the engines wind down.
        double glide=1-ease(power/.48);
        trim*=1-.15*glide;
        double authority=agility*profile.controlScale(v.length()*sqrt(density))/(1+stores*.018+.075*v.lengthSquared());
        double aileron=bank*.45*authority*handling.roll();
        double liftScale=wingScale*(1+.12*envelope.cushion)*(1-.48*abs(spin));
        left.add(v,w,aileron,trim,force,torque,liftScale);
        right.add(v,w,-aileron,trim,force,torque,liftScale);
        tail.add(v,w,elevator*.64*authority*handling.pitch()*Handling.pitchBoost(variant,v.length(),power),0,force,torque);
        fin.add(v,w,0,0,force,torque);
        // Extra drag from pulling hard and rolling. Swept wings trade lift for less drag.
        double induced=profile.turnDrag()*(elevator*elevator+.18*bank*bank);
        double external=variant==FlightBlocks.F22?0:stores;
        double drag=profile.drag()*(1-.15*sweep)+.0016*gear+external*.000055
            +induced*(1-.32*envelope.cushion)+braking*handling.drag()+.009*abs(spin)
            +envelope.speedDrag;
        force.fma(-drag*v.length(),v).mul(density);
        torque.mul(density);
        // Avoid a sudden jump from full acceleration to a hard cap.
        double nearLimit=ease((v.length()/profile.limit()-.84)/.16);
        force.z+=engine.thrust()*pow(density,.8)*(1-.095*nearLimit);
        force.div(mass);
        force.add(pose.transformInverse(new Vector3d(0,-G,0)));
        // Assist control at low dynamic pressure, damp rates as speed builds.
        double flow=clamp(v.length()*sqrt(density)/1.25,0.,1.);
        torque.mul(.58,.42*finAuthority,.48);
        // Mount coordinates point right, unlike the solver's left axis.
        torque.z+=.00016*storeMoment*flow;
        torque.y-=.0038*asymmetry;
        torque.z+=.0018*asymmetry*flow;
        torque.add(.009*elevator*flow*handling.pitch(),-.003*bank*flow,.015*bank*flow*handling.roll()).fma(-.18,w);
        double neutral=clamp(1-abs(elevator)*7,0.,1.)*flow;
        torque.x-=neutral*(.16*w.x+clamp(toRadians(pitch-3*glide)*cos(toRadians(roll))*.06,-.015,.015));
        // Separated airflow magnifies an existing sideslip and fades on recovery.
        double stall=ease((abs(atan2(v.y,max(.1,v.z)))-toRadians(profile.stallDegrees()))/.39)*flow;
        double slip=clamp(v.x*.6+asymmetry,-1.,1.);
        torque.add(.003*stall*signum(-v.y),.002*stall*slip,-.004*stall*slip);
        torque.add(.006*abs(spin),.014*spin,-.019*spin);
        torque.div(mass);
        return new Forces(force,torque);
    }
    float mouseBank(float pointer){
        // Apply feedback locally on the server so network latency cannot amplify it.
        if(abs(roll)>90||abs(pitch)>75)return pointer;
        return (float)clamp((pointer*68-roll)*.023-rates.z*3.1,-1.,1.);
    }
    static boolean groundCrash(boolean grounded,boolean collision,double vy,double gear,double pitch,double roll){
        if(grounded||!collision||vy>=0)return false;
        return vy<-.65||gear<.95||abs(pitch)>25||abs(roll)>30;
    }

    void limitSpeed(){
        double max=profile.limit();
        if(velocity.lengthSquared()>max*max)velocity.normalize(max);
    }

    void step(double x,double y,double throttle,boolean brake,double gear,boolean ground){
        // Use the current server state to level the wings, avoiding feedback from the delayed camera.
        double assist=ground?0:ease((.105-abs(x))/.09)*ease((85-abs(roll))/25)*ease((78-abs(pitch))/24);
        double correction=clamp(-roll*.009-rates.z*2.35,-.42,.42);
        bank=servo(bank,x+assist*correction);
        double turn=ground?0:ease((abs(roll)-8)/42)*ease((85-abs(roll))/25)
            *ease((velocity.length()-1.6)/2)*ease((.35-abs(y))/.35);
        elevator=servo(elevator,y-.12*turn);
        // One envelope per fixed server tick, shared by both integration samples.
        double target=clamp(throttle,0.,1.1);
        engine.tick(target);
        brakeTravel+=((brake?1:0)-brakeTravel)*.4;
        double power=engine.output();
        Vector3d v=pose.transformInverse(velocity,new Vector3d());
        envelope.update(toDegrees(atan2(-v.y,max(.1,v.z))),profile.stallDegrees(),
            v.x+.3*asymmetry-.45*bank+.012*storeMoment,elevator,v.length()*sqrt(density),profile.limit(),
            clearance,roll,pitch,ground);
        Forces first=sample(v,rates,power,brakeTravel,gear);
        Forces next=sample(v.fma(.5,first.force,new Vector3d()),rates.fma(.5,first.torque,new Vector3d()),power,brakeTravel,gear);
        Vector3d a=first.force.add(next.force).mul(.5);
        load+=.15*((a.y+G)/G-load);
        velocity.add(pose.transform(a));
        if(!ground){
            double hold=ease((power-.15)/.4)*ease((18-abs(roll))/10)*ease((13-abs(pitch))/7)
                *ease((v.z-2.25)/.7)*ease((.08-abs(elevator))/.065);
            velocity.y-=(1-envelope.cushion)*(1-abs(envelope.spin))*hold*clamp(velocity.y,-.038,.038);
        }
        Vector3d angular=first.torque.add(next.torque).mul(.5);
        rates.add(clamp(angular.x,-.012,.012),clamp(angular.y,-.009,.009),clamp(angular.z,-.022,.022));
        rates.x=clamp(rates.x,-.093,.093);
        rates.y=clamp(rates.y,-.06,.06);
        rates.z=clamp(rates.z,-.17,.17);
        if(ground){
            double speed=velocity.length();
            yaw+=(bank+.18*asymmetry)*min(speed*2,2);
            pitch+=.2*(ease((speed-.66)/.5)*clamp(elevator*1.65,-1.,0.)*14-pitch);
            orient(yaw,pitch,roll*.7);
            rates.mul(.58);
            Vector3d track=new Vector3d(-sin(toRadians(yaw)),0,cos(toRadians(yaw)));
            double drive=max(0,track.dot(velocity)-.009-brakeTravel*(delta?.106:.086));
            // Preserve some lateral momentum while the tyres align with the strip.
            double slip=clamp(track.z*velocity.x-track.x*velocity.z,-drive*.22,drive*.22)*.56;
            double lift=.076+.028*ease((-pitch-2)/6);
            double vertical=speed*sqrt(density)>profile.rotationSpeed()&&pitch< -2?max(lift,velocity.y):min(velocity.y,-.01);
            rotationTicks=vertical>0&&power>.65?22:0;
            velocity.set(track.x*drive+track.z*slip,vertical,track.z*drive-track.x*slip);
        }else{
            // Blend out runway assistance as the wings take over. Pushing forward
            // or cutting power cancels it immediately, including on a go-around.
            if(y>.08||target<.55||power<.55)rotationTicks=0;
            if(rotationTicks>0){
                double climb=.136*ease(rotationTicks/11.);
                velocity.y+=clamp(climb-velocity.y,0.,.079);
                rotationTicks--;
            }
            pose.rotateXYZ(rates.x,rates.y,rates.z).normalize();
            Vector3d angles=pose.getEulerAnglesYXZ(new Vector3d());
            yaw+=IEEEremainder(-toDegrees(angles.y)-yaw,360);
            pitch=toDegrees(angles.x);
            roll=toDegrees(angles.z);
        }
        limitSpeed();
    }
}
