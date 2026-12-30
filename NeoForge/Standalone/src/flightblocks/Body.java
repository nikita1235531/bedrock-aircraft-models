package flightblocks;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The figure as a set of boxes: where every piece of it is in one pose. Drawing and the test for free space use the same pieces. */
final class Body {
    /** A box that hangs from the middle of its top face. Width, height and depth in blocks. rows from..from+count of the skin cover its height. */
    record Part(String name,Vec3 top,Vec3 side,Vec3 front,Vec3 down,double w,double h,double d,int from,int count){}

    /** headYaw in the frame of the pose, both angles in degrees. */
    static List<Part> parts(Mount.Pose m,float headYaw,float headPitch,boolean slim){
        var out=new ArrayList<Part>(10);
        double px=Mount.PIXEL*m.scale();
        Vec3 side=Mount.side(m.yaw()),front=Mount.front(m.yaw()),up=Mount.spine(m.yaw(),m.lean()),chest=side.cross(up).scale(-1);
        if(chest.dot(front)<0)chest=chest.scale(-1);
        Vec3 neck=m.hip().add(up.scale(12*px));
        out.add(new Part("body",neck,side,chest,up.scale(-1),8*px,12*px,4*px,0,12));
        // The head looks where the player looks, within reason.
        float turn=m.yaw()+Mth.clamp(Mth.wrapDegrees(headYaw-m.yaw()),-70,70),nod=Mth.clamp(headPitch,-50,55)*Mth.DEG_TO_RAD;
        Vec3 hs=Mount.side(turn),hf=Mount.front(turn),look=hf.scale(Math.cos(nod)).add(0,-Math.sin(nod),0),crown=new Vec3(0,Math.cos(nod),0).add(hf.scale(Math.sin(nod)));
        out.add(new Part("head",neck.add(crown.scale(8*px)).add(up.scale(.2*px)),hs,look,crown.scale(-1),8*px,8*px,8*px,0,8));
        for(int i=0;i<2;i++){
            String which=i==0?"left ":"right ";
            Vec3 bend=front.add(side.scale(i==0?-.22:.22)).add(0,.25,0);
            limb(out,which+"leg",Mount.hipJoint(m.hip(),m.yaw(),m.scale(),i),m.limbs()[i],m.bend()[i],6*px,bend,side,4*px,px,false);
            Vec3 elbow=side.scale(i==0?-.75:.75).add(front.scale(-.55)).add(0,-.8,0);
            limb(out,which+"arm",Mount.shoulder(m.hip(),m.yaw(),m.lean(),m.scale(),i),m.limbs()[i+2],m.bend()[i+2],5*px,elbow,side,(slim?3:4)*px,px,true);
        }
        return out;
    }
    /** Middle joint of two bones that lead from a to b. It gives way to the side of the pole. */
    static Vec3 joint(Vec3 a,Vec3 b,double upper,double lower,Vec3 pole){
        Vec3 d=b.subtract(a);
        double n=Mth.clamp(d.length(),Math.abs(upper-lower)+1e-3,upper+lower-1e-4);
        Vec3 way=d.lengthSqr()<1e-8?new Vec3(0,-1,0):d.normalize();
        double along=(n*n+upper*upper-lower*lower)/(2*n),off=Math.sqrt(Math.max(0,upper*upper-along*along));
        Vec3 out=pole.subtract(way.scale(pole.dot(way)));
        out=out.lengthSqr()<1e-8?new Vec3(1,0,0):out.normalize();
        return a.add(way.scale(along)).add(out.scale(off));
    }
    private static void limb(List<Part> out,String name,Vec3 root,Vec3 goal,double twist,double bone,Vec3 pole,Vec3 side,double width,double px,boolean arm){
        if(Math.abs(twist)>1e-4){
            Vec3 axis=goal.subtract(root).normalize();
            pole=pole.scale(Math.cos(twist)).add(axis.cross(pole).scale(Math.sin(twist))).add(axis.scale(axis.dot(pole)*(1-Math.cos(twist))));
        }
        // Out of reach by a finger's breadth: the limb gives a little instead of letting go.
        double b=bone*Mth.clamp(goal.distanceTo(root)/(2*bone),1,1.06);
        Vec3 knee=joint(root,goal,b,b,pole),way=goal.subtract(knee);
        Vec3 end=knee.add((way.lengthSqr()<1e-8?new Vec3(0,-1,0):way.normalize()).scale(b));
        piece(out,"upper "+name,root,knee,side,pole,width,px,arm,true);piece(out,"lower "+name,knee,end,side,pole,width,px,arm,false);
    }
    private static void piece(List<Part> out,String name,Vec3 a,Vec3 b,Vec3 side,Vec3 pole,double width,double px,boolean arm,boolean first){
        Vec3 down=b.subtract(a).normalize(),x=side.subtract(down.scale(side.dot(down)));
        // A limb that points along the side axis takes its bearing from the bend instead.
        if(x.lengthSqr()<.05)x=pole.subtract(down.scale(pole.dot(down))).cross(down);
        x=x.normalize();
        // The arm starts two pixels above its joint. Pieces overlap a little, so a bent joint shows no gap.
        double before=(first?arm?2:0:.9)*px;
        out.add(new Part(name,a.subtract(down.scale(before)),x,x.cross(down).normalize(),down,width,b.subtract(a).length()+before+(first?.9*px:0),4*px,first?0:6,6));
    }
}
