package flightblocks;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

/** A client-only snapshot of a severed assembly. Never holds a reference to its aircraft. */
final class Breakup extends Particle {
    static final int FUSELAGE=8;
    private static final int GROUND_LIFETIME=900;
    private final List<float[]> faces;
    private final ResourceLocation texture;
    private final Quaternionf attitude;
    private final float pitchRate,rollRate;
    private final boolean wreck;
    private Quaternionf restingAttitude;
    private int restingTicks;
    private float restingOffset;

    private Breakup(Jet jet,int piece,Vec3 center,ResourceLocation tex,List<float[]> faces,boolean wreck){
        super((ClientLevel)jet.level(),center.x,center.y,center.z);
        this.faces=faces;
        this.wreck=wreck;
        texture=tex;
        attitude=new Quaternionf(jet.rotation(1));
        float sign=piece%2==0?-1:1;
        var kick=attitude.transform(new Vector3f(sign*.55f,.29f+random.nextFloat()*.32f,.14f));
        Vec3 motion=jet.flightVelocity().scale(wreck?.35:.94);
        xd=motion.x+kick.x;yd=motion.y+kick.y;zd=motion.z+kick.z;
        if(wreck)yd=Math.max(.16,yd);
        pitchRate=(random.nextFloat()-.5f)*.24f;
        rollRate=sign*(.09f+.12f*random.nextFloat());
        gravity=1.2f;friction=.957f;lifetime=90;
        setSize(.55f,.35f);
    }

    static int tailPart(String name){return BlockStrike.tailPart(name);}
    private static boolean belongs(JetRenderer renderer,JetRenderer.Part p,int piece){
        if(piece==FUSELAGE)return p.name().equals("airframe")||p.name().equals("pilot_shell_body");
        if(piece>=4)return tailPart(p.name())==piece-4;
        String suffix=piece%2==0?"_l":"_r";
        for(;p!=null;p=renderer.parts.get(p.parent())){
            String n=p.name();
            if(n.equals("move_fb_flex"+suffix))return piece<2;
            if(n.equals("move_fb_fold"+suffix)||n.equals("move_fb_tip"+suffix)||
                n.equals("move_fb_break"+suffix)||n.equals("move_fb_ailbreak"+suffix))return true;
        }
        return false;
    }
    static void spawn(Jet jet,int piece,boolean wreck){
        var mc=Minecraft.getInstance();
        if(!(mc.getEntityRenderDispatcher().getRenderer(jet) instanceof JetRenderer renderer))return;
        if(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(jet.position())>256*256)return;
        List<float[]> faces=new ArrayList<>();
        Vector3f lo=new Vector3f(Float.POSITIVE_INFINITY),hi=new Vector3f(Float.NEGATIVE_INFINITY),v=new Vector3f();
        for(var part:renderer.parts.values()){
            if(part.material()!=0||part.vertices().length==0||!belongs(renderer,part,piece))continue;
            PoseStack stack=new PoseStack();
            if(!renderer.apply(stack,part,jet,1,0))continue;
            float[] data=part.vertices().clone();
            for(int i=0;i<data.length;i+=9){
                v.set(data[i],data[i+1],data[i+2]).mulPosition(stack.last().pose());
                lo.min(v);hi.max(v);
                data[i]=v.x;data[i+1]=v.y;data[i+2]=v.z;
                v.set(data[i+5],data[i+6],data[i+7]).mul(stack.last().normal());
                data[i+5]=v.x;data[i+6]=v.y;data[i+7]=v.z;
            }
            if(wreck)scorchFaces(data);
            faces.add(data);
        }
        if(faces.isEmpty())return;
        var pivot=lo.add(hi).mul(.5f);
        for(float[] data:faces)for(int i=0;i<data.length;i+=9){
            data[i]-=pivot.x;data[i+1]-=pivot.y;data[i+2]-=pivot.z;
        }
        var center=jet.position().add(Jet.transform(new Vec3(pivot.x,pivot.y,pivot.z),jet.rotation(1)));
        mc.particleEngine.add(new Breakup(jet,piece,center,renderer.getTextureLocation(jet),faces,wreck));
    }
    private static void scorchFaces(float[] vertices){
        for(int face=0;face<vertices.length;face+=36){
            float x=0,y=0,z=0;
            for(int i=face;i<face+36;i+=9){
                x+=vertices[i];y+=vertices[i+1];z+=vertices[i+2];
            }
            // Use one tint for the entire quad and group nearby faces into scorch patches.
            int tint=scorchTint(Mth.floor(x*.31f),Mth.floor(y*.31f),Mth.floor(z*.31f));
            for(int i=face+8;i<face+36;i+=9){
                int paint=(int)vertices[i];
                int red=((paint>>16)&255)*((tint>>16)&255)/255;
                int green=((paint>>8)&255)*((tint>>8)&255)/255;
                int blue=(paint&255)*(tint&255)/255;
                vertices[i]=red<<16|green<<8|blue;
            }
        }
    }
    static int scorchTint(int x,int y,int z){
        int hash=x*73428767^y*912931^z*19349663;
        hash=(hash^(hash>>>13))*0x5bd1e995;
        int patch=(hash^(hash>>>15))&255;
        return patch<115?0x2e2822:patch<215?0x503c2d:0x76543a;
    }
    private void settle(){
        var angles=attitude.getEulerAnglesYXZ(new Vector3f());
        restingAttitude=new Quaternionf().rotationY(angles.y).rotateZ(Math.copySign(.24f,rollRate));
        var point=new Vector3f();
        float bottom=Float.POSITIVE_INFINITY;
        for(float[] data:faces)for(int i=0;i<data.length;i+=9){
            restingAttitude.transform(point.set(data[i],data[i+1],data[i+2]));
            bottom=Math.min(bottom,point.y);
        }
        restingOffset=-bottom+.015f;
        xo=x;yo=y;zo=z;
        xd=yd=zd=0;
    }
    @Override public void tick(){
        if(restingAttitude!=null){
            if(++restingTicks>=GROUND_LIFETIME)remove();
            return;
        }
        super.tick();
        if(age<18&&age%2==0)level.addParticle(ParticleTypes.SMOKE,x,y,z,0,.03,0);
        if(level.getBlockState(net.minecraft.core.BlockPos.containing(x,y,z)).liquid())remove();
        else if(onGround){
            if(wreck&&isAlive())settle();
            else remove();
        }
    }
    @Override public AABB getRenderBoundingBox(float t){return getBoundingBox().inflate(6);}
    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.CUSTOM;}
    @Override public void render(VertexConsumer unused,Camera camera,float t){
        var eye=camera.getPosition();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.entityCutoutNoCull(texture);
        var out=buffers.getBuffer(type);
        var pose=new PoseStack();
        pose.translate(Mth.lerp(t,xo,x)-eye.x,Mth.lerp(t,yo,y)-eye.y+restingOffset,Mth.lerp(t,zo,z)-eye.z);
        if(restingAttitude!=null)pose.mulPose(restingAttitude);
        else{
            pose.mulPose(attitude);
            pose.mulPose(new Quaternionf().rotateXYZ((age+t)*pitchRate,0,(age+t)*rollRate));
        }
        int light=getLightColor(t);
        for(float[] v:faces)for(int i=0;i<v.length;i+=9)
            out.addVertex(pose.last(),v[i],v[i+1],v[i+2]).setColor(0xff000000|(int)v[i+8]).setUv(v[i+3],v[i+4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),v[i+5],v[i+6],v[i+7]);
        buffers.endBatch(type);
    }
}
