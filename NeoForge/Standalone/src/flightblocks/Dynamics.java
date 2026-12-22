package flightblocks;

import static java.lang.Math.*;
import org.joml.Quaterniond;
import org.joml.Vector3d;

final class Dynamics {
    static final double MAX=450.0/72, G=.06;
    final Quaterniond pose=new Quaterniond();
    final Vector3d velocity=new Vector3d(),rates=new Vector3d();
    final AeroSurface left,right,tail,fin;
    private final boolean delta;
    int stores;
    double fuel;
    private final double agility,engine;
    double yaw,pitch,roll,load=1;
    private double bank,elevator,asymmetry;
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
    private static double servo(double current,double target){
        // Limit travel on abrupt key reversals but keep small mouse corrections responsive.
        return current+clamp(.31*(clamp(target,-1.,1.)-current),-.155,.155);
    }
    Dynamics(int type){
        delta=type==FlightBlocks.RAFALE;
        agility=switch(type){case 0,1->1.12;case 2,3->.74;case 4->1.04;case 5->.98;case 7->1.19;case FlightBlocks.F22->1.16;default->.85;};
        engine=delta?1.11:.82+.18*agility;
        double wing=(type==2||type==3)?.014:.016;
        left=new AeroSurface(1.45,.045,wing,4,.28,false);
        right=new AeroSurface(-1.45,.045,wing,4,.28,false);
        tail=new AeroSurface(0,-1.85,.007,3,.44,false);
        fin=new AeroSurface(0,-1.55,.006,2.4,.35,true);
    }
    void orient(double heading,double tilt,double rotation){
        yaw=heading; pitch=tilt; roll=rotation;
        pose.rotationYXZ(-toRadians(yaw),toRadians(pitch),toRadians(roll));
    }
    private record Forces(Vector3d force,Vector3d torque){}
    private Forces sample(Vector3d v,Vector3d w,double power,boolean braking,double gear){
        Vector3d force=new Vector3d(), torque=new Vector3d();
        double trim=clamp(G/(.059*max(3,v.z*v.z)),.018,.16);
        double authority=agility/(1+stores*.018+.075*v.lengthSquared());
        double aileron=bank*.45*authority;
        left.add(v,w,aileron,trim,force,torque);
        right.add(v,w,-aileron,trim,force,torque);
        tail.add(v,w,elevator*.64*authority,0,force,torque);
        fin.add(v,w,0,0,force,torque);
        force.z+=engine*(.078*min(power,1)+.022*clamp((power-1)*10,0.,1.));
        force.fma(-(.0011+.0016*gear+stores*.000055+(delta?.00032*abs(elevator):0)+(braking?(delta?.005:.004):0))*v.length(),v);
        double mass=1+.009*stores+.055*clamp(fuel,0.,1.);
        force.div(mass);
        force.add(pose.transformInverse(new Vector3d(0,-G,0)));
        // Assist control at low dynamic pressure, damp rates as speed builds.
        double flow=clamp(v.length()/1.25,0.,1.);
        torque.mul(.58,.42*finAuthority,.48);
        torque.y-=.0038*asymmetry;
        torque.z+=.0018*asymmetry*flow;
        torque.add(.009*elevator*flow,-.003*bank*flow,.015*bank*flow).fma(-.18,w);
        double neutral=clamp(1-abs(elevator)*7,0.,1.)*flow;
        torque.x-=neutral*(.16*w.x+clamp(toRadians(pitch)*cos(toRadians(roll))*.06,-.015,.015));
        // Separated airflow magnifies an existing sideslip and fades on recovery.
        double stall=ease((abs(atan2(v.y,max(.1,v.z)))-.33)/.39)*flow;
        double slip=clamp(v.x*.6+asymmetry,-1.,1.);
        torque.add(.003*stall*signum(-v.y),.002*stall*slip,-.004*stall*slip);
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

    void step(double x,double y,double throttle,boolean brake,double gear,boolean ground){
        // Use the current server state to level the wings, avoiding feedback from the delayed camera.
        double assist=ground?0:ease((.105-abs(x))/.09)*ease((85-abs(roll))/25)*ease((78-abs(pitch))/24);
        double correction=clamp(-roll*.009-rates.z*2.35,-.42,.42);
        bank=servo(bank,x+assist*correction);
        double turn=ground?0:ease((abs(roll)-8)/42)*ease((85-abs(roll))/25)
            *ease((velocity.length()-1.6)/2)*ease((.35-abs(y))/.35);
        elevator=servo(elevator,y-.12*turn);
        double power=clamp(throttle,0.,1.1);
        Vector3d v=pose.transformInverse(velocity,new Vector3d());
        Forces first=sample(v,rates,power,brake,gear);
        Forces next=sample(v.fma(.5,first.force,new Vector3d()),rates.fma(.5,first.torque,new Vector3d()),power,brake,gear);
        Vector3d a=first.force.add(next.force).mul(.5);
        load+=.15*((a.y+G)/G-load);
        velocity.add(pose.transform(a));
        if(!ground){
            double hold=ease((18-abs(roll))/10)*ease((13-abs(pitch))/7)
                *ease((v.z-2.25)/.7)*ease((.08-abs(elevator))/.065);
            velocity.y-=hold*clamp(velocity.y,-.038,.038);
        }
        Vector3d angular=first.torque.add(next.torque).mul(.5);
        rates.add(clamp(angular.x,-.012,.012),clamp(angular.y,-.009,.009),clamp(angular.z,-.022,.022));
        rates.x=clamp(rates.x,-.093,.093);
        rates.y=clamp(rates.y,-.06,.06);
        rates.z=clamp(rates.z,-.17,.17);
        if(ground){
            double speed=velocity.length();
            yaw+=(bank+.18*asymmetry)*min(speed*2,2);
            pitch+=.2*(ease((speed-.85)/.55)*min(0,elevator)*14-pitch);
            orient(yaw,pitch,roll*.7);
            rates.zero();
            Vector3d track=new Vector3d(-sin(toRadians(yaw)),0,cos(toRadians(yaw)));
            double drive=max(0,track.dot(velocity)-(brake?(delta?.115:.095):.009));
            velocity.set(track.x*drive,speed>1.15 && pitch< -2?max(.2,velocity.y):min(velocity.y,-.01),track.z*drive);
        }else{
            pose.rotateXYZ(rates.x,rates.y,rates.z).normalize();
            Vector3d angles=pose.getEulerAnglesYXZ(new Vector3d());
            yaw+=IEEEremainder(-toDegrees(angles.y)-yaw,360);
            pitch=toDegrees(angles.x);
            roll=toDegrees(angles.z);
        }
        if(velocity.lengthSquared()>MAX*MAX)velocity.normalize(MAX);
    }
}
