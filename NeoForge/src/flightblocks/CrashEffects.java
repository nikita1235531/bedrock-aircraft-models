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
    private long previousWings;
    private boolean sampled,detonated,tailMissing;
    private int smokeUntil;

    private void wingHit(FlightPlane p,ClientLevel level,int side,int zone,boolean detached){
        int sign=side==0?1:-1;
        WingDamage wing=p.wingLayout();
        double tip=(wing.cut+wing.span)/2;
        double span=switch(zone){
            case 0 -> (wing.root+wing.mid)/2;
            case 1 -> (wing.mid+wing.cut)/2;
            default -> tip;
        };
        double chord=switch(wing){
            case MIG -> .56*span-.31;
            case FLANKER -> .57*span-.84;
            case FENCER -> .36*span+1.6;
        };
        double x=span,z=chord,y=wing.height;
        if(wing==WingDamage.FENCER){
            double angle=.49*p.sweep(1);
            x+=(Math.cos(angle)-.46*Math.sin(angle)-1)*(span-wing.root);
            z+=(Math.sin(angle)+.46*(Math.cos(angle)-1))*(span-wing.root);
        }else if(wing==WingDamage.FLANKER && zone==2){
            double angle=p.foldAmount()*Math.PI/2;
            x=wing.cut+(span-wing.cut)*Math.cos(angle);
            y+=(span-wing.cut)*Math.sin(angle);
        }
        var pose=p.getVehicleTransform(1);
        var hit=p.transformPosition(pose,sign*x,y,-z);
        var random=p.getRandom();
        for(int i=0;i<(detached?12:5);i++)
            level.addParticle(ModParticles.IMPROVED_DEBRIS.get(),hit.x,hit.y,hit.z,
                random.nextGaussian()*.14,random.nextDouble()*.17,random.nextGaussian()*.14);
        if(!detached || model==null)return;
        String suffix=side==0?"_l":"_r";
        String part=zone==0?"move_fb_flex":wing==WingDamage.FLANKER?"move_fb_fold":"move_fb_break";
        var rotation=new Quaternionf(pose.getNormalizedRotation(new org.joml.Quaterniond())).rotateY((float)Math.PI);
        var impulse=new org.joml.Vector3f(-sign*.32f,.11f,.08f).rotate(rotation);
        var velocity=p.getDeltaMovement().scale(.82).add(impulse.x,impulse.y,impulse.z);
        Minecraft.getInstance().particleEngine.add(new AirframeDebris(level,model,part+suffix,
            new Vec3(-sign*span,wing.height,chord),new Vec3(hit.x,hit.y,hit.z),velocity,rotation,sign*.15f));
    }

    private void fragment(FlightPlane p,ClientLevel level,String name,Vec3 center,Quaternionf rotation,int side){
        var pos=p.transformPosition(p.getVehicleTransform(1),-center.x,center.y,-center.z);
        var impulse=new org.joml.Vector3f(-side*.48f,side==0?.58f:.33f,.21f).rotate(rotation);
        var velocity=p.getDeltaMovement().scale(.72).add(impulse.x,impulse.y,impulse.z);
        Minecraft.getInstance().particleEngine.add(new AirframeDebris(level,model,name,center,
                new Vec3(pos.x,pos.y,pos.z),velocity,rotation,side<0?-.19f:.19f));
    }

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
        long old=previousWings,current=p.wings();
        boolean changed=sampled && old!=current;
        boolean burnt=p.isWreck() && p.getSympatheticDetonated();
        boolean blast=sampled && burnt && !detonated;
        boolean tailLost=sampled && !tailMissing && (dead || p.tailGone());
        tailMissing=dead || p.tailGone();
        if(blast)smokeUntil=p.tickCount+1200;
        if(p.isInFluidType() || !burnt)smokeUntil=0;
        detonated=burnt;
        boolean smouldering=burnt && p.tickCount<smokeUntil && p.tickCount%4==0 && !p.isInFluidType();
        previousWings=current;
        sampled=true;
        if(!blast && !tailLost && !smouldering && !changed && count==0 && (dead || (flags&3)==0 && hp>.55f))return;
        var mc=Minecraft.getInstance();
        if(mc.level!=level || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(p.position())>128*128)return;
        var pose=p.getVehicleTransform(1);
        var random=p.getRandom();
        var motion=p.getDeltaMovement();
        if(smouldering){
            var vent=p.transformPosition(pose,random.nextDouble()*2-1,2.7,-random.nextDouble()*4);
            level.addParticle(ModParticles.EXPLOSION_SMOKE.get(),vent.x,vent.y,vent.z,0,.1,0);
            if(smokeUntil-p.tickCount>980)
                level.addParticle(ModParticles.EXPLOSION_FIRE.get(),vent.x,vent.y,vent.z,0,.04,0);
        }
        if(changed){
            for(int i=0;i<6;i++)if(WingDamage.lost(current,i)>WingDamage.lost(old,i)){
                if(WingDamage.missing(old,i/3) || i%3!=0 && WingDamage.missing(current,i/3))continue;
                boolean detached=i%3==0 && WingDamage.missing(current,i/3) ||
                        i%3==2 && WingDamage.broken(current,i/3);
                if(!dead || detached)wingHit(p,level,i/3,i%3,detached);
                if(!dead)count=0; // Wing hits emit debris at the affected panel, not at the fuselage.
            }
        }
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
        if((tailLost || blast) && model!=null){
            var orientation=pose.getNormalizedRotation(new org.joml.Quaterniond());
            var rotation=new Quaternionf(orientation).rotateY((float)Math.PI);
            for(int side:new int[]{1,-1}){
                String suffix=side>0?"_l":"_r";
                if(blast){
                    double offset=p.isMig()?1:p.isSu24()?.6:1.35;
                    var engine=new Vec3(-side*offset,p.isMig()?2.2:2.55,p.isMig()?7.5:p.isSu24()?10:9);
                    fragment(p,level,"move_fb_nozzle"+suffix,engine,rotation,side);
                    if(side==1)fragment(p,level,"move_fb_canopy",new Vec3(0,4,p.isSu24()?-5.2:-3.6),rotation,0);
                }
                if(!tailLost)continue;
                String name="move_fb_tail"+suffix;
                double x=p.isMig()?2.3:p.isSu24()?2.85:2.72;
                double z=p.isMig()?6.2:p.isSu24()?8.2:7.32;
                var center=new Vec3(-side*x,p.isMig()?2.4:2.6,z);
                fragment(p,level,name,center,rotation,side);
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
