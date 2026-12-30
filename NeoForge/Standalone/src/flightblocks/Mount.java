package flightblocks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Getting into a ground vehicle and out again, set up like a stage play: every key says where the hips are, on which step
 * each foot stands and what each hand holds. Server and client run through the same keys by the clock. Way out is the way in
 * backwards. Points are right, up and back from the middle of the hull, like in the model.
 */
record Mount(int carrier,Vec3 origin,float yaw,boolean tor,int seat,int door,Vec3 start,boolean leaving) {
    /** Lengths of the figure in blocks: a player is thirty two pixels of .0586. */
    static final double PIXEL=.9375/16,LEG=12*PIXEL,ARM=10*PIXEL,TORSO=12*PIXEL,EYE=1.62;
    /** Ticks the hatch or the door gets before somebody leaves through it. */
    static final int WAIT=14;
    /** Limbs: left foot, right foot, left hand, right hand. An empty place hangs free. yaw: 0 to the nose, 90 to the right side. */
    record Key(int ticks,Vec3 hip,float yaw,float lean,float scale,Vec3[] limbs){
        Key mirrored(){
            var m=new Vec3[4];
            for(int i=0;i<4;i++){var p=limbs[i^1];m[i]=p==null?null:flip(p);}
            return new Key(ticks,flip(hip),-yaw,lean,scale,m);
        }
        private static Vec3 flip(Vec3 p){return new Vec3(-p.x,p.y,p.z);}
    }
    /** What the figure looks like at one moment. Every limb has a place here. */
    record Pose(Vec3 hip,float yaw,float lean,float scale,Vec3[] limbs,boolean[] held){}

    private static Vec3 v(double x,double y,double z){return new Vec3(x,y,z);}
    private static Key key(int ticks,Vec3 hip,double yaw,double lean,double scale,Vec3... limbs){return new Key(ticks,hip,(float)yaw,(float)lean,(float)scale,limbs);}

    // ---- Seats

    static final float SEATED=.85f,CREWED=.80f;
    static Vec3 eye(boolean tor,int seat){
        return tor?seat==0?v(-.625,1.94,-3.375):seat==1?v(.1875,1.94,-3.375):v(-.275,1.9125,-1.5875)
            :seat==0?v(-.5625,2.80,-3.60):v(.7625*(seat-2),2.675,-.975);
    }
    /** Hands on the controls and feet on the floor of a seat. grip: how far the wheel or the levers are turned. */
    static Key seated(boolean tor,int seat,float grip){
        Vec3 e=eye(tor,seat);
        float s=!tor&&seat>0?CREWED:SEATED;
        float lean=.12f;
        Vec3 hip=e.subtract(spine(0,lean).scale(TORSO*s)).add(0,-.21*s,.10*s);
        if(!tor&&seat==0){
            double a=grip*Math.toRadians(70),r=.205;
            Vec3 c=v(-.5625,2.08,-4.07);
            // The rim lies in a sloped plane, the hands go round with it.
            Vec3 l=c.add(-Math.cos(a)*r,Math.sin(a)*r*.63,-Math.sin(a)*r*.78),q=c.add(Math.cos(a)*r,-Math.sin(a)*r*.63,Math.sin(a)*r*.78);
            return key(10,hip,0,lean,s,v(-.72,1.62,-4.02),v(-.42,1.62,-4.05),l,q);
        }
        if(tor&&seat==0)return key(10,hip,0,lean,s,v(-.72,.72,-3.84),v(-.53,.72,-3.84),v(-.81,1.30,-3.86+.05*grip),v(-.44,1.30,-3.86-.05*grip));
        double x=e.x,desk=tor?seat==1?1.26:1.32:2.27,far=tor?seat==1?-3.84:-2.06:-1.47,foot=tor?.70:1.61;
        return key(10,hip,0,lean,s,v(x-.12,foot,e.z-.34),v(x+.12,foot,e.z-.34),v(x-.17,desk,far),v(x+.17,desk,far));
    }

    /** Where somebody stands after leaving. */
    static Vec3 exit(boolean tor,int door){return tor?v(door==2?2.9:-2.9,0,-3.25):door==0?v(-2.4,0,-4.12):v(door==2?2.6:-2.6,0,-1.53);}

    // ---- The plays. Written for the left side, the right side is their mirror image.

    static List<Key> keys(boolean tor,int seat,int door){
        var k=new ArrayList<Key>();
        boolean right=door==2;
        if(tor)deck(k,seat,right);
        else if(door==0)cab(k);
        else ladder(k,seat,right);
        return k;
    }
    /** Two steps, a rail behind the door and the wheel to pull on. */
    private static void cab(List<Key> k){
        Vec3 rail=v(-1.21,1.80,-3.66),high=v(-1.21,2.25,-3.66),post=v(-1.12,1.76,-4.50),wheel=v(-.70,2.20,-4.02);
        k.add(key(0,v(-1.56,.70,-4.12),90,0,1,v(-1.56,0,-4.24),v(-1.56,0,-4.00),null,null));
        k.add(key(7,v(-1.54,.70,-4.12),90,.14,1,v(-1.56,0,-4.24),v(-1.56,0,-4.00),null,rail));
        k.add(key(6,v(-1.52,.69,-4.12),90,.24,1,v(-1.56,0,-4.24),v(-1.56,0,-4.00),post,rail));
        k.add(key(7,v(-1.48,.72,-4.13),90,.26,1,v(-1.10,.475,-4.42),v(-1.56,0,-4.00),post,rail));
        k.add(key(8,v(-1.40,1.13,-4.14),90,.24,1,v(-1.10,.475,-4.42),v(-1.05,.96,-4.27),post,rail));
        k.add(key(6,v(-1.36,1.36,-4.14),90,.26,1,v(-1.12,.72,-4.42),v(-1.05,.96,-4.27),post,high));
        k.add(key(8,v(-1.22,1.62,-4.13),90,.42,1,v(-.94,1.59,-4.36),v(-1.05,.96,-4.27),wheel,high));
        k.add(key(8,v(-.96,1.98,-4.02),80,.78,.95,v(-.80,1.59,-4.30),v(-.98,1.59,-4.02),wheel,v(-.44,1.93,-3.74)));
        k.add(key(8,v(-.70,2.04,-3.74),38,.50,.90,v(-.66,1.60,-4.24),v(-.62,1.60,-3.98),wheel,v(-.40,2.12,-3.98)));
        k.add(seated(false,0,0));
    }
    /** The hanging ladder of the operators, a rail in front of the door, then bent down through the door and past the seats. */
    private static void ladder(List<Key> k,int seat,boolean right){
        double x=-1.345;
        Vec3 low=v(-1.33,1.72,-1.93),mid=v(-1.33,2.15,-1.95),high=v(-1.33,2.55,-1.95),edge=v(-1.36,1.50,-1.27),frame=v(-1.20,2.05,-1.23);
        var own=new ArrayList<Key>();
        own.add(key(0,v(-1.88,.70,-1.53),90,0,1,v(-1.88,0,-1.65),v(-1.88,0,-1.41),null,null));
        own.add(key(6,v(-1.84,.70,-1.53),90,.12,1,v(-1.88,0,-1.65),v(-1.88,0,-1.41),low,null));
        own.add(key(6,v(-1.80,.71,-1.53),90,.16,1,v(-1.88,0,-1.65),v(-1.88,0,-1.41),low,edge));
        own.add(key(6,v(-1.72,.72,-1.53),90,.20,1,v(x,.425,-1.62),v(-1.88,0,-1.41),low,edge));
        own.add(key(7,v(-1.70,1.10,-1.53),90,.16,1,v(x,.425,-1.62),v(x,.76,-1.44),mid,edge));
        own.add(key(7,v(-1.68,1.43,-1.53),90,.16,1,v(x,1.10,-1.62),v(x,.76,-1.44),mid,frame));
        own.add(key(7,v(-1.62,1.76,-1.51),90,.30,1,v(x,1.10,-1.62),v(x,1.44,-1.44),high,frame));
        own.add(key(8,v(-1.28,1.98,-1.42),90,.82,.94,v(-1.04,1.61,-1.56),v(x,1.44,-1.44),high,frame));
        own.add(key(8,v(-.98,1.98,-1.24),70,.72,.88,v(-.92,1.61,-1.40),v(-.96,1.61,-1.14),v(-.86,2.25,-1.47),v(-.60,1.92,-.92)));
        for(var q:own)k.add(right?q.mirrored():q);
        if(seat==2){
            var q=key(9,v(-.46,1.94,-1.06),62,.62,.84,v(-.42,1.61,-1.22),v(-.50,1.61,-.98),v(-.34,2.26,-1.50),v(-.46,2.24,-.92));
            k.add(right?q.mirrored():q);
        }
        k.add(seated(false,seat,0));
    }
    /** Up the side of the Tor: a loop under the shelf, the shelf, a step, the rail on the deck. Then across the deck and down the hatch. */
    private static void deck(List<Key> k,int seat,boolean right){
        double hatch=right?-.1875:-.625;
        Vec3 stepL=v(-1.72,1.66,-3.42),stepR=v(-1.72,1.66,-3.08),railL=v(-1.44,2.39,-3.42),railR=v(-1.44,2.39,-3.08);
        var own=new ArrayList<Key>();
        own.add(key(0,v(-2.32,.70,-3.25),90,0,1,v(-2.32,0,-3.37),v(-2.32,0,-3.13),null,null));
        own.add(key(6,v(-2.26,.70,-3.25),90,.16,1,v(-2.32,0,-3.37),v(-2.32,0,-3.13),stepL,stepR));
        own.add(key(7,v(-2.14,.74,-3.25),90,.22,1,v(-1.88,.59,-3.34),v(-2.32,0,-3.13),stepL,stepR));
        own.add(key(8,v(-2.06,1.24,-3.25),90,.16,1,v(-1.88,.59,-3.34),v(-1.72,1.15,-3.14),stepL,stepR));
        own.add(key(8,v(-1.96,1.78,-3.25),90,.22,1,v(-1.72,1.15,-3.36),v(-1.72,1.15,-3.14),railL,railR));
        own.add(key(7,v(-1.90,1.85,-3.25),90,.42,1,v(-1.72,1.15,-3.36),v(-1.67,1.65,-3.14),railL,railR));
        own.add(key(9,v(-1.60,2.38,-3.25),90,.92,1,v(-1.24,2.19,-3.38),v(-1.67,1.65,-3.14),railL,railR));
        own.add(key(8,v(-1.22,2.86,-3.25),90,.24,1,v(-1.24,2.19,-3.38),v(-1.10,2.19,-3.12),null,null));
        // Small steps over the deck until the feet stand at the rim.
        double at=-1.10;
        boolean left=true;
        while(at<hatch-.36){
            double next=Math.min(hatch-.30,at+.36);
            var last=own.get(own.size()-1).limbs;
            own.add(key(7,v((at+next)/2,2.885,-3.25),90,.06,1,left?v(next,2.19,-3.37):last[0],left?last[1]:v(next,2.19,-3.13),null,null));
            at=next;left=!left;
        }
        Vec3 rimL=v(hatch-.30,2.25,-3.42),rimR=v(hatch-.30,2.25,-3.08);
        var last=own.get(own.size()-1).limbs;
        own.add(key(9,v(hatch-.38,2.38,-3.25),90,.92,1,v(hatch+.02,1.90,-3.34),last[1],rimL,rimR));
        own.add(key(8,v(hatch-.10,2.12,-3.25),70,.45,.95,v(hatch-.02,1.56,-3.36),v(hatch+.04,1.60,-3.16),rimL,rimR));
        own.add(key(9,v(hatch,1.80,-3.24),12,.10,.88,v(hatch-.11,1.20,-3.40),v(hatch+.11,1.20,-3.40),v(hatch-.31,2.24,-3.26),v(hatch+.31,2.24,-3.26)));
        for(var q:own)k.add(right?q.mirrored():q);
        if(seat==2){
            // The operator goes on through the gate behind the commander's seat.
            k.add(key(9,v(.40,1.36,-3.10),130,.55,.85,v(.52,.70,-3.16),v(.40,.70,-3.20),v(.55,1.46,-2.94),v(.36,1.40,-2.96)));
            k.add(key(10,v(.76,1.28,-2.52),172,.85,.85,v(.84,.70,-2.44),v(.66,.70,-2.72),v(.96,1.66,-2.30),v(.58,1.60,-2.46)));
            k.add(key(10,v(.40,1.28,-1.78),250,.70,.85,v(.36,.70,-1.72),v(.46,.70,-1.98),v(.10,1.30,-1.62),v(.30,1.34,-2.06)));
        }
        k.add(seated(true,seat,0));
    }

    // ---- The clock

    private List<Key> keys(){return keys(tor,seat,door);}
    private Vec3 world(Vec3 p){
        Vec3 f=Vec3.directionFromRotation(0,yaw),side=Vec3.directionFromRotation(0,yaw+90);
        return origin.add(side.scale(p.x)).add(0,p.y,0).add(f.scale(-p.z));
    }
    private Vec3 local(Vec3 p){
        Vec3 d=p.subtract(origin),f=Vec3.directionFromRotation(0,yaw),side=Vec3.directionFromRotation(0,yaw+90);
        return new Vec3(d.dot(side),d.y,-d.dot(f));
    }
    private int approach(){
        Vec3 a=local(start),b=keys().get(0).hip;
        return Math.max(leaving?6:14,Climb.pace(Math.hypot(a.x-b.x,a.z-b.z),.12));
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
            int n=approach();
            double u=Mth.clamp((t+n)/n,0,1),way=Math.hypot(a.x-first.hip.x,a.z-first.hip.z);
            // Even pace, a soft start and a soft stop.
            u=u+Math.sin(u*Math.PI*2)*-.06;
            Vec3 ground=new Vec3(Mth.lerp(u,a.x,first.hip.x),Mth.lerp(u,a.y,0),Mth.lerp(u,a.z,first.hip.z));
            float course=way<.05?first.yaw:(float)Math.toDegrees(Math.atan2(first.hip.x-a.x,-(first.hip.z-a.z)));
            if(leaving)course+=180;
            float turn=(float)smooth(Mth.clamp((u*way-way+.55)/.55,0,1));
            float facing=way<.05?first.yaw:course+Mth.wrapDegrees(first.yaw-course)*turn;
            return stride(ground,facing,u*way,Math.min(1,Math.min(u*way,way-u*way)*4)*(leaving?-1:1));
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
                at=at.add(front(yaw).scale(-arc*(foot?.75:.6))).add(0,arc*(foot?.8:.25),0);
            }
            limbs[n]=at;held[n]=b.limbs[n]!=null&&w>.98||a.limbs[n]!=null&&w<.02;
        }
        return new Pose(hip,yaw,lean,scale,limbs,held);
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
    private static Pose stride(Vec3 ground,float yaw,double way,double strength){
        double phase=way*Math.PI/.78,size=Math.abs(strength);
        Vec3 f=front(yaw).scale(Math.signum(strength)==0?1:Math.signum(strength)),up=new Vec3(0,1,0);
        Vec3 hip=ground.add(0,LEG-.035*size+.022*size*Math.cos(phase*2),0);
        float lean=(float)(.05*size);
        var limbs=new Vec3[4];
        for(int n=0;n<2;n++){
            double a=phase+n*Math.PI,swing=Math.sin(a),raise=Math.max(0,Math.cos(a));
            limbs[n]=hipJoint(ground,yaw,1,n).add(f.scale(.27*swing*size)).add(up.scale(.13*raise*size));
            limbs[n+2]=shoulder(hip,yaw,lean,1,n).add(0,-ARM*(.95-.04*size),0).add(f.scale(-.22*swing*size+.04)).add(side(yaw).scale(n==0?-.02:.02));
        }
        return new Pose(hip,yaw,lean,1,limbs,new boolean[]{raised(phase),raised(phase+Math.PI),false,false});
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
    float facing(double tick){return yaw+pose(tick).yaw;}

    void write(FriendlyByteBuf b){
        b.writeVarInt(carrier);b.writeVec3(origin);b.writeFloat(yaw).writeBoolean(tor);b.writeVarInt(seat);b.writeVarInt(door);b.writeVec3(start);b.writeBoolean(leaving);
    }
    static Mount read(FriendlyByteBuf b){
        return new Mount(b.readVarInt(),b.readVec3(),b.readFloat(),b.readBoolean(),Mth.clamp(b.readVarInt(),0,3),Mth.clamp(b.readVarInt(),0,2),b.readVec3(),b.readBoolean());
    }
}
