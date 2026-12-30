package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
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
        var f=new Figure(stack.last(),buffers.getBuffer(RenderType.entityCutoutNoCull(skin.texture())),light,Mount.PIXEL*m.scale());
        for(var part:Body.parts(m,headYaw,headPitch,slim)){
            boolean left=part.name().contains("left");
            // Corner of the part on the skin, of its second layer, and the size of the box in pixels of the skin.
            if(part.name().equals("body"))f.box(part,8,4,16,16,16,32,.25,p.isModelPartShown(PlayerModelPart.JACKET));
            else if(part.name().equals("head"))f.box(part,8,8,0,0,32,0,.5,p.isModelPartShown(PlayerModelPart.HAT));
            else if(part.name().endsWith("leg"))f.box(part,4,4,left?16:0,left?48:16,0,left?48:32,.25,p.isModelPartShown(left?PlayerModelPart.LEFT_PANTS_LEG:PlayerModelPart.RIGHT_PANTS_LEG));
            else f.box(part,slim?3:4,4,left?32:40,left?48:16,left?48:40,left?48:32,.25,p.isModelPartShown(left?PlayerModelPart.LEFT_SLEEVE:PlayerModelPart.RIGHT_SLEEVE));
        }
    }
    private void box(Body.Part p,int w,int d,int u,int v,int u2,int v2,double grow,boolean second){
        box(p,w,d,u,v,0);
        if(second)box(p,w,d,u2,v2,grow*pixel);
    }
    private void box(Body.Part p,int w,int d,int u,int v,double grow){
        Vec3 a=p.top().subtract(p.down().scale(grow)),b=p.top().add(p.down().scale(p.h()+grow));
        Vec3 sx=p.side().scale(p.w()*.5+grow),fz=p.front().scale(p.d()*.5+grow),side=p.side(),front=p.front(),down=p.down();
        // Seen from the front the right hand of the player is on the left.
        Vec3 rf=sx.add(fz),lf=fz.subtract(sx),rb=sx.subtract(fz),lb=sx.add(fz).scale(-1);
        int y0=v+d+p.from(),y1=y0+p.count();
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
