package flightblocks;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Continuous SAT for a translating triangle and one box of a voxel shape. */
final class TriangleSweep {
    private double enter,exit;
    private final Vector3d a=new Vector3d(),b=new Vector3d(),c=new Vector3d();
    private final Vector3d ext=new Vector3d(),ab=new Vector3d(),ac=new Vector3d(),tmp=new Vector3d();
    private Vec3 motion;

    private boolean axis(double x,double y,double z){
        double r=ext.x*Math.abs(x)+ext.y*Math.abs(y)+ext.z*Math.abs(z);
        double p=a.dot(x,y,z),q=b.dot(x,y,z),s=c.dot(x,y,z);
        double lo=Math.min(p,Math.min(q,s)),hi=Math.max(p,Math.max(q,s));
        double speed=x*motion.x+y*motion.y+z*motion.z;
        if(Math.abs(speed)<1e-12)return lo<=r&&hi>=-r;
        double t0=(-r-hi)/speed,t1=(r-lo)/speed;
        enter=Math.max(enter,Math.min(t0,t1));
        exit=Math.min(exit,Math.max(t0,t1));
        return enter<=exit;
    }
    private boolean edges(Vector3d v){
        return axis(0,v.z,-v.y)&&axis(-v.z,0,v.x)&&axis(v.y,-v.x,0);
    }
    double entry(Vector3d u,Vector3d v,Vector3d w,AABB box,Vec3 delta){
        enter=0;exit=1;motion=delta;
        ext.set(box.getXsize(),box.getYsize(),box.getZsize()).mul(.5);
        tmp.set(box.minX,box.minY,box.minZ).add(ext);
        a.set(u).sub(tmp);b.set(v).sub(tmp);c.set(w).sub(tmp);
        if(!axis(1,0,0)||!axis(0,1,0)||!axis(0,0,1))return Double.POSITIVE_INFINITY;
        ab.set(b).sub(a);ac.set(c).sub(a);
        ab.cross(ac,tmp);
        if(tmp.lengthSquared()<1e-20||!axis(tmp.x,tmp.y,tmp.z)||!edges(ab)||!edges(ac)||!edges(tmp.set(c).sub(b)))
            return Double.POSITIVE_INFINITY;
        return exit<=1e-9?Double.POSITIVE_INFINITY:enter;
    }
}
