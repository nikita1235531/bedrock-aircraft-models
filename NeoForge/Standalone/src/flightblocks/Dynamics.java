package flightblocks;

import static java.lang.Math.*;
import org.joml.Quaterniond;
import org.joml.Vector3d;

final class Dynamics {
    static final double MAX=450.0/72, G=.06;
    final Quaterniond pose=new Quaterniond();
    final Vector3d velocity=new Vector3d(),rates=new Vector3d();
    final AeroSurface left,right,tail,fin;
    private final double agility,engine;
    double yaw,pitch,roll,load=1;
    private double bank,elevator;
    Dynamics(int type){
        agility=switch(type){case 0,1->1.12;case 2,3->.74;case 4->1.04;case 5->.98;default->.85;};
        engine=.82+.18*agility;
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
        double authority=agility/(1+.075*v.lengthSquared());
        double aileron=bank*.45*authority;
        left.add(v,w,aileron,trim,force,torque);
        right.add(v,w,-aileron,trim,force,torque);
        tail.add(v,w,elevator*.64*authority,0,force,torque);
        fin.add(v,w,0,0,force,torque);
        force.z+=engine*(.078*min(power,1)+.022*clamp((power-1)*10,0.,1.));
        force.fma(-(.0011+.0016*gear+(braking?.004:0))*v.length(),v);
        force.add(pose.transformInverse(new Vector3d(0,-G,0)));
        // Assist control at low dynamic pressure, damp rates as speed builds.
        double flow=clamp(v.length()/1.25,0.,1.);
        torque.mul(.58,.42,.48);
        torque.add(.009*elevator*flow,-.003*bank*flow,.015*bank*flow).fma(-.18,w);
        double neutral=clamp(1-abs(elevator)*7,0.,1.)*flow;
        torque.x-=neutral*(.16*w.x+clamp(toRadians(pitch)*cos(toRadians(roll))*.06,-.015,.015));
        return new Forces(force,torque);
    }
    void step(double x,double y,double throttle,boolean brake,double gear,boolean ground){
        bank+=.32*(clamp(x,-1.,1.)-bank);
        elevator+=.32*(clamp(y,-1.,1.)-elevator);
        double power=clamp(throttle,0.,1.1);
        Vector3d v=pose.transformInverse(velocity,new Vector3d());
        Forces first=sample(v,rates,power,brake,gear);
        Forces next=sample(v.fma(.5,first.force,new Vector3d()),rates.fma(.5,first.torque,new Vector3d()),power,brake,gear);
        Vector3d a=first.force.add(next.force).mul(.5);
        load+=.15*((a.y+G)/G-load);
        velocity.add(pose.transform(a));
        if(!ground && abs(roll)<12 && abs(pitch)<10 && v.z>2.6 && abs(elevator)<.035)
            velocity.y=copySign(max(0,abs(velocity.y)*.86-.025),velocity.y);
        rates.fma(.5,first.torque.add(next.torque));
        rates.x=clamp(rates.x,-.093,.093);
        rates.y=clamp(rates.y,-.06,.06);
        rates.z=clamp(rates.z,-.17,.17);
        if(ground){
            double speed=velocity.length();
            yaw+=bank*min(speed*2,2);
            pitch+=.2*((speed>1.15?min(0,elevator)*14:0)-pitch);
            orient(yaw,pitch,roll*.7);
            rates.zero();
            Vector3d track=new Vector3d(-sin(toRadians(yaw)),0,cos(toRadians(yaw)));
            double drive=max(0,track.dot(velocity)-(brake?.095:.009));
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
