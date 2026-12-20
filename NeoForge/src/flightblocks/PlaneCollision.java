package flightblocks;

import com.atsuishio.superbwarfare.tools.OBB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import java.util.ArrayList;

/** Sweep a walking player's box against the same articulated parts SBW draws in debug mode. */
public final class PlaneCollision {
    private static final Vector3d[] WORLD={new Vector3d(1,0,0),new Vector3d(0,1,0),new Vector3d(0,0,1)};
    private PlaneCollision(){}

    public static Vec3 clip(Player p,Vec3 v){
        if(p.isPassenger()||p.isSpectator()||p.noPhysics||v.lengthSqr()==0)return v;
        AABB box=p.getBoundingBox(), path=box.expandTowards(v);
        var planes=p.level().getEntitiesOfClass(FlightPlane.class,path.inflate(18));
        if(planes.isEmpty())return v;
        var parts=new ArrayList<OBB>();
        for(var plane:planes){
            if(plane.isRemoved()||plane.isWreck())continue;
            for(var info:plane.getObb()){
                var obb=info.getOBB();
                var h=obb.extents();
                if(h.x<=0||h.y<=0||h.z<=0)continue;
                var c=obb.center;
                if(path.distanceToSqr(new Vec3(c.x,c.y,c.z))<=h.lengthSquared())parts.add(obb);
            }
        }
        if(parts.isEmpty())return v;
        double[] move={v.x,v.y,v.z};
        // Match vanilla's vertical-first movement and horizontal sliding order.
        int first=Math.abs(v.x)<Math.abs(v.z)?2:0;
        for(int axis:new int[]{1,first,2-first}){
            if(move[axis]==0)continue;
            for(var part:parts)move[axis]=limit(box,part,axis,move[axis]);
            box=box.move(axis==0?move[0]:0,axis==1?move[1]:0,axis==2?move[2]:0);
        }
        return new Vec3(move[0],move[1],move[2]);
    }

    // Separating axes of two boxes: six face normals and nine edge cross products.
    static double limit(AABB box,OBB part,int axis,double delta){
        var local=part.getAxes();
        var h=part.extents();
        var center=box.getCenter();
        var d=new Vector3d(center.x,center.y,center.z).sub(part.center);
        var cross=new Vector3d();
        double enter=Double.NEGATIVE_INFINITY,exit=Double.POSITIVE_INFINITY;
        for(int i=0;i<15;i++){
            Vector3d n=i<3?WORLD[i]:i<6?local[i-3]:WORLD[(i-6)/3].cross(local[i%3],cross);
            if(n.lengthSquared()<1e-14)continue;
            double radius=(Math.abs(n.x)*box.getXsize()+Math.abs(n.y)*box.getYsize()+Math.abs(n.z)*box.getZsize())*.5
                +h.x*Math.abs(n.dot(local[0]))+h.y*Math.abs(n.dot(local[1]))+h.z*Math.abs(n.dot(local[2]));
            double offset=d.dot(n),speed=n.get(axis)*delta;
            if(Math.abs(speed)<1e-12){
                if(Math.abs(offset)>=radius-1e-8)return delta;
                continue;
            }
            double a=(-radius-offset)/speed,b=(radius-offset)/speed;
            enter=Math.max(enter,Math.min(a,b));
            exit=Math.min(exit,Math.max(a,b));
            if(enter>=exit||exit<=0||enter>=1)return delta;
        }
        // Allow a player already intersecting a moving part to walk out.
        return enter< -1e-6?delta:delta*Math.max(0,enter);
    }
}
