package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;

/** A player with elbows and knees. The limbs bend by themselves so that hands and feet reach their places. Wears the player's own skin. */
final class Figure {
    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final int light;
    private final double pixel;
    private Figure(PoseStack.Pose pose,VertexConsumer out,int light,double pixel){this.pose=pose;this.out=out;this.light=light;this.pixel=pixel;}

    /** The figure stands in the space of the stack. headYaw and headPitch in degrees, headYaw in the same frame as the pose. */
    static void draw(AbstractClientPlayer p,Mount.Pose m,float headYaw,float headPitch,PoseStack stack,MultiBufferSource buffers,int light){
        if(p.isInvisible())return;
        var skin=p.getSkin();
        boolean slim=skin.model()==PlayerSkin.Model.SLIM;
        double px=Mount.PIXEL*m.scale();
        var f=new Figure(stack.last(),buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture())),light,px);
        Vec3 side=Mount.side(m.yaw()),front=Mount.front(m.yaw()),up=Mount.spine(m.yaw(),m.lean()),chest=side.cross(up).scale(-1);
        if(chest.dot(front)<0)chest=chest.scale(-1);
        // Torso from the neck down.
        Vec3 neck=m.hip().add(up.scale(12*px));
        f.box(neck,side,chest,up.scale(-1),8,12,4,0,16,16,12,0);
        if(p.isModelPartShown(PlayerModelPart.JACKET))f.box(neck,side,chest,up.scale(-1),8,12,4,0,16,32,12,.25);
        // The head looks where the player looks, within reason.
        float turn=m.yaw()+Mth.clamp(Mth.wrapDegrees(headYaw-m.yaw()),-70,70),nod=Mth.clamp(headPitch,-50,55)*Mth.DEG_TO_RAD;
        Vec3 hs=Mount.side(turn),hf=Mount.front(turn),look=hf.scale(Math.cos(nod)).add(0,-Math.sin(nod),0),crown=new Vec3(0,Math.cos(nod),0).add(hf.scale(Math.sin(nod)));
        Vec3 top=neck.add(crown.scale(8*px)).add(up.scale(.2*px));
        f.box(top,hs,look,crown.scale(-1),8,8,8,0,0,0,8,0);
        if(p.isModelPartShown(PlayerModelPart.HAT))f.box(top,hs,look,crown.scale(-1),8,8,8,0,32,0,8,.5);
        for(int i=0;i<2;i++){
            Vec3 hip=Mount.hipJoint(m.hip(),m.yaw(),m.scale(),i);
            Vec3 pole=front.add(side.scale(i==0?-.22:.22)).add(0,.25,0);
            boolean pants=p.isModelPartShown(i==0?PlayerModelPart.LEFT_PANTS_LEG:PlayerModelPart.RIGHT_PANTS_LEG);
            f.limb(hip,m.limbs()[i],6,6,pole,side,4,i==0?16:0,i==0?48:16,i==0?0:0,i==0?48:32,pants);
            Vec3 shoulder=Mount.shoulder(m.hip(),m.yaw(),m.lean(),m.scale(),i);
            Vec3 bend=side.scale(i==0?-.75:.75).add(front.scale(-.55)).add(0,-.8,0);
            boolean sleeve=p.isModelPartShown(i==0?PlayerModelPart.LEFT_SLEEVE:PlayerModelPart.RIGHT_SLEEVE);
            f.limb(shoulder,m.limbs()[i+2],5,5,bend,side,slim?3:4,i==0?32:40,i==0?48:16,i==0?48:40,i==0?48:32,sleeve);
        }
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
    private void limb(Vec3 root,Vec3 goal,double upper,double lower,Vec3 pole,Vec3 side,int width,int u,int v,int u2,int v2,boolean cover){
        // Out of reach by a hand's breadth: the limb gives a little instead of letting go.
        double stretch=Mth.clamp(goal.distanceTo(root)/((upper+lower)*pixel),1,1.45),a=upper*pixel*stretch,b=lower*pixel*stretch;
        Vec3 knee=joint(root,goal,a,b,pole),way=goal.subtract(knee);
        Vec3 end=knee.add((way.lengthSqr()<1e-8?new Vec3(0,-1,0):way.normalize()).scale(b));
        boolean arm=upper<6;
        piece(root,knee,side,pole,width,arm,true,u,v,0);piece(knee,end,side,pole,width,arm,false,u,v,0);
        if(cover){piece(root,knee,side,pole,width,arm,true,u2,v2,.25);piece(knee,end,side,pole,width,arm,false,u2,v2,.25);}
    }
    private void piece(Vec3 a,Vec3 b,Vec3 side,Vec3 pole,int width,boolean arm,boolean first,int u,int v,double grow){
        Vec3 down=b.subtract(a).normalize();
        Vec3 x=side.subtract(down.scale(side.dot(down)));
        // A limb that points along the side axis takes its bearing from the bend instead.
        if(x.lengthSqr()<.05)x=pole.subtract(down.scale(pole.dot(down))).cross(down);
        x=x.normalize();
        Vec3 front=x.cross(down).normalize();
        if(front.dot(Vec3.ZERO.add(pole))<0&&!arm&&Math.abs(down.y)<.2)front=front.scale(1);
        // The arm starts two pixels above its joint. Pieces overlap a little, so a bent joint shows no gap.
        double before=first?arm?2:0:.9,length=b.subtract(a).length()/pixel+before+(first?.9:0);
        int from=first?0:6,rows=6;
        box(a.subtract(down.scale(before*pixel)),x,front,down,width,length,4,from,u,v,rows,grow);
    }
    /**
     * A box that hangs from the middle of its top face. skin rows from..from+rows of a part twelve high are stretched over its length.
     */
    private void box(Vec3 top,Vec3 side,Vec3 front,Vec3 down,int w,double h,int d,int from,int u,int v,int rows,double grow){
        double hw=(w*.5+grow)*pixel,hd=(d*.5+grow)*pixel;
        Vec3 a=top.subtract(down.scale(grow*pixel)),b=top.add(down.scale((h+grow)*pixel));
        Vec3 sx=side.scale(hw),fz=front.scale(hd);
        // Seen from the front the right hand of the player is on the left.
        Vec3 rf=sx.add(fz),lf=fz.subtract(sx),rb=sx.subtract(fz),lb=sx.add(fz).scale(-1);
        int y0=v+d+from,y1=y0+rows;
        face(a.add(rf),a.add(lf),b.add(lf),b.add(rf),front,u+d,y0,u+d+w,y1);
        face(a.add(lb),a.add(rb),b.add(rb),b.add(lb),front.scale(-1),u+2*d+w,y0,u+2*d+2*w,y1);
        face(a.add(rb),a.add(rf),b.add(rf),b.add(rb),side,u,y0,u+d,y1);
        face(a.add(lf),a.add(lb),b.add(lb),b.add(lf),side.scale(-1),u+d+w,y0,u+2*d+w,y1);
        face(a.add(rb),a.add(lb),a.add(lf),a.add(rf),down.scale(-1),u+d,v,u+d+w,v+d);
        face(b.add(rf),b.add(lf),b.add(lb),b.add(rb),down,u+d+w,v,u+d+2*w,v+d);
    }
    private void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 n,double u0,double v0,double u1,double v1){
        put(a,n,u0,v0);put(b,n,u1,v0);put(c,n,u1,v1);put(d,n,u0,v1);
    }
    private void put(Vec3 p,Vec3 n,double u,double v){
        out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(-1).setUv((float)(u/64),(float)(v/64)).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
