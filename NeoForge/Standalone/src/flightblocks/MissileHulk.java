package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What is left of a missile after a hit: it tumbles, burns and falls. A picture only, the server has already removed the round. */
final class MissileHulk extends Particle {
    private final Weapon weapon;
    private final float yaw,pitch,tumble,twist,start;
    private final double height;

    static void drop(Missile m){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level!=m.level()||mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(m.position())>512*512)return;
        mc.particleEngine.add(new MissileHulk(mc.level,m));
    }
    private MissileHulk(ClientLevel level,Missile m){
        super(level,m.getX(),m.getY(),m.getZ());
        weapon=m.weapon;yaw=m.getYRot();pitch=m.getXRot();start=m.age();
        height=MissileVisual.height(weapon);
        Vec3 v=m.getDeltaMovement();
        // Whatever hit the round also took most of its speed.
        xd=v.x*.55+(random.nextDouble()-.5)*.3;
        yd=v.y*.45+.10+random.nextDouble()*.2;
        zd=v.z*.55+(random.nextDouble()-.5)*.3;
        gravity=1.5f;friction=.975f;lifetime=320;
        tumble=(7+random.nextFloat()*9)*(random.nextBoolean()?1:-1);
        twist=(10+random.nextFloat()*16)*(random.nextBoolean()?1:-1);
        setSize(.4f,.4f);
    }
    @Override public void tick(){
        Vec3 from=new Vec3(x,y,z);
        super.tick();
        Vec3 to=new Vec3(x,y,z);
        MissileFx.hulk(level,from.add(0,height,0),to.add(0,height,0),age);
        if(onGround||!level.getFluidState(BlockPos.containing(x,y,z)).isEmpty()){
            if(isAlive())MissileFx.thud(level,to);
            remove();
        }
    }
    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.CUSTOM;}
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(float t){return getBoundingBox().inflate(4);}
    @Override public void render(VertexConsumer unused,Camera camera,float t){
        var eye=camera.getPosition();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        double px=Mth.lerp(t,xo,x),py=Mth.lerp(t,yo,y),pz=Mth.lerp(t,zo,z);
        float time=age+t,build=Math.min(1,time/14);
        var pose=new PoseStack();
        pose.translate(px-eye.x,py+height-eye.y,pz-eye.z);
        pose.mulPose(Jet.attitude(yaw+time*tumble*.35f*build,pitch+time*tumble*build,time*twist*build));
        pose.translate(0,-height,0);
        StoreRenderer.draw(weapon,start,pose,buffers,LevelRenderer.getLightColor(level,BlockPos.containing(px,py,pz)));
        buffers.endBatch();
    }
}
