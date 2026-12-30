package flightblocks;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Motion tables baked next to a mesh. Each row is a quaternion and a shift in blocks, at equal steps of the travel.
 * The renderer, the block contacts and the tests read the same rows. Aircraft without a table keep the older hinge maths.
 */
final class MotionTable {
    private static final Map<String,Optional<MotionTable>> CACHE=new ConcurrentHashMap<>();
    private Map<String,Map<String,float[][]>> motion;
    private Map<String,float[]> axis;

    /** Track of a ground vehicle: distance from the middle, link length, and height, position and tilt of every link. */
    record Belt(float x,float pitch,float[][] links){}
    private Belt belt;
    static Belt belt(String id){var table=named(id);return table==null?null:table.belt;}

    static boolean exists(String id){return named(id)!=null;}
    static MotionTable of(int variant){return named(FlightBlocks.IDS[variant].replace("_ua",""));}
    private static MotionTable named(String model){
        return CACHE.computeIfAbsent(model,id->{
            String path="/assets/flightblocks/aircraft/"+id+".rig";
            try(var in=MotionTable.class.getResourceAsStream(path)){
                return in==null?Optional.empty():Optional.of(new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),MotionTable.class));
            }catch(IOException e){throw new UncheckedIOException(path,e);}
        }).orElse(null);
    }
    boolean moves(String group,String bone){
        var bones=motion.get(group);
        return bones!=null&&bones.containsKey(bone);
    }
    /** Travel from zero to one. The easing is already in the rows. */
    LandingGear.Pose at(String group,String bone,float travel){
        if(!moves(group,bone))return new LandingGear.Pose(0,new Quaternionf());
        float[][] rows=motion.get(group).get(bone);
        float t=Math.clamp(travel,0f,1f)*(rows.length-1);
        int i=Math.min((int)t,rows.length-2);
        float f=t-i;
        float[] a=rows[i],b=rows[i+1];
        var q=new Quaternionf(a[0],a[1],a[2],a[3]).nlerp(new Quaternionf(b[0],b[1],b[2],b[3]),f);
        return new LandingGear.Pose(a[4]+(b[4]-a[4])*f,a[5]+(b[5]-a[5])*f,a[6]+(b[6]-a[6])*f,1,1,q);
    }
    /** The same for a vehicle, by the name of its model. */
    static Quaternionf turn(String id,String bone,float angle){return named(id).turn(bone,angle);}
    /** Turn a surface about its own hinge line. */
    Quaternionf turn(String bone,float angle){
        float[] a=axis.get(bone);
        return a==null?new Quaternionf().rotationX(angle):new Quaternionf().rotationAxis(angle,new Vector3f(a[0],a[1],a[2]).normalize());
    }
    /** Order for one part of the airframe, or null when the table does not cover it. Angles are in radians. */
    LandingGear.Pose surface(String n,float flaps,float brake,float hood,float aileron,float elevator,float rudder){
        if(n.startsWith("move_fb_slat_")||n.startsWith("move_fb_flap_"))return at("flaps",n,flaps);
        if(n.startsWith("move_fb_ail_")){
            var p=at("flaps",n,flaps);
            p.rotation().mul(turn(n,aileron));
            return p;
        }
        if(n.startsWith("move_fb_brake_"))return at("brake",n,brake);
        if(Boarding.hatch(n))return at("hood",n,hood);
        if(n.startsWith("move_fb_tail_"))return new LandingGear.Pose(0,turn(n,elevator));
        if(n.startsWith("move_fb_rudder_"))return new LandingGear.Pose(0,turn(n,rudder));
        return null;
    }
}
