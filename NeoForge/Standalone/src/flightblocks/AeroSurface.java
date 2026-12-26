package flightblocks;

import static java.lang.Math.*;
import org.joml.Vector3d;

/**
 * Java adaptation of AeroSurface.cs and AircraftPhysics.cs, Ivan Pensionerov (MIT).
 * The game frame is left/up/forward. Values are in game units per tick, with
 * pressure scale and inverse mass folded into each surface's area.
 */
final class AeroSurface {
    private final Vector3d arm;
    private final boolean fin;
    private final double area, aspect, slope, chord, fraction, effectiveness;
    private final double stall;
    AeroSurface(double x,double z,double area,double aspect,double fraction,boolean fin){
        this(x,z,area,aspect,fraction,fin,19);
    }
    AeroSurface(double x,double z,double area,double aspect,double fraction,boolean fin,double stallDegrees){
        stall=toRadians(stallDegrees);
        arm=new Vector3d(x,0,z);
        this.area=area;
        this.fin=fin;
        this.aspect=aspect;
        this.fraction=fraction;
        chord=fin?.26:.42;
        slope=2*PI*aspect/(aspect+2*(aspect+4)/(aspect+2));
        double theta=acos(2*fraction-1);
        effectiveness=1-(theta-sin(theta))/PI;
    }

    record Coeff(double lift,double drag,double moment){
        Coeff mix(Coeff b,double t){
            return new Coeff(lift+(b.lift-lift)*t,drag+(b.drag-drag)*t,moment+(b.moment-moment)*t);
        }
    }
    private static double unit(double v){return clamp(v,0.,1.);}
    Coeff sample(double angle,double flap,double trim){
        flap=clamp(flap,-toRadians(50),toRadians(50));
        double delta=effectiveness*(.8-.4*unit((abs(toDegrees(flap))-10)/50))*flap;
        double zero=-trim-delta;
        double shift=delta*(unit(1-.5*(fraction-.1)/.3)-1);
        double hi=stall+shift,lo=-stall+toRadians(1)+shift;
        if(angle>=lo && angle<=hi)return low(angle-zero);
        double edge=angle>hi?hi:lo;
        double pad=toRadians(10*signum(edge)-toDegrees(flap)*.1);
        double t=(angle-edge)/pad;
        if(t>=1)return stalled(angle,zero,edge,flap);
        return low(edge-zero).mix(stalled(edge+pad,zero,edge,flap),t);
    }
    private Coeff low(double alpha){
        double cl=slope*alpha, a=alpha-cl/(PI*aspect);
        double ct=.028*cos(a),cn=(cl+sin(a)*ct)/cos(a);
        return new Coeff(cl,cn*sin(a)+ct*cos(a),moment(cn,a));
    }
    private Coeff stalled(double alpha,double zero,double edge,double flap){
        double k=unit((PI/2-abs(alpha))/(PI/2-abs(edge)));
        double a=alpha-zero-k*slope*(edge-zero)/(PI*aspect);
        double cn=(1.98-.0426*flap*flap+.21*flap)*sin(a)
            *(1/(.56+.44*abs(sin(a)))-.41*(1-exp(-17/aspect)));
        double ct=.014*cos(a);
        return new Coeff(cn*cos(a)-ct*sin(a),cn*sin(a)+ct*cos(a),moment(cn,a));
    }
    private static double moment(double cn,double a){
        return -cn*(.25-.175*(1-2*abs(a)/PI));
    }
    void add(Vector3d v,Vector3d omega,double flap,double trim,Vector3d force,Vector3d torque){
        add(v,omega,flap,trim,force,torque,1);
    }
    void add(Vector3d v,Vector3d omega,double flap,double trim,Vector3d force,Vector3d torque,double scale){
        Vector3d flow=omega.cross(arm,new Vector3d()).add(v);
        double h=fin?flow.x:flow.y, f=flow.z, speed=hypot(f,h);
        if(speed<1e-6)return;
        Coeff c=sample(atan2(-h,f),flap,trim);
        double pressure=.5*area*speed*speed*scale;
        double normal=pressure*(c.lift*f-c.drag*h)/speed;
        double axial=pressure*(-c.lift*h-c.drag*f)/speed;
        Vector3d local=fin?new Vector3d(normal,0,axial):new Vector3d(0,normal,axial);
        force.add(local);
        torque.add(arm.cross(local,new Vector3d()));
        if(fin)torque.y+=pressure*chord*c.moment;
        else torque.x-=pressure*chord*c.moment;
    }
}
