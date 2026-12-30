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
    private static final int HULL_SECTIONS=3;
    private static final int FIRST_SHARD=FUSELAGE+HULL_SECTIONS;
    private static final int GROUND_LIFETIME=900;
    private static final ResourceLocation SCORCHED_METAL=FlightBlocks.id("textures/bedrock/wreck/scorched_metal.png");
    private final List<float[]> faces;
    private final ResourceLocation texture;
    private final Quaternionf attitude;
    private final float pitchRate,rollRate;
    private final boolean wreck,burning;
    private Quaternionf restingAttitude;
    private int restingTicks;
    private float restingOffset;

    private Breakup(Jet jet,int piece,Vec3 center,ResourceLocation tex,List<float[]> faces,boolean wreck){
        super((ClientLevel)jet.level(),center.x,center.y,center.z);
        this.faces=faces;
        this.wreck=wreck;
        burning=piece==FUSELAGE&&!wreck;
        texture=tex;
        attitude=new Quaternionf(jet.rotation(1));
        float sign=piece%2==0?-1:1;
        var kick=new Vector3f(sign*.55f,.29f+random.nextFloat()*.32f,.14f);
        if(piece>=FIRST_SHARD){
            int chip=piece-FIRST_SHARD;
            kick.set(sign*(.58f+random.nextFloat()*.62f),.42f+random.nextFloat()*.32f,
                (chip/2-1)*.52f+(random.nextFloat()-.5f)*.28f);
        }else if(piece>=FUSELAGE){
            int section=piece-FUSELAGE;
            kick.set((section-1)*.34f,.26f+random.nextFloat()*.27f,(section-1)*.52f);
        }
        attitude.transform(kick);
        Vec3 motion=jet.flightVelocity().scale(wreck?.35:.94);
        xd=motion.x+kick.x;yd=motion.y+kick.y;zd=motion.z+kick.z;
        if(wreck)yd=Math.max(.16,yd);
        pitchRate=burning?.012f:(random.nextFloat()-.5f)*.24f;
        rollRate=burning?.037f:sign*(.09f+.12f*random.nextFloat());
        gravity=1.2f;friction=.957f;lifetime=90;
        if(burning){
            friction=.991f;
            gravity=1.35f;
            lifetime=180;
        }
        if(piece>=FIRST_SHARD)setSize(.22f,.13f);
        else setSize(.55f,.35f);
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
        int range=piece==FUSELAGE&&!wreck?512:256;
        if(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(jet.position())>range*range)return;
        List<float[]> faces=new ArrayList<>();
        var v=new Vector3f();
        float lowerZ=Float.POSITIVE_INFINITY,upperZ=Float.NEGATIVE_INFINITY;
        for(var part:renderer.parts.values()){
            if(part.material()!=0||part.vertices().length==0||!belongs(renderer,part,piece))continue;
            PoseStack stack=new PoseStack();
            if(!renderer.apply(stack,part,jet,1,0))continue;
            float[] data=part.vertices().clone();
            for(int i=0;i<data.length;i+=9){
                v.set(data[i],data[i+1],data[i+2]).mulPosition(stack.last().pose());
                if(piece==FUSELAGE){
                    lowerZ=Math.min(lowerZ,v.z);
                    upperZ=Math.max(upperZ,v.z);
                }
                data[i]=v.x;data[i+1]=v.y;data[i+2]=v.z;
                v.set(data[i+5],data[i+6],data[i+7]).mul(stack.last().normal());
                data[i+5]=v.x;data[i+6]=v.y;data[i+7]=v.z;
            }
            if(wreck)applyScorchedMetal(data);
            faces.add(data);
        }
        if(faces.isEmpty())return;
        if(piece==FUSELAGE&&wreck){
            float[][] sections=splitHull(faces,lowerZ,upperZ);
            for(int section=0;section<sections.length;section++){
                float[] shell=sections[section];
                if(shell.length==0)continue;
                for(int i=0;i<2;i++){
                    int chip=section*2+i;
                    float[] plate=shard(shell,chip);
                    if(plate!=null)addParticle(mc,jet,renderer,FIRST_SHARD+chip,List.of(plate),true);
                }
                addParticle(mc,jet,renderer,FUSELAGE+section,List.of(shell),true);
            }
            return;
        }
        addParticle(mc,jet,renderer,piece,faces,wreck);
    }
    private static void addParticle(Minecraft mc,Jet jet,JetRenderer renderer,int piece,List<float[]> faces,boolean wreck){
        var lo=new Vector3f(Float.POSITIVE_INFINITY);
        var hi=new Vector3f(Float.NEGATIVE_INFINITY);
        var point=new Vector3f();
        for(float[] data:faces)for(int i=0;i<data.length;i+=9){
            point.set(data[i],data[i+1],data[i+2]);
            lo.min(point);hi.max(point);
        }
        var pivot=lo.add(hi).mul(.5f);
        for(float[] data:faces)for(int i=0;i<data.length;i+=9){
            data[i]-=pivot.x;data[i+1]-=pivot.y;data[i+2]-=pivot.z;
        }
        var center=jet.position().add(Jet.transform(new Vec3(pivot.x,pivot.y,pivot.z),jet.rotation(1)));
        var texture=wreck?SCORCHED_METAL:renderer.getTextureLocation(jet);
        mc.particleEngine.add(new Breakup(jet,piece,center,texture,faces,wreck));
    }
    static float[][] splitHull(List<float[]> faces,float lowerZ,float upperZ){
        float span=Math.max(.001f,upperZ-lowerZ);
        int[] offsets=new int[HULL_SECTIONS];
        for(float[] data:faces)for(int i=0;i<data.length;i+=36)
            offsets[hullSection(data,i,lowerZ,span)]+=36;
        float[][] sections=new float[HULL_SECTIONS][];
        for(int i=0;i<HULL_SECTIONS;i++){
            sections[i]=new float[offsets[i]];
            offsets[i]=0;
        }
        for(float[] data:faces)for(int i=0;i<data.length;i+=36){
            int section=hullSection(data,i,lowerZ,span);
            System.arraycopy(data,i,sections[section],offsets[section],36);
            offsets[section]+=36;
        }
        return sections;
    }
    private static int hullSection(float[] data,int i,float lowerZ,float span){
        float z=(data[i+2]+data[i+11]+data[i+20]+data[i+29])*.25f;
        float position=(z-lowerZ)/span;
        return position<.30f?0:position<.68f?1:2;
    }
    static float[] shard(float[] shell,int chip){
        int quads=shell.length/36;
        for(int attempt=0;attempt<quads;attempt++){
            int start=((chip*17+attempt)%quads)*36;
            var a=new Vector3f(shell[start],shell[start+1],shell[start+2]);
            var b=new Vector3f(shell[start+9],shell[start+10],shell[start+11]);
            var c=new Vector3f(shell[start+18],shell[start+19],shell[start+20]);
            if(new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).lengthSquared()<.0004f)continue;
            float[] plate=java.util.Arrays.copyOfRange(shell,start,start+36);
            var center=new Vector3f();
            float edge=0;
            for(int i=0;i<36;i+=9)center.add(plate[i],plate[i+1],plate[i+2]);
            center.mul(.25f);
            for(int i=0;i<36;i+=9)
                edge=Math.max(edge,center.distance(plate[i],plate[i+1],plate[i+2]));
            float scale=(.18f+(chip%3)*.085f)/edge;
            for(int i=0;i<36;i+=9){
                plate[i]=center.x+(plate[i]-center.x)*scale;
                plate[i+1]=center.y+(plate[i+1]-center.y)*scale;
                plate[i+2]=center.z+(plate[i+2]-center.z)*scale;
            }
            return plate;
        }
        return null;
    }
    static void applyScorchedMetal(float[] vertices){
        for(int face=0;face<vertices.length;face+=36){
            float x=0,y=0,z=0;
            for(int i=face;i<face+36;i+=9){
                x+=vertices[i];y+=vertices[i+1];z+=vertices[i+2];
            }
            // Project the repeatable metal onto each face along its main normal.
            // The source UVs refer to the aircraft livery, which is not drawn on wreckage.
            float nx=Math.abs(vertices[face+5]),ny=Math.abs(vertices[face+6]),nz=Math.abs(vertices[face+7]);
            boolean side=nx>=ny&&nx>=nz;
            boolean top=!side&&ny>=nz;
            int tint=scorchTint(Mth.floor(x*.31f),Mth.floor(y*.31f),Mth.floor(z*.31f));
            for(int i=face;i<face+36;i+=9){
                vertices[i+3]=(side?vertices[i+2]:vertices[i])*.36f;
                vertices[i+4]=(top?vertices[i+2]:vertices[i+1])*.36f;
                vertices[i+8]=tint;
            }
        }
    }
    static int scorchTint(int x,int y,int z){
        int hash=x*73428767^y*912931^z*19349663;
        hash=(hash^(hash>>>13))*0x5bd1e995;
        int patch=(hash^(hash>>>15))&255;
        return patch<115?0xa6a1a1:patch<215?0xd0bdac:0xf2dac5;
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
        if(burning&&isAlive()&&!onGround){
            var cell=net.minecraft.core.BlockPos.containing(x,y,z);
            if(!level.getFluidState(cell).isEmpty()){remove();return;}
            var eye=net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            MissileFx.wreck(level,new Vec3(xo,yo,zo),new Vec3(x,y,z),1.7f,1,eye.distanceTo(new Vec3(x,y,z)));
        }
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
