package flightblocks;

import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBedrockModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import ru.player.cruisemissiles.registry.ModParticles;

final class CrashEffects {
    private final DamageState state=new DamageState();
    BakedBedrockModel model;

    static int faults(FlightPlane p){
        return (p.getMainEngineDamaged()?1:0)|(p.getSubEngineDamaged()?2:0)
                |(p.getLeftWheelDamaged()?4:0)|(p.getRightWheelDamaged()?8:0);
    }

    void tick(FlightPlane p){
        if(!(p.level() instanceof ClientLevel level) || p.getMaxHealth()<=0)return;
        float hp=Math.clamp(p.getHealth()/p.getMaxHealth(),0f,1f);
        int flags=faults(p);
        boolean dead=p.isWreck() || hp==0;
        int count=state.update(hp,flags,dead);
        if(count==0 && (dead || (flags&3)==0 && hp>.55f))return;
        var mc=Minecraft.getInstance();
        if(mc.level!=level || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position())>128*128)return;
        var pose=p.getVehicleTransform(1);
        var random=p.getRandom();
        var motion=p.getDeltaMovement();
        if(count==DamageState.BREAKUP){
            var origin=p.transformPosition(pose,0,2.6,-1);
            level.addParticle(ParticleTypes.FLASH,origin.x,origin.y,origin.z,0,0,0);
            for(int i=0;i<12;i++){
                double x=origin.x+random.nextGaussian()*1.4;
                double y=origin.y+random.nextGaussian()*.8;
                double z=origin.z+random.nextGaussian()*1.4;
                level.addParticle(ModParticles.EXPLOSION_FIRE.get(),x,y,z,0,.08,0);
                level.addParticle(ModParticles.EXPLOSION_SMOKE.get(),x,y,z,0,.13,0);
            }
        }
        if(count==DamageState.BREAKUP && model!=null){
            var orientation=pose.getNormalizedRotation(new org.joml.Quaterniond());
            var rotation=new Quaternionf(orientation).rotateY((float)Math.PI);
            for(int side:new int[]{1,-1}){
                String name=side>0?"move_fb_tail_l":"move_fb_tail_r";
                double x=p.isMig()?2.3:p.isSu24()?2.85:2.72;
                double z=p.isMig()?6.2:p.isSu24()?8.2:7.32;
                var center=new Vec3(-side*x,p.isMig()?2.4:2.6,z);
                var pos=p.transformPosition(pose,-center.x,center.y,-center.z);
                var impulse=new org.joml.Vector3f(-side*.48f,.33f,.21f).rotate(rotation);
                var velocity=motion.scale(.72).add(impulse.x,impulse.y,impulse.z);
                mc.particleEngine.add(new AirframeDebris(level,model,name,center,
                        new Vec3(pos.x,pos.y,pos.z),velocity,rotation,side*.19f));
            }
        }
        for(int i=0;i<count;i++){
            int side=(i%2==0?1:-1);
            var pos=p.transformPosition(pose,side*(.4+random.nextDouble()*2.2),2.5,-random.nextDouble()*4);
            var kick=new org.joml.Vector3f(side*(.15f+random.nextFloat()*.48f),
                    random.nextFloat()*.68f-.14f,random.nextFloat()-.5f);
            pose.transformDirection(new org.joml.Vector3d(kick)).get(kick);
            level.addParticle(i%3==0?ModParticles.EXPLOSION_DEBRIS.get():ModParticles.IMPROVED_DEBRIS.get(),
                    pos.x,pos.y,pos.z,kick.x+motion.x*.35,kick.y+motion.y*.35,kick.z+motion.z*.35);
        }
        if(dead)return;
        int period=hp<.25f?1:hp<.4f?2:4;
        if(p.tickCount%period!=0)return;
        for(int i=0;i<2;i++){
            boolean damaged=(flags&(1<<i))!=0;
            if(!damaged && (hp>.55f || i!=(p.getId()&1) && hp>.25f))continue;
            double offset=p.isMig()?1:p.isSu24()?.6:1.35;
            var at=p.transformPosition(pose,i==0?offset:-offset,p.isMig()?2.6:2.98,p.isMig()?-6:p.isSu24()?-8.7:-7.5);
            level.addParticle(damaged || hp<.4f?ParticleTypes.LARGE_SMOKE:ParticleTypes.SMOKE,
                    at.x,at.y,at.z,random.nextGaussian()*.04,.07,random.nextGaussian()*.04);
            if(hp<.25f && p.tickCount%2==0)
                level.addParticle(ParticleTypes.FLAME,at.x,at.y,at.z,0,.09,0);
        }
    }
}
