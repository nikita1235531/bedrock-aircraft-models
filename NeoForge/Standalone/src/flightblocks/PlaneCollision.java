package flightblocks;

import org.joml.Quaterniond;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import java.util.ArrayList;

/** Sweep a walking player's box against the articulated aircraft parts. */
public final class PlaneCollision {
    private static final Vector3d[] WORLD={new Vector3d(1,0,0),new Vector3d(0,1,0),new Vector3d(0,0,1)};
    private PlaneCollision(){}

    record OBB(Vector3d center,Vector3d extents,Quaterniond rotation){
        // Intersect a world-space segment with the same animated box players walk on.
        double entry(Vec3 from,Vec3 to){
            var origin=rotation.transformInverse(new Vector3d(from.x,from.y,from.z).sub(center));
            var delta=rotation.transformInverse(new Vector3d(to.x-from.x,to.y-from.y,to.z-from.z));
            double lo=0,hi=1;
            for(int i=0;i<3;i++){
                double p=origin.get(i),v=delta.get(i),half=extents.get(i);
                if(Math.abs(v)<1e-8){
                    if(Math.abs(p)>half)return Double.POSITIVE_INFINITY;
                    continue;
                }
                double a=(-half-p)/v,b=(half-p)/v;
                lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));
                if(lo>hi)return Double.POSITIVE_INFINITY;
            }
            return lo;
        }
        Vector3d[] getAxes(){
            return new Vector3d[]{rotation.transformPositiveX(new Vector3d()),
                rotation.transformPositiveY(new Vector3d()),rotation.transformPositiveZ(new Vector3d())};
        }
    }

    static ArrayList<OBB> partsOf(Jet jet){
        var rotation=jet.level().isClientSide?jet.rotation(1):Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll);
        return parts(jet.variant,new Vector3d(jet.getX(),jet.getY(),jet.getZ()),new Quaterniond(rotation),
            jet.gear,jet.systems.fold,jet.speed(),jet.systems.wings,jet.systems.damage.lost());
    }

    static ArrayList<OBB> parts(int variant,Vector3d origin,Quaterniond pose,float gear,float fold,int speed,long damage){
        return parts(variant,origin,pose,gear,fold,speed,damage,0);
    }
    static ArrayList<OBB> parts(int variant,Vector3d origin,Quaterniond pose,float gear,float fold,int speed,long damage,int tail){
        var layout=WingDamage.layout(variant);
        var boxes=HullLayout.forModel(layout);
        int n=boxes.length;
        var result=new ArrayList<OBB>(n);
        for(int i=0;i<n;i++){
            // SBW vehicle coordinates to baked Bedrock coordinates.
            var b=boxes[i];
            var c=new Vector3d(-b[0],b[1],-b[2]);
            var h=new Vector3d(b[3],b[4],b[5]);
            var rotation=new Quaterniond(pose);
            if(tail!=0&&i>=10&&i<(layout==WingDamage.FALCON?14:layout==WingDamage.DELTA?12:16)){
                boolean fin=layout==WingDamage.FALCON?i<12:i<(layout==WingDamage.FENCER?12:14);
                int side=fin&&(layout==WingDamage.FALCON||layout==WingDamage.FENCER||layout==WingDamage.DELTA)?1:c.x<0?0:1;
                if((tail&(1<<((fin?2:0)+side)))!=0)continue;
            }
            if(layout==WingDamage.MIG&&i>=n-11&&i<n-9&&WingDamage.missing(damage,c.x<0?0:1))continue;
            if(i>=n-3){
                if(gear<=.001f)continue;
                c.y+=h.y*(1-gear);
                h.mul(gear);
            }else if(i>=n-9){
                int side=c.x<0?0:1;
                double sign=Math.signum(c.x);
                if(WingDamage.missing(damage,side))continue;
                if(WingDamage.broken(damage,side)){
                    if(i>=n-5)continue;
                    double trim=Math.max(0,Math.abs(c.x)+h.x-layout.cut)*.5;
                    c.x-=sign*trim;
                    h.x-=trim;
                }
                if(layout==WingDamage.FENCER){
                    double angle=-sign*.49*Math.clamp((speed-230)/190.,0.,1.);
                    c.sub(sign*layout.root,0,23./16).rotateY(angle).add(sign*layout.root,0,23./16);
                    rotation.rotateY(angle);
                }else if(layout==WingDamage.FLANKER && i>=n-5){
                    double angle=fold*Math.PI/2;
                    double radius=Math.abs(c.x)-layout.cut;
                    c.x+=sign*radius*(Math.cos(angle)-1);
                    c.y+=radius*Math.sin(angle);
                    rotation.rotateZ(sign*angle);
                }
            }
            c.y-=Jet.AXIS;
            pose.transform(c);
            c.y+=Jet.AXIS;
            result.add(new OBB(c.add(origin),h,rotation));
        }
        return result;
    }

    public static Vec3 clip(Player p,Vec3 v){
        if(p.isPassenger()||p.isSpectator()||p.noPhysics||v.lengthSqr()==0)return v;
        AABB box=p.getBoundingBox(), path=box.expandTowards(v);
        var planes=p.level().getEntitiesOfClass(Jet.class,path.inflate(18));
        if(planes.isEmpty())return v;
        var parts=new ArrayList<OBB>();
        for(var plane:planes){
            if(plane.isRemoved())continue;
            for(var obb:partsOf(plane)){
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
