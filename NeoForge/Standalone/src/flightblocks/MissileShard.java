package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Short-lived, purely visual pieces. Only the intercepted missile emits these. */
final class MissileShard extends Particle {
    private static final int[][] FACES={{0,1,3,2},{4,6,7,5},{0,4,5,1},{2,3,7,6},{0,2,6,4},{1,5,7,3}};
    private final float pitch,spin,width,length;
    private final int hot;

    static void debris(ClientLevel level,Vec3 point){
        var mc=Minecraft.getInstance();
        if(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(point)>128*128)return;
        int n=switch(mc.options.particles().get()){
            case MINIMAL -> 0;
            case DECREASED -> 3;
            default -> 7;
        };
        for(int i=0;i<n;i++)
            mc.particleEngine.add(new MissileShard(level,point,Vec3.ZERO,i*Math.PI*2/n));
    }

    static void scatter(Missile missile){
        var mc=Minecraft.getInstance();
        if(mc.level!=missile.level())return;
        var center=missile.position();
        if(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(center)>256*256)return;
        int count=switch(mc.options.particles().get()){
            case MINIMAL -> 0;
            case DECREASED -> 8;
            default -> 18;
        };
        for(int i=0;i<count;i++)
            mc.particleEngine.add(new MissileShard(mc.level,center,missile.getLookAngle(),i*Math.PI*2/count));
    }
    private MissileShard(ClientLevel level,Vec3 center,Vec3 axis,double angle){
        super(level,center.x,center.y,center.z);
        double speed=.32+random.nextDouble()*.57;
        xd=axis.x*.26+Math.cos(angle)*speed;
        yd=axis.y*.26+.16+random.nextDouble()*.53;
        zd=axis.z*.26+Math.sin(angle)*speed;
        gravity=1.18f;friction=.957f;
        lifetime=32+random.nextInt(19);
        hot=10+random.nextInt(12);
        pitch=random.nextFloat()*.37f-.19f;
        spin=.14f+random.nextFloat()*.32f;
        width=.045f+random.nextFloat()*.09f;
        length=width*(1.3f+random.nextFloat()*1.7f);
        setSize(.1f,.1f);
    }
    @Override public void tick(){
        super.tick();
        if(onGround||!isAlive()||!level.getFluidState(BlockPos.containing(x,y,z)).isEmpty()){remove();return;}
        if(age<hot)level.addParticle(ParticleTypes.SMALL_FLAME,x,y,z,0,.015,0);
        if(age<hot+7&&age%2==0)level.addParticle(ParticleTypes.SMOKE,x,y,z,0,.036,0);
    }
    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.CUSTOM;}
    @Override public void render(VertexConsumer unused,Camera camera,float t){
        var eye=camera.getPosition();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var pose=new PoseStack();
        pose.translate(Mth.lerp(t,xo,x)-eye.x,Mth.lerp(t,yo,y)-eye.y,Mth.lerp(t,zo,z)-eye.z);
        float time=age+t;
        pose.mulPose(new Quaternionf().rotateXYZ(time*pitch,time*spin,.5f*time*spin));
        float fade=Math.clamp((lifetime-time)/6f,0f,1f);
        pose.scale(width*fade,.036f*fade,length*fade);
        float heat=Math.max(0,1-time/hot);
        for(int i=0;i<FACES.length;i++){
            int base=32+5*i;
            float glow=(i==1?1:.36f)*heat;
            for(int corner:FACES[i])
                out.addVertex(pose.last().pose(),(corner&1)*2-1,(corner&2)-1,(corner>>2)*2-1)
                    .setColor(base+(int)(198*glow),base+(int)(66*glow),base,255);
        }
        buffers.endBatch(type);
    }
}
