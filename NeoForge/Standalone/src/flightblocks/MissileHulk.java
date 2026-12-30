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

/**
 * What is left of a missile after a hit. The body breaks into lengths and loses its fins. The middle burns, the last
 * length still has a running motor that swings it round until it goes off, fins flutter down on their own.
 * A picture only, the server has already removed the round.
 */
final class MissileHulk extends Particle {
    private final Weapon weapon;
    private final int piece;
    private final boolean tail,fin,burning;
    private final float yaw,pitch,tumble,twist,start;
    private final int fuse;
    private final Vec3 middle,pull,round;

    static void drop(Missile m){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level!=m.level()||mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(m.position())>512*512)return;
        for(int i=0;i<MissileWreck.PIECES;i++){
            Vec3 middle=StoreRenderer.wreck(m.weapon).middle[i];
            if(middle!=null)mc.particleEngine.add(new MissileHulk(mc.level,m,i,middle));
        }
    }
    private MissileHulk(ClientLevel level,Missile m,int piece,Vec3 middle){
        super(level,m.getX(),m.getY(),m.getZ());
        this.piece=piece;this.middle=middle;
        weapon=m.weapon;yaw=m.getYRot();pitch=m.getXRot();start=m.age();
        tail=piece==MissileWreck.LENGTHS-1;fin=piece>=MissileWreck.LENGTHS;burning=tail||piece==1||piece==MissileWreck.LENGTHS-2;
        // Every piece starts exactly where it sat in the round.
        Vec3 at=m.position().add(Jet.transform(middle,Jet.attitude(yaw,pitch,0)));
        setPos(at.x,at.y,at.z);xo=x;yo=y;zo=z;
        Vec3 v=m.getDeltaMovement(),ahead=m.getLookAngle(),away=Jet.transform(new Vec3(middle.x,0,0),Jet.attitude(yaw,pitch,0));
        away=away.lengthSqr()<.01?Vec3.ZERO:away.normalize();
        // Whatever hit the round also took most of its speed. The front flies on, the rear stays behind.
        double keep=fin?.22:.66-.10*piece,kick=fin?.40:.56;
        xd=v.x*keep+(random.nextDouble()-.5)*kick+away.x*.42;
        yd=v.y*.4+.06+random.nextDouble()*(fin?.50:.44);
        zd=v.z*keep+(random.nextDouble()-.5)*kick+away.z*.42;
        gravity=fin?.55f:tail?1.1f:1.35f+random.nextFloat()*.3f;friction=fin?.93f:.972f;lifetime=320;
        tumble=(fin?20+random.nextFloat()*16:9+random.nextFloat()*13)*(random.nextBoolean()?1:-1);
        twist=(10+random.nextFloat()*20)*(random.nextBoolean()?1:-1);
        fuse=tail?18+random.nextInt(22):-1;
        // Plane in which the running motor swings the tail around.
        pull=new Vec3(0,1,0).cross(ahead).normalize();round=ahead;
        setSize(.3f,.3f);
    }
    @Override public void tick(){
        Vec3 from=new Vec3(x,y,z);
        if(tail&&age<fuse){
            double a=age*.42*Math.signum(tumble),k=.13*(1-.5*age/fuse);
            xd+=(pull.x*Math.sin(a)+round.x*Math.cos(a))*k;yd+=.045+Math.cos(a*1.3)*k*.6;zd+=(pull.z*Math.sin(a)+round.z*Math.cos(a))*k;
        }else if(fin&&age>6){
            // A fin sails from side to side like a falling leaf.
            double a=age*.21+piece*2.4;
            xd+=pull.x*Math.sin(a)*.022;zd+=pull.z*Math.sin(a)*.022;
        }
        super.tick();
        Vec3 to=new Vec3(x,y,z);
        if(burning||age<(fin?7:16))MissileFx.hulk(level,from,to,burning?age:age*4,tail);
        if(age==fuse)MissileFx.cookOff(level,to,new Vec3(xd,yd,zd));
        if(onGround||!level.getFluidState(BlockPos.containing(x,y,z)).isEmpty()){
            if(isAlive()&&burning)MissileFx.thud(level,to);
            remove();
        }
    }
    @Override public ParticleRenderType getRenderType(){return ParticleRenderType.CUSTOM;}
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(float t){return getBoundingBox().inflate(3);}
    @Override public void render(VertexConsumer unused,Camera camera,float t){
        var eye=camera.getPosition();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        double px=Mth.lerp(t,xo,x),py=Mth.lerp(t,yo,y),pz=Mth.lerp(t,zo,z);
        float time=age+t,build=Math.min(1,time/6);
        var pose=new PoseStack();
        pose.translate(px-eye.x,py-eye.y,pz-eye.z);
        pose.mulPose(Jet.attitude(yaw+time*tumble*.35f*build,pitch+time*tumble*build,time*twist*build));
        pose.translate(-middle.x,-middle.y,-middle.z);
        StoreRenderer.draw(weapon,start,pose,buffers,LevelRenderer.getLightColor(level,BlockPos.containing(px,py,pz)),false,piece);
        buffers.endBatch();
    }
}
