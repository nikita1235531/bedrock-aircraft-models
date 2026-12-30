package flightblocks;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Getting into a vehicle or an aircraft and out again, set up like a stage play: every key says where the hips are, on which step
 * each foot stands and what each hand holds. Server and client run through the same keys by the clock. Way out is the way in
 * backwards. Points are right, up and back from the middle of the hull, like in the model.
 */
record Mount(int carrier,Vec3 origin,float yaw,float pitch,float roll,int craft,int seat,int door,Vec3 start,boolean leaving) {
    static final int PANTSIR=0,TOR=1;
    private static final String[] CRAFT={"pantsir","tor","mig_29","su_24m","su_30","su_33","su_34","rafale_c","f16c","f22"};
    private static final int[] VARIANT={-1,-1,0,2,4,5,6,7,8,9};
    /** Ukrainian aircraft share the airframe with their brothers. */
    static int craft(int variant){return variant<2?2:variant<4?3:variant;}
    static boolean jet(int craft){return craft>TOR;}
    private static final int FULLBACK=6;
    /** Lengths of the figure in blocks: a player is thirty two pixels of .0586. */
    static final double PIXEL=.9375/16,LEG=12*PIXEL,ARM=10*PIXEL,TORSO=12*PIXEL,EYE=1.62;
    /** Ticks the hatch or the door gets before somebody leaves through it. */
    static final int WAIT=14,OPENING=24;
    /**
     * Limbs: left foot, right foot, left hand, right hand. An empty place hangs free. yaw: 0 to the nose, 90 to the right side.
     * bend turns knees and elbows about the line from the joint to the hold, in radians. back and lift: how wide a limb swings on
     * its way to this key.
     */
    record Key(int ticks,Vec3 hip,float yaw,float lean,float scale,Vec3[] limbs,double[] bend,double[] back,double[] lift){}
    /** What the figure looks like at one moment. Every limb has a place here. */
    record Pose(Vec3 hip,float yaw,float lean,float scale,Vec3[] limbs,double[] bend,boolean[] held){
        static Pose still(Key k){return new Pose(k.hip,k.yaw,k.lean,k.scale,k.limbs,k.bend,new boolean[4]);}
    }

    private static Vec3 v(double x,double y,double z){return new Vec3(x,y,z);}

    /** The keys come from tools/boarding.py, which keeps the body out of the walls of the model. */
    private static final Map<String,List<Key>> PLAYS=load();
    private static Map<String,List<Key>> load(){
        String path="/flightblocks/boarding.json";
        try(var in=new InputStreamReader(Objects.requireNonNull(Mount.class.getResourceAsStream(path),path),StandardCharsets.UTF_8)){
            var all=new HashMap<String,List<Key>>();
            for(var way:JsonParser.parseReader(in).getAsJsonObject().entrySet()){
                var keys=new ArrayList<Key>();
                for(var e:way.getValue().getAsJsonArray()){
                    var k=e.getAsJsonObject();
                    var limbs=new Vec3[4];
                    double[] bend=new double[4],back=new double[4],lift=new double[4];
                    for(int n=0;n<4;n++){
                        var p=k.getAsJsonArray("limbs").get(n);
                        limbs[n]=p.isJsonNull()?null:point(p.getAsJsonArray());bend[n]=k.getAsJsonArray("bend").get(n).getAsDouble();
                        back[n]=k.getAsJsonArray("back").get(n).getAsDouble();lift[n]=k.getAsJsonArray("lift").get(n).getAsDouble();
                    }
                    keys.add(new Key(k.get("ticks").getAsInt(),point(k.getAsJsonArray("hip")),k.get("yaw").getAsFloat(),k.get("lean").getAsFloat(),k.get("scale").getAsFloat(),limbs,bend,back,lift));
                }
                all.put(way.getKey(),List.copyOf(keys));
            }
            return Map.copyOf(all);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static Vec3 point(JsonArray a){return new Vec3(a.get(0).getAsDouble(),a.get(1).getAsDouble(),a.get(2).getAsDouble());}
    static List<Key> keys(int craft,int seat,int door){
        var k=PLAYS.get(CRAFT[craft]+" "+seat+" "+door);
        return k!=null?k:PLAYS.get(CRAFT[craft]+" 0 0");
    }

    // ---- Seats

    static Vec3 eye(int craft,int seat){
        if(jet(craft))return Frame.eye(VARIANT[craft],seat>0);
        return craft==TOR?seat==0?v(-.625,1.94,-3.375):seat==1?v(.1875,1.94,-3.375):v(-.275,1.9125,-1.5875)
            :seat==0?v(-.5625,2.71875,-3.60):v(.7625*(seat-2),2.58125,-1.0375);
    }
    /** The figure in its seat. grip: how far the wheel or the levers are turned, the hands go with them. */
    static Pose seated(int craft,int seat,float grip){
        var way=keys(craft,seat,door(craft,seat));
        var k=way.get(way.size()-1);
        if(seat>0||grip==0)return Pose.still(k);
        var limbs=k.limbs.clone();
        if(jet(craft))limbs[3]=limbs[3].add(.05*grip,0,0);
        else if(craft==TOR){limbs[2]=limbs[2].add(0,0,.05*grip);limbs[3]=limbs[3].add(0,0,-.05*grip);}
        else for(int n=2;n<4;n++){
            // Round the middle of the wheel, whose rim lies in a sloped plane.
            Vec3 c=v(-.5625,2.08,-4.07),d=limbs[n].subtract(c);
            double a=grip*Math.toRadians(70),x=d.x*Math.cos(a),up=-d.x*Math.sin(a);
            limbs[n]=c.add(x,d.y+up*.63,d.z-up*.78);
        }
        return new Pose(k.hip,k.yaw,k.lean,k.scale,limbs,k.bend,new boolean[4]);
    }

    /** The door or the ladder that belongs to a seat. */
    static int door(int craft,int seat){return jet(craft)?craft==3||craft==4?seat:0:seat==0?0:craft==TOR||seat==3?2:1;}
    /** Foot of the ladder of an aircraft. */
    static Vec3 foot(int craft,int seat){var h=keys(craft,seat,door(craft,seat)).get(0).hip;return new Vec3(h.x,0,h.z);}
    /** Where somebody stands after leaving. */
    static Vec3 exit(int craft,int seat,int door){
        if(jet(craft)){var f=foot(craft,seat);return craft==FULLBACK?f.add(-1.5,0,.2):f.add(Math.signum(f.x)*.85,0,0);}
        return craft==TOR?v(door==2?2.9:-2.9,0,-3.25):door==0?v(-2.4,0,-4.12):v(door==2?2.6:-2.6,0,-1.53);
    }

    // ---- The clock

    private List<Key> keys(){return keys(craft,seat,door);}
    private Vec3 world(Vec3 p){
        if(jet(craft))return origin.add(Frame.transform(p,Frame.attitude(yaw,pitch,roll)));
        Vec3 f=Vec3.directionFromRotation(0,yaw),side=Vec3.directionFromRotation(0,yaw+90);
        return origin.add(side.scale(p.x)).add(0,p.y,0).add(f.scale(-p.z));
    }
    private Vec3 local(Vec3 p){
        if(jet(craft))return Frame.transform(p.subtract(origin),Frame.attitude(yaw,pitch,roll).conjugate());
        Vec3 d=p.subtract(origin),f=Vec3.directionFromRotation(0,yaw),side=Vec3.directionFromRotation(0,yaw+90);
        return new Vec3(d.dot(side),d.y,-d.dot(f));
    }
    private int approach(){
        Vec3 a=local(start),b=keys().get(0).hip;
        int walk=Math.max(leaving?6:12,Climb.pace(Math.hypot(a.x-b.x,a.z-b.z),.12));
        return leaving||jet(craft)?walk:Math.max(walk,OPENING);
    }
    /** Ticks he stands and waits until the door has swung past him. A long walk needs no wait. */
    private int hold(){
        if(leaving||jet(craft))return 0;
        Vec3 a=local(start),b=keys().get(0).hip;
        return approach()-Math.max(12,Climb.pace(Math.hypot(a.x-b.x,a.z-b.z),.12));
    }
    int total(){int n=approach()+(leaving?WAIT:0);for(var k:keys())n+=k.ticks;return n;}
    /** Ticks along the way in, whichever way he goes. Below zero he walks on the ground. */
    private double play(double tick){return (leaving?total()-WAIT-Math.max(0,tick-WAIT):tick)-approach();}
    boolean walking(double tick){return play(tick)<0;}
    Pose pose(double tick){
        var k=keys();
        double t=play(tick);
        if(t<0){
            var first=k.get(0);
            Vec3 a=local(start);
            int n=approach()-hold();
            double u=Mth.clamp((t+n)/n,0,1),way=Math.hypot(a.x-first.hip.x,a.z-first.hip.z);
            // Even pace, a soft start and a soft stop.
            u=u+Math.sin(u*Math.PI*2)*-.06;
            Vec3 ground=new Vec3(Mth.lerp(u,a.x,first.hip.x),Mth.lerp(u,a.y,0),Mth.lerp(u,a.z,first.hip.z));
            float course=way<.05?first.yaw:(float)Math.toDegrees(Math.atan2(first.hip.x-a.x,-(first.hip.z-a.z)));
            if(leaving)course+=180;
            float turn=(float)smooth(Mth.clamp((u*way-way+.55)/.55,0,1));
            float facing=way<.05?first.yaw:course+Mth.wrapDegrees(first.yaw-course)*turn;
            // Under the doors of the nose wheel of the Su-34 he walks bent.
            double x=Math.abs(ground.x),duck=craft==FULLBACK?smooth(Mth.clamp((1.4-x)/.5,0,1))*smooth(Mth.clamp((x-.02)/.25,0,1)):0;
            return stride(ground,facing,duck,u*way,Math.min(1,Math.min(u*way,way-u*way)*4)*(leaving?-1:1));
        }
        int i=1;
        while(i<k.size()-1&&t>k.get(i).ticks)t-=k.get(i++).ticks;
        Key a=k.get(i-1),b=k.get(i);
        double u=Mth.clamp(t/b.ticks,0,1),s=Mth.lerp(.62,u,smooth(u));
        Vec3 hip=a.hip.lerp(b.hip,s);
        float yaw=a.yaw+Mth.wrapDegrees(b.yaw-a.yaw)*(float)s,lean=(float)Mth.lerp(s,a.lean,b.lean),scale=(float)Mth.lerp(s,a.scale,b.scale);
        // The weight goes over to the leg that stays.
        Vec3 right=side(yaw);
        boolean l=!same(a.limbs[0],b.limbs[0]),r=!same(a.limbs[1],b.limbs[1]);
        double shift=(l==r?0:l?1:-1)*.035*Math.sin(Math.PI*u);
        hip=hip.add(right.scale(shift));
        var limbs=new Vec3[4];
        var held=new boolean[4];
        for(int n=0;n<4;n++){
            Vec3 from=a.limbs[n]==null?free(a,n):a.limbs[n],to=b.limbs[n]==null?free(b,n):b.limbs[n];
            boolean foot=n<2;
            double w=smooth(Mth.clamp((u-(foot?.08:0))/(i==k.size()-1?foot?.92:1:foot?.84:.72),0,1));
            Vec3 at=from.lerp(to,w);
            if(from.distanceToSqr(to)>1e-4){
                double arc=Math.sin(Math.PI*w)*Math.min(.16,from.distanceTo(to)*.45);
                at=at.add(front(yaw).scale(-arc*b.back[n])).add(0,arc*b.lift[n],0);
            }
            limbs[n]=at;held[n]=b.limbs[n]!=null&&w>.98||a.limbs[n]!=null&&w<.02;
        }
        var bend=new double[4];
        for(int n=0;n<4;n++)bend[n]=Mth.lerp(s,a.bend[n],b.bend[n]);
        return new Pose(hip,yaw,lean,scale,limbs,bend,held);
    }
    private static boolean same(Vec3 a,Vec3 b){return a==b||a!=null&&b!=null&&a.distanceToSqr(b)<1e-6;}
    static double smooth(double u){return u*u*(3-2*u);}
    static Vec3 front(float yaw){double a=Math.toRadians(yaw);return new Vec3(Math.sin(a),0,-Math.cos(a));}
    static Vec3 side(float yaw){double a=Math.toRadians(yaw);return new Vec3(Math.cos(a),0,Math.sin(a));}
    /** Up along the back. */
    static Vec3 spine(float yaw,float lean){return new Vec3(0,Math.cos(lean),0).add(front(yaw).scale(Math.sin(lean)));}
    static Vec3 shoulder(Vec3 hip,float yaw,float lean,float scale,int hand){return hip.add(spine(yaw,lean).scale(10*PIXEL*scale)).add(side(yaw).scale((hand==0?-6:6)*PIXEL*scale));}
    static Vec3 hipJoint(Vec3 hip,float yaw,float scale,int foot){return hip.add(side(yaw).scale((foot==0?-2:2)*PIXEL*scale));}
    /** A limb without a hold: the foot under the hip, the hand beside the thigh. */
    private static Vec3 free(Key k,int n){
        if(n<2)return hipJoint(k.hip,k.yaw,k.scale,n).add(0,-LEG*k.scale,0);
        return shoulder(k.hip,k.yaw,k.lean,k.scale,n-2).add(0,-ARM*.96*k.scale,0).add(front(k.yaw).scale(.05)).add(side(k.yaw).scale(n==2?-.03:.03));
    }
    /** Walking: feet roll along the ground, arms swing against them. */
    private static Pose stride(Vec3 ground,float yaw,double duck,double way,double strength){
        double phase=way*Math.PI/.78,size=Math.abs(strength);
        Vec3 f=front(yaw).scale(Math.signum(strength)==0?1:Math.signum(strength)),up=new Vec3(0,1,0);
        Vec3 hip=ground.add(0,LEG-.035*size+.022*size*Math.cos(phase*2)-.13*duck,0);
        float lean=(float)(.05*size+.75*duck);
        var limbs=new Vec3[4];
        for(int n=0;n<2;n++){
            double a=phase+n*Math.PI,swing=Math.sin(a),raise=Math.max(0,Math.cos(a));
            limbs[n]=hipJoint(ground,yaw,1,n).add(f.scale(.27*swing*size)).add(up.scale(.13*raise*size));
            limbs[n+2]=shoulder(hip,yaw,lean,1,n).add(0,-ARM*(.95-.04*size),0).add(f.scale(-.22*swing*size+.04)).add(side(yaw).scale(n==0?-.02:.02));
        }
        return new Pose(hip,yaw,lean,1,limbs,new double[4],new boolean[]{raised(phase),raised(phase+Math.PI),false,false});
    }
    private static boolean raised(double a){return Math.cos(a)<=0;}
    /** Eyes of the figure, from the middle of the hull. */
    static Vec3 eyes(Pose p){return p.hip.add(spine(p.yaw,p.lean).scale(TORSO*p.scale)).add(0,.21*p.scale,0).add(front(p.yaw).scale(.10*p.scale));}
    /** Feet of the player in the world, so that his eyes are those of the figure. */
    Vec3 at(double tick){
        var p=pose(tick);
        Vec3 at;
        if(walking(tick))at=new Vec3(p.hip.x,p.hip.y-LEG+.02,p.hip.z);
        else{
            // The eyes stand a little ahead of a standing man, so the change from the walk is spread over the first key.
            double in=Mth.clamp(play(tick)/7,0,1);
            at=eyes(p).subtract(front(p.yaw).scale(.10*p.scale*(1-in))).subtract(0,EYE,0);
        }
        // Never into the ground he starts from: the server would take it for a wall.
        double floor=Math.min(0,local(start).y);
        return world(at.y<floor+.001?new Vec3(at.x,floor+.001,at.z):at);
    }
    /** Tilt of the head in degrees, down is positive. It follows the lean, so nothing snaps. */
    float nod(double tick,Pose p){
        if(walking(tick))return 4;
        double in=Mth.clamp(play(tick)/8,0,1);
        return (float)Mth.lerp(in,4,Mth.clamp(10-p.lean*38,-24,12));
    }
    float facing(double tick){return yaw+pose(tick).yaw;}

    void write(FriendlyByteBuf b){
        b.writeVarInt(carrier);b.writeVec3(origin);b.writeFloat(yaw).writeFloat(pitch).writeFloat(roll);b.writeVarInt(craft);b.writeVarInt(seat);b.writeVarInt(door);b.writeVec3(start);b.writeBoolean(leaving);
    }
    static Mount read(FriendlyByteBuf b){
        return new Mount(b.readVarInt(),b.readVec3(),b.readFloat(),b.readFloat(),b.readFloat(),Mth.clamp(b.readVarInt(),0,CRAFT.length-1),Mth.clamp(b.readVarInt(),0,3),Mth.clamp(b.readVarInt(),0,2),b.readVec3(),b.readBoolean());
    }
}
