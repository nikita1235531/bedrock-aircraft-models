package flightblocks;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Inventory-space dimensions shared by the client and server. */
final class Chassis {
    record Wheel(String name,double x,double y,double z,double r){}
    static final Map<String,List<Wheel>> wheels=read("axles",new TypeToken<Map<String,List<Wheel>>>(){});
    private static <T> T read(String file,TypeToken<T> type){
        String path="/assets/flightblocks/"+file+".json";
        try(var in=new InputStreamReader(Objects.requireNonNull(Chassis.class.getResourceAsStream(path),path),
                java.nio.charset.StandardCharsets.UTF_8)){
            return new Gson().fromJson(in,type.getType());
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static float scale(String id){return id.equals("helicopter")?5:id.startsWith("iskander")?4.6f:4;}
    static boolean supported(net.minecraft.world.entity.Entity v){
        if(v.onGround())return true;
        // A purely horizontal network update may omit the ground flag.
        var support=new AABB(v.getX()-.45,v.getY()-.06,v.getZ()-.45,
                             v.getX()+.45,v.getY()+.001,v.getZ()+.45);
        return v.level().getBlockCollisions(v,support).iterator().hasNext();
    }

    // Local front is +Z. Turning on the spot moves the two tracks in opposite directions.
    static double distance(double dx,double dz,double yaw){
        return -dx*Math.sin(yaw)+dz*Math.cos(yaw);
    }
    static float angle(Wheel wheel,double travel,double turn,float size){
        return (float)((travel*16/size+turn*(wheel.x-8))/wheel.r);
    }

    // Vanilla handles the floor. Sweep the overhanging chassis against nearby
    // block shapes too, so the cab and the rear stop before the centre reaches a wall.
    static Vec3 clipBlocks(Vehicle v,Vec3 motion){
        if(motion.horizontalDistanceSqr()<1.e-12||v.noPhysics)return motion;
        var pos=v.position().add(0,motion.y,0);
        double reach=v.iskander()||v.rotor()?4.6:v.pantsir()?6.2:v.tor()?5.4:4.0;
        var area=new AABB(pos.x-reach,pos.y+.05,pos.z-reach,pos.x+reach,pos.y+5,pos.z+reach)
            .expandTowards(motion.x,0,motion.z);
        var blocks=new ArrayList<AABB>();
        for(var shape:v.level().getBlockCollisions(v,area))blocks.addAll(shape.toAabbs());
        if(blocks.isEmpty())return motion;
        var parts=boxes(v.model,pos,v.getYRot(),v.lift(),v.rounds(),v.radar()&&v.armed()?v.tickCount*3f:v.turretYaw(),v.turretPitch());
        double dx=motion.x,dz=motion.z;
        boolean xFirst=Math.abs(dx)>=Math.abs(dz);
        for(int pass=0;pass<2;pass++){
            boolean x=(pass==0)==xFirst;
            double delta=x?dx:dz;
            if(delta==0)continue;
            double offsetX=x?0:dx,offsetZ=x?dz:0;
            for(var block:blocks){
                // The running gear climbs what the step height allows.
                if(block.maxY<=pos.y+Math.max(.05,v.maxUpStep()))continue;
                var box=block.move(-offsetX,0,-offsetZ);
                var path=box.expandTowards(x?-delta:0,0,x?0:-delta);
                for(var part:parts){
                    var c=part.center();
                    if(path.distanceToSqr(new Vec3(c.x,c.y,c.z))>part.extents().lengthSquared())continue;
                    delta=-PlaneCollision.limit(box,part,x?0:2,-delta);
                    if(delta==0)break;
                }
            }
            if(x)dx=delta;else dz=delta;
        }
        return dx==motion.x&&dz==motion.z?motion:new Vec3(dx,motion.y,dz);
    }

    private record Model(List<Element> elements){}
    private record Element(double[] from,double[] to,Rotation rotation){}
    private record Rotation(double[] origin,String axis,double angle){}
    private record Part(Vector3d center,Vector3d half,Quaterniond rotation){}
    private static final Map<String,List<Part>> cache=new ConcurrentHashMap<>();
    private static List<Part> load(String id){
        Model model=read("models/item/"+id,new TypeToken<Model>(){});
        var list=new ArrayList<Part>();
        for(var e:model.elements){
            var half=new Vector3d(e.to).sub(new Vector3d(e.from)).mul(.5);
            // Skip individual screws, lights and painted trim.
            if(half.x*half.y*half.z<.23&&half.length()<1.55)continue;
            var center=new Vector3d(e.from).add(half);
            var rot=new Quaterniond();
            var r=e.rotation;
            if(r!=null){
                double a=Math.toRadians(r.angle);
                switch(r.axis){case "x"->rot.rotateX(a);case "y"->rot.rotateY(a);case "z"->rot.rotateZ(a);}
                var pivot=new Vector3d(r.origin);
                rot.transform(center.sub(pivot)).add(pivot);
            }
            list.add(new Part(center.sub(8,8,8),half,rot));
        }
        return List.copyOf(list);
    }
    private static void append(List<PlaneCollision.OBB> parts,String id,Vector3d origin,Quaterniond rot,double unit){
        for(var p:cache.computeIfAbsent(id,Chassis::load)){
            var center=rot.transform(new Vector3d(p.center).mul(unit)).add(origin);
            parts.add(new PlaneCollision.OBB(center,new Vector3d(p.half).mul(unit),new Quaterniond(rot).mul(p.rotation)));
        }
    }
    // half width, bottom, top, rear, front of the hull blocks
    private static final double[][] HULL={{1.25,.8,3.1,2.7,4.75},{1.30,1.3,2.95,.4,2.7},{1.30,1.3,2.66,-4.0,.4},{1.25,1.3,2.96,-4.85,-4.0},{1,.5,1.3,-4.8,4.8}};
    private static final double[] AXLES={3.56,1.62,-1.88,-3.25};
    private static List<PlaneCollision.OBB> pantsir(Vec3 at,float yaw,float turret,float tilt){
        var parts=new ArrayList<PlaneCollision.OBB>();
        var origin=new Vector3d(at.x,at.y,at.z);
        var rot=new Quaterniond().rotateY(-Math.toRadians(yaw));
        for(double[] b:HULL)add(parts,origin,rot,0,(b[1]+b[2])/2,(b[3]+b[4])/2,b[0],(b[2]-b[1])/2,(b[4]-b[3])/2);
        for(double z:AXLES)for(int side:new int[]{-1,1})for(int i=0;i<2;i++)
            add(parts,origin,new Quaterniond(rot),side*1.02,.62,z,.22,i==0?.62:.27,i==0?.27:.62);
        var pivot=rot.transform(new Vector3d(0,0,-1.47)).add(origin);
        var top=new Quaterniond(rot).rotateY(-Math.toRadians(turret));
        add(parts,pivot,top,0,3.45,.2,.75,.75,1.9);
        var guns=top.transform(new Vector3d(0,3.35,-.905)).add(pivot);
        var up=new Quaterniond(top).rotateX(-Math.toRadians(tilt));
        for(int side:new int[]{-1,1})add(parts,guns,up,side*1.17,.02,1.35,.38,.42,1.70);
        return parts;
    }
    // half width, bottom, top, rear, front
    private static final double[][] TRACKED={{1.60,.45,2.19,-4.6,4.75},{1.89,.95,1.15,-4.0,4.25},{1.78,0,1.06,-3.4,3.9}},TURRET={{1.62,2.31,3.45,-2.4,1.2},{1.0,2.3,3.95,1.2,2.45}};
    private static List<PlaneCollision.OBB> tor(Vec3 at,float yaw,float turret){
        var parts=new ArrayList<PlaneCollision.OBB>();
        var origin=new Vector3d(at.x,at.y,at.z);
        var rot=new Quaterniond().rotateY(-Math.toRadians(yaw));
        for(double[] b:TRACKED)add(parts,origin,rot,0,(b[1]+b[2])/2,(b[3]+b[4])/2,b[0],(b[2]-b[1])/2,(b[4]-b[3])/2);
        var pivot=rot.transform(new Vector3d(0,0,.17)).add(origin);
        var top=new Quaterniond(rot).rotateY(-Math.toRadians(turret));
        for(double[] b:TURRET)add(parts,pivot,top,0,(b[1]+b[2])/2,(b[3]+b[4])/2,b[0],(b[2]-b[1])/2,(b[4]-b[3])/2);
        return parts;
    }
    private static void add(List<PlaneCollision.OBB> parts,Vector3d origin,Quaterniond rot,double x,double y,double z,double hx,double hy,double hz){
        parts.add(new PlaneCollision.OBB(rot.transform(new Vector3d(x,y,z)).add(origin),new Vector3d(hx,hy,hz),rot));
    }
    static List<PlaneCollision.OBB> boxes(Vehicle v){
        return boxes(v.model,v.position(),v.getYRot(),v.lift(),v.rounds(),v.radar()&&v.armed()?v.tickCount*3f:v.turretYaw(),v.turretPitch());
    }
    static List<PlaneCollision.OBB> boxes(String id,Vec3 at,float yaw,int lift,int rounds,float turret,float tilt){
        if(id.equals("pantsir_s1"))return pantsir(at,yaw,turret,tilt);
        if(id.equals("tor_m2"))return tor(at,yaw,turret);
        double size=scale(id),unit=size/16;
        var origin=new Vector3d(at.x,at.y+.45*size,at.z);
        var rot=new Quaterniond().rotateY(-Math.toRadians(yaw));
        var parts=new ArrayList<PlaneCollision.OBB>();
        append(parts,id+"_fixed",origin,rot,unit);
        for(var w:wheels.get(id)){
            var center=rot.transform(new Vector3d(w.x-8,w.y-8,w.z-8).mul(unit)).add(origin);
            double width=id.startsWith("iskander")?.79:id.equals("helicopter")?(w.r>.8?.32:.22):id.equals("d30")?.58:.9;
            // Four crossed boxes give the tyre a stable octagonal envelope.
            for(int i=0;i<2;i++)parts.add(new PlaneCollision.OBB(center,
                new Vector3d(width,w.r,w.r*.415).mul(unit),new Quaterniond(rot).rotateX(i*Math.PI/2)));
            for(int i:new int[]{-1,1})parts.add(new PlaneCollision.OBB(center,
                new Vector3d(width,w.r,w.r*.415).mul(unit),new Quaterniond(rot).rotateX(i*Math.PI/4)));
        }
        if(id.startsWith("buk")||id.equals("helicopter"))append(parts,id+"_glass",origin,rot,unit);
        if(id.startsWith("buk")){
            boolean radar=id.equals("buk_radar");
            var mount=rot.transform(new Vector3d(0,.02+lift*.003,-.0625).mul(size)).add(origin);
            double up=lift/40.;
            if(radar)rot.rotateY(Math.toRadians(turret));
            else rot.rotateY(-Math.toRadians(turret)*up).rotateX(-Math.toRadians(tilt)*up);
            append(parts,radar?"dish":"rack"+rounds,mount,rot,unit);
        }
        return parts;
    }
}
